// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

#include "bridge_core.h"

#include <dirent.h>
#include <unistd.h>

#include <atomic>
#include <chrono>
#include <cstring>
#include <string>
#include <condition_variable>
#include <deque>
#include <memory>
#include <mutex>
#include <thread>

#include <cerrno>
#include <cstdio>
#include <cstdlib>
#include <sys/stat.h>

#include "rmAxSdkApi.h"

namespace ax12 {
namespace {

struct State {
    std::mutex m;
    std::condition_variable cv;
    bool running = false;
    std::string stopReport;              // what the last stop() found, taken once by takeStopReport()
    bool stopping = false;               // a stop() is joining the worker and shutting the SDK down: a start waits for it to end
    bool stopRequested = false;          // a stop() came while a start was still inside initialize(): the start undoes itself when it returns
    bool starting = false;               // a start() is inside initialize() or setting up: a second start must not begin
    bool dirty = false;
    bool tlmOk = true;
    bool cfgReady = false;
    bool fwMismatch = false;
    std::uint64_t mixoutMsgs = 0;
    std::uint64_t updates = 0;
    std::uint64_t droppedFrames = 0;
    std::deque<std::vector<std::uint8_t>> crsf;
    Snapshot snap{};
    std::thread worker;
    // the start-up timeline
    std::chrono::steady_clock::time_point t0 = std::chrono::steady_clock::now();
    Timeline tl{};
    bool commRecovered = false;          // the SDK's RC_MSGID_COMM_RECOVER ("ComHub com recover") has arrived
    bool deferRequests = false;          // named port: the first requests wait until the radio link has delivered data
    bool deferDeviceInfo = false;
    bool deviceInfoAfterCfg = false;     // ask for the device information once more when the config is loaded

    State() {
        for (double& x : tl.t) x = -1;     // nothing has happened yet
        tl.t[kTlRequestCount] = 0;
    }
};

State& st() {
    static State s;
    return s;
}

// Qt's QSerialPort wants to create "LCK..<port>" lock files under QDir::tempPath(), which reads the
// TMPDIR environment variable. Android's default temp location is not writable for an app, so
// point TMPDIR at a folder inside the app's private data (RadioMaster's demo does the same, and
// it must happen BEFORE initialize(), which creates the Qt application object).
void redirectTempDir(const std::string& appDataPath) {
    const std::string tmp = appDataPath + "/qt_tmp";
    if (mkdir(tmp.c_str(), 0700) != 0 && errno != EEXIST) return;
    setenv("TMPDIR", tmp.c_str(), 1);
}

constexpr std::size_t kMaxQueuedFrames = 128;
std::atomic<int> g_cfgRetryMs{3000};
std::atomic<LogHook> g_logHook{nullptr};

double msSince(std::chrono::steady_clock::time_point t0) {
    return std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
}

// What this process still holds after shutdown(), for the bug report: the devices it has open (/dev/..., apart from the ones every Android
// process has), any serial lock files (LCK..*) in the places the Qt serial library keeps them, and the number of threads. If the SDK leaves
// the serial device open, another app cannot use the radio link until this process ends.
bool commonDevice(const char* p) {
    static const char* const prefixes[] = {"/dev/null", "/dev/zero", "/dev/random", "/dev/urandom", "/dev/binder", "/dev/hwbinder", "/dev/vndbinder",
                                           "/dev/ashmem", "/dev/__properties__", "/dev/ion", "/dev/dma_heap", "/dev/kgsl", "/dev/mali", "/dev/dri",
                                           "/dev/event", "/dev/input", "/dev/pmsg", "/dev/socket", "/dev/log"};
    for (const char* x : prefixes) if (std::strncmp(p, x, std::strlen(x)) == 0) return true;
    return false;
}

std::string lockFilesIn(const std::string& dir) {
    std::string out;
    DIR* d = opendir(dir.c_str());
    if (d == nullptr) return out;
    while (const dirent* e = readdir(d)) {
        if (std::strncmp(e->d_name, "LCK", 3) != 0) continue;
        if (!out.empty()) out += ", ";
        out += dir + "/" + e->d_name;
    }
    closedir(d);
    return out;
}

std::string stillHeld() {
    std::string devices, other;
    int fds = 0;
    DIR* d = opendir("/proc/self/fd");
    if (d != nullptr) {
        while (const dirent* e = readdir(d)) {
            if (e->d_name[0] == '.') continue;
            ++fds;
            char link[256];
            const std::string path = std::string("/proc/self/fd/") + e->d_name;
            const ssize_t n = readlink(path.c_str(), link, sizeof(link) - 1);
            if (n <= 0) continue;
            link[n] = 0;
            if (std::strncmp(link, "/dev/", 5) == 0 && !commonDevice(link)) {
                if (!devices.empty()) devices += ", ";
                devices += link;
                devices += " (fd ";
                devices += e->d_name;
                devices += ")";
            } else if (std::strstr(link, "LCK") != nullptr || std::strstr(link, ".lock") != nullptr) {
                if (!other.empty()) other += ", ";
                other += link;
            }
        }
        closedir(d);
    }
    int threads = 0;
    if (DIR* t = opendir("/proc/self/task")) {
        while (const dirent* e = readdir(t)) if (e->d_name[0] != '.') ++threads;
        closedir(t);
    }
    std::string locks;
    const char* tmp = std::getenv("TMPDIR");
    for (const std::string& dir : {std::string(tmp != nullptr ? tmp : ""), std::string("/tmp"), std::string("/var/lock"), std::string("/data/local/tmp")}) {
        if (dir.empty()) continue;
        const std::string l = lockFilesIn(dir);
        if (!l.empty()) locks += (locks.empty() ? "" : ", ") + l;
    }
    return "devices open afterwards: " + (devices.empty() ? std::string("none") : devices) + "; lock files: " + (locks.empty() ? std::string("none") : locks)
        + (other.empty() ? std::string() : "; lock files open: " + other) + "; threads: " + std::to_string(threads) + ", open files: " + std::to_string(fds);
}

void logLine(double ms, const char* what) {
    const LogHook hook = g_logHook.load();
    if (hook == nullptr) return;
    char buf[160];
    std::snprintf(buf, sizeof(buf), "%.0f ms: %s", ms, what);
    hook(buf);
}

void resetTimeline(State& s) {
    for (double& x : s.tl.t) x = -1;
    s.tl.t[kTlRequestCount] = 0;
}

// Records a step the first time it happens (the caller holds the lock).
void markFirst(State& s, int index, const char* what) {
    if (s.tl.t[index] >= 0) return;
    s.tl.t[index] = msSince(s.t0);
    logLine(s.tl.t[index], what);
}

// Records one more config request (the caller holds the lock).
void markRequest(State& s) {
    const int n = static_cast<int>(s.tl.t[kTlRequestCount]);
    const double ms = msSince(s.t0);
    if (n < kMaxRequests) s.tl.t[kTlRequest0 + n] = ms;
    s.tl.t[kTlRequestCount] = n + 1;
    logLine(ms, n == 0 ? "config requested" : "config requested again");
}

// Runs on the SDK's output thread: keep it short, copy data, never call getters here.
void onMessage(const rmaxSdk::SdkMessage& message, void* /*user*/) {
    State& s = st();
    {
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlFirstMessage, "first SDK message");
    }
    switch (message.msgId) {
    case rmaxSdk::RC_MSGID_MIXOUT_UPDATE: {
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlFirstMixout, "first channel message (mixout)");
        s.dirty = true;
        ++s.mixoutMsgs;
        s.cv.notify_one();
        break;
    }
    case rmaxSdk::RC_MSGID_GETDEVCFG_END: {
        // The SDK guide: the getters are only meaningful after this message.
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlCfgEnd, "config loaded (GETDEVCFG_END)");
        s.cfgReady = true;
        s.dirty = true;
        s.cv.notify_one();
        break;
    }
    case rmaxSdk::RC_MSGID_FWINF_UPDATED: {
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlFwInfo, "device info answered");
        break;
    }
    case rmaxSdk::RC_MSGID_FWVERSION_NOT_MATCH: {
        std::lock_guard<std::mutex> lock(s.m);
        s.fwMismatch = true;
        break;
    }
    case rmaxSdk::RC_MSGID_CRSF_DATA_RECEIVED: {
        if (!message.payload) break;
        const auto frame = std::static_pointer_cast<const std::vector<std::uint8_t>>(message.payload);
        std::vector<std::uint8_t> copy(*frame);
        std::lock_guard<std::mutex> lock(s.m);
        s.crsf.push_back(std::move(copy));
        while (s.crsf.size() > kMaxQueuedFrames) {
            s.crsf.pop_front();
            ++s.droppedFrames;
        }
        break;
    }
    case rmaxSdk::RC_MSGID_COMM_RECOVER: {
        std::lock_guard<std::mutex> lock(s.m);
        s.commRecovered = true;
        s.dirty = true;
        s.cv.notify_one();
        break;
    }
    case rmaxSdk::RC_MSGID_TELEMETRY_LOST: {
        std::lock_guard<std::mutex> lock(s.m);
        s.tlmOk = false;
        break;
    }
    case rmaxSdk::RC_MSGID_TELEMETRY_RECOVER: {
        std::lock_guard<std::mutex> lock(s.m);
        s.tlmOk = true;
        break;
    }
    default:
        break;
    }
}

// Reads the getters on our own thread, at most every 40 ms, after the SDK says values changed
// (the SDK guide: do not poll the live getters in a tight loop).
void workerLoop() {
    using namespace std::chrono_literals;
    State& s = st();
    auto lastCfgRequest = std::chrono::steady_clock::now();
    std::unique_lock<std::mutex> lock(s.m);
    while (s.running) {
        s.cv.wait_for(lock, 250ms, [&] { return !s.running || s.dirty; });
        if (!s.running) break;
        s.dirty = false;
        // Named port: the SDK opens it at once, long before the radio answers. A config request sent that early
        // seems to stay pending for ever (every later one is refused: "conflict 6"), so the first request is sent
        // when the SDK reports the radio link as recovered (RC_MSGID_COMM_RECOVER, about 2 s after start), or after 15 s at the latest. The first channel message at 40 ms is too early: the log shows the request is still refused then.
        bool releaseNow = false;
        bool releaseDeviceInfo = false;
        if (s.deferRequests && (s.commRecovered || msSince(s.t0) >= 15000.0)) {
            s.deferRequests = false;
            releaseNow = true;
            releaseDeviceInfo = s.deferDeviceInfo;
        }
        const bool needCfg = !s.cfgReady && !s.deferRequests;
        const bool needDeviceInfo = s.cfgReady && s.deviceInfoAfterCfg;
        if (needDeviceInfo) s.deviceInfoAfterCfg = false;           // once
        lock.unlock();

        if (releaseNow) {
            if (releaseDeviceInfo) {
                rmaxSdk::rcTaskRequestDeviceInf();
                std::lock_guard<std::mutex> l(s.m);
                markFirst(s, kTlDeviceInfoRequested, "device info requested (after the radio link recovered)");
            }
            lastCfgRequest = std::chrono::steady_clock::now();
            rmaxSdk::taskReadConfigFromDevice();
            std::lock_guard<std::mutex> l(s.m);
            markRequest(s);
        }
        // The radio may not have been reachable at start-up: keep asking until it answers.
        if (needCfg && std::chrono::steady_clock::now() - lastCfgRequest >= std::chrono::milliseconds(g_cfgRetryMs.load())) {
            lastCfgRequest = std::chrono::steady_clock::now();
            rmaxSdk::taskReadConfigFromDevice();
            std::lock_guard<std::mutex> l(s.m);
            markRequest(s);
        }
        // RadioMaster's demo asks for the device information once the configuration is loaded.
        if (needDeviceInfo) rmaxSdk::rcTaskRequestDeviceInf();

        const auto channels = rmaxSdk::rcGetChOutList();
        const auto radio = rmaxSdk::rcGetRadioStatus();

        lock.lock();
        if (!channels.empty()) markFirst(s, kTlFirstChannels, "channel list available");
        for (int i = 0; i < kChannels; ++i) {
            if (i < static_cast<int>(channels.size())) {
                s.snap.v[kSnapChOut + i] = static_cast<double>(channels[i].chOut);
                s.snap.v[kSnapLogic + i] = static_cast<double>(channels[i].logicVal);
            }
        }
        s.snap.v[kSnapLq] = radio.rfLQ;
        s.snap.v[kSnapDbm] = radio.rfLDBM;
        s.snap.v[kSnapLost] = radio.rfLLostCnt;
        s.snap.v[kSnapTxVolt] = radio.rcVtg;
        s.snap.v[kSnapRxVolt] = radio.rxVtg;
        s.snap.v[kSnapTlmOk] = s.tlmOk ? 1.0 : 0.0;
        s.snap.v[kSnapUpdates] = static_cast<double>(++s.updates);
        s.snap.v[kSnapCfgReady] = s.cfgReady ? 1.0 : 0.0;
        s.snap.v[kSnapMixoutMsgs] = static_cast<double>(s.mixoutMsgs);
        s.snap.v[kSnapChannelListSize] = static_cast<double>(channels.size());
        s.snap.v[kSnapFwMismatch] = s.fwMismatch ? 1.0 : 0.0;

        lock.unlock();
        std::this_thread::sleep_for(40ms);
        lock.lock();
    }
}

}  // namespace

void setConfigRetryMs(int ms) { g_cfgRetryMs = ms; }
void setLogHook(LogHook hook) { g_logHook = hook; }

Timeline timeline() {
    State& s = st();
    std::lock_guard<std::mutex> lock(s.m);
    return s.tl;
}

namespace {
// Starts the worker thread. std::thread throws when the system cannot make a thread (resources exhausted); the exception must not leave through
// the JNI call, so the start is undone and the caller returns 2 (ThreadStartFailed), the result the Kotlin side already handles.
bool startWorker(State& s) {
    try {
        s.worker = std::thread(workerLoop);
        return true;
    } catch (...) {
        {
            std::lock_guard<std::mutex> lock(s.m);
            s.running = false;
            s.snap.v[kSnapState] = 0;
            logLine(msSince(s.t0), "worker thread could not be started");
        }
        rmaxSdk::setMessageCallback(nullptr, nullptr);
        rmaxSdk::shutdown();
        return false;
    }
}

// Clears State::starting on every way out of startWith (success, failure, early return).
struct StartingFlag {
    State& s;
    bool owned = false;
    explicit StartingFlag(State& state) : s(state) {}
    ~StartingFlag() {
        if (!owned) return;
        std::lock_guard<std::mutex> lock(s.m);
        s.starting = false;
        s.stopRequested = false;
    }
};

int startWith(const std::string& appDataPath, bool requestDeviceInfo, const std::string& port, int baudRate) {
    State& s = st();
    StartingFlag starting(s);
    {
        // The check and the claim happen under one lock. Before, "running" was set only after initialize() returned (up to about 12 s), so a
        // second start in that time passed the check, initialized again and assigned a new thread to the joinable worker: std::terminate.
        std::unique_lock<std::mutex> lock(s.m);
        // A stop() that is still joining the worker and shutting the SDK down finishes first: a start in between would be shut down by it,
        // or would assign a new thread to the worker that is being joined (std::terminate). Start runs on a background thread, so waiting is fine.
        s.cv.wait(lock, [&] { return !s.stopping; });
        if (s.running || s.starting) return static_cast<int>(rmaxSdk::InitResult::AlreadyInitialized);
        s.starting = true;
        s.stopRequested = false;
        starting.owned = true;
    }
    const auto t0 = std::chrono::steady_clock::now();
    redirectTempDir(appDataPath);
    const auto result = rmaxSdk::initialize(appDataPath, port, baudRate);
    const double initMs = msSince(t0);
    if (result != rmaxSdk::InitResult::Success && result != rmaxSdk::InitResult::AlreadyInitialized) {
        return static_cast<int>(result);
    }
    {
        std::unique_lock<std::mutex> lock(s.m);
        if (s.stopRequested) {
            // stop() was called while initialize() was working (the screen was left during the start): do not leave the SDK running unattended.
            // The check and "running = true" below are one step under this lock, so a stop() cannot fall in between and be lost.
            lock.unlock();
            rmaxSdk::shutdown();
            return kStoppedWhileStarting;
        }
        s.t0 = t0;
        resetTimeline(s);
        s.tl.t[kTlInitReturned] = initMs;
        logLine(initMs, "SDK initialize() returned");
        s.deviceInfoAfterCfg = requestDeviceInfo;
        s.deferRequests = !port.empty();
        s.commRecovered = false;
        s.deferDeviceInfo = requestDeviceInfo;
        s.running = true;
        s.dirty = true;
        s.tlmOk = true;
        s.cfgReady = false;
        s.fwMismatch = false;
        s.mixoutMsgs = 0;
        s.snap = Snapshot{};
        s.snap.v[kSnapState] = 1;
        s.crsf.clear();
    }
    rmaxSdk::setMessageCallback(&onMessage, nullptr);
    {
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlCallbackSet, "message callback set");
    }
    if (!port.empty()) {
        // The first requests wait for the radio link (see workerLoop).
        {
            std::lock_guard<std::mutex> lock(s.m);
            logLine(msSince(s.t0), "named port: the config request waits for the radio link (RC_MSGID_COMM_RECOVER)");
        }
        if (!startWorker(s)) return 2;       // outside the lock: startWorker takes it itself when the thread cannot be made
        return static_cast<int>(result);
    }
    // RadioMaster's demo asks for the device information first (the standard start does not).
    if (requestDeviceInfo) {
        rmaxSdk::rcTaskRequestDeviceInf();
        std::lock_guard<std::mutex> lock(s.m);
        markFirst(s, kTlDeviceInfoRequested, "device info requested");
    }
    // Required first step after initialize: load the radio's configuration. Until
    // RC_MSGID_GETDEVCFG_END arrives the getters return empty or default values.
    rmaxSdk::taskReadConfigFromDevice();
    {
        std::lock_guard<std::mutex> lock(s.m);
        markRequest(s);
    }
    if (!startWorker(s)) return 2;
    return static_cast<int>(result);
}
}  // namespace

int start(const std::string& appDataPath) { return startWith(appDataPath, false, std::string(), 921600); }

int start(const std::string& appDataPath, const StartOptions& options) {
    g_cfgRetryMs = options.configRetryMs;
    return startWith(appDataPath, options.requestDeviceInfo, options.port, options.baudRate);
}

void stop() {
    State& s = st();
    {
        std::lock_guard<std::mutex> lock(s.m);
        if (s.starting && !s.running) { s.stopRequested = true; return; }   // the start undoes itself, see startWith
        if (!s.running) return;
        s.running = false;
        s.stopping = true;
        s.cv.notify_all();
    }
    const auto t0 = std::chrono::steady_clock::now();
    rmaxSdk::setMessageCallback(nullptr, nullptr);
    if (s.worker.joinable()) s.worker.join();
    const double joinMs = msSince(t0);
    rmaxSdk::shutdown();
    const double totalMs = msSince(t0);
    const std::string report = "link stopped: worker joined after " + std::to_string(static_cast<int>(joinMs)) + " ms, SDK shutdown took "
        + std::to_string(static_cast<int>(totalMs - joinMs)) + " ms, " + stillHeld();
    std::lock_guard<std::mutex> lock(s.m);
    s.stopReport = report;
    s.snap.v[kSnapState] = 0;
    s.stopping = false;
    s.cv.notify_all();
}

std::string takeStopReport() {
    State& s = st();
    std::lock_guard<std::mutex> lock(s.m);
    std::string r;
    r.swap(s.stopReport);
    return r;
}

Snapshot snapshot() {
    State& s = st();
    std::lock_guard<std::mutex> lock(s.m);
    return s.snap;
}

bool popCrsf(std::vector<std::uint8_t>& out) {
    State& s = st();
    std::lock_guard<std::mutex> lock(s.m);
    if (s.crsf.empty()) return false;
    out = std::move(s.crsf.front());
    s.crsf.pop_front();
    return true;
}

std::uint64_t droppedCrsf() {
    State& s = st();
    std::lock_guard<std::mutex> lock(s.m);
    return s.droppedFrames;
}

}  // namespace ax12
