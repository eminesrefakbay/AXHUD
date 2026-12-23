// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

/** Tests of the colour theme: the five presets, the picked colour, the night mode and how it is wired into the app. */
public class ThemeTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }
    static String read(String path) throws Exception { return new String(Files.readAllBytes(new File(path).toPath()), "UTF-8"); }

    public static void main(String[] args) throws Exception {
        I18n.load(I18nTests.FILES, "en");
        Theme.load(0, 0x4FC3F7, false);

        // ---------- the presets ----------
        Set<Integer> seen = new HashSet<Integer>();
        for (int c : Theme.PRESETS) seen.add(c);
        check(Theme.PRESETS.length == 5 && Theme.PRESET_COUNT == 5 && seen.size() == 5, "five different presets");
        check(Theme.PRESETS[0] == Theme.DEFAULT_ACCENT && Theme.accent() == 0xFF4FC3F7 && Theme.title() == 0xFF9CDCFE, "the first preset is the original blue, with the original title colour");
        for (int i = 0; i < 5; i++) { Theme.load(i, 0, false); check(Theme.accent() == Theme.PRESETS[i], "preset " + i + " is the accent"); }
        Theme.load(1, 0, false);
        check(Theme.title() != Theme.DEFAULT_TITLE && Theme.lightness(Theme.title()) > Theme.lightness(Theme.accent()), "the title of another preset is a lighter tone of it");
        check(Theme.clampPreset(-1) == 0 && Theme.clampPreset(6) == 0 && Theme.clampPreset(5) == 5 && Theme.clampPreset(3) == 3, "a stored preset that makes no sense falls back to the first");

        // ---------- the picked colour ----------
        Theme.load(Theme.CUSTOM, 0x12AB56, false);
        check(Theme.accent() == 0xFF12AB56 && Theme.customised(), "a picked colour is the accent");
        Theme.load(Theme.CUSTOM, 0xFFFFFFFF, false);
        check((Theme.accent() >>> 24) == 0xFF, "the picked colour is always opaque");
        Theme.load(0, 0, false);
        check(!Theme.customised(), "the original blue is not a customised theme");
        Theme.load(2, 0, false);
        check(Theme.lightness(Theme.accentOnLight(Theme.accent())) < Theme.lightness(Theme.accent()) && Theme.lightness(Theme.titleOnLight(Theme.accent())) < Theme.lightness(Theme.accentOnLight(Theme.accent())), "on a light panel the accent and the title are darker, the title the darkest");
        check(Theme.lightness(Theme.accentOnLight(0xFFFFB300)) < 0.5f, "the amber accent is dark enough to read on white");

        // ---------- the night mode ----------
        Theme.load(2, 0, true);
        check(Theme.accent() == Theme.NIGHT_ACCENT && Theme.title() == Theme.NIGHT_TITLE && !Theme.customised(), "in the night mode the accent is a dim red, whatever the choice");
        int[] samples = {0xFFFFFFFF, 0xFF1A222C, 0xD91A222C, 0xFF90A4AE, 0xFF4FC3F7, 0xFF66BB6A, 0xFFFFB300, 0xFFEF5350, 0xFF9CDCFE, 0xFFB388FF, 0xFF00FF00, 0xFF0000FF, 0x80FFFFFF};
        boolean red = true, alpha = true, twice = true, dim = true;
        for (int c : samples) {
            int n = Theme.nightColor(c);
            if ((n & 0xFFFF) != 0) red = false;
            if ((n >>> 24) != (c >>> 24)) alpha = false;
            if (Theme.nightColor(n) != n) twice = false;
            if (((n >> 16) & 255) > 255 * Theme.NIGHT_PEAK + 1 && n != Theme.NIGHT_BAD) dim = false;
        }
        check(red, "every colour of the night mode is red only (no green, no blue)");
        check(alpha, "the night mode keeps the transparency");
        check(twice, "mapping a colour twice changes nothing (a colour read from the card style and then from the panel)");
        check(dim, "nothing is brighter than the peak, except the bad colour");
        int good = Theme.nightColor(0xFF66BB6A), warn = Theme.nightColor(0xFFFFB300), bad = Theme.nightColor(0xFFEF5350);
        check(((good >> 16) & 255) < ((warn >> 16) & 255) && ((warn >> 16) & 255) < ((bad >> 16) & 255), "good, warning and bad are told apart by brightness: dim, stronger, brightest");
        check(Theme.nightColor(0xFFFFFFFF) != Theme.nightColor(0xFF1A222C) && ((Theme.nightColor(0xFFFFFFFF) >> 16) & 255) > ((Theme.nightColor(0xFF1A222C) >> 16) & 255) * 4, "text stays much brighter than the panel behind it");
        check(Theme.c(0xFFFFFFFF) == Theme.nightColor(0xFFFFFFFF), "in the night mode the card colours are mapped");
        Theme.load(2, 0, false);
        check(Theme.c(0xFFFFFFFF) == 0xFFFFFFFF && Theme.c(0xBA1A222C) == 0xBA1A222C, "outside the night mode the colours are as they are");
        float[] m = Theme.videoMatrix();
        check(m.length == 20 && m[5] == 0 && m[6] == 0 && m[7] == 0 && m[10] == 0 && m[11] == 0 && m[12] == 0 && m[0] > 0 && m[1] > m[0] && m[15] == 0 && m[18] == 1, "the video matrix keeps only a dim red, and the alpha");
        check(m[0] + m[1] + m[2] <= Theme.NIGHT_VIDEO + 0.001f && m[0] + m[1] + m[2] >= Theme.NIGHT_VIDEO - 0.001f, "white video comes out at the night brightness");

        // ---------- the background of boxes, buttons and tiles ----------
        Theme.load(0, 0, false);
        Theme.loadSurface(0, 0x1A222C);
        check(Theme.SURFACES.length == 5 && Theme.SURFACES[0] == Theme.SURFACE_DEFAULT, "five background presets, the first is the original slate");
        check(Theme.surfaceColor(0xD91A222C) == 0xD91A222C && Theme.surfaceColor(0xE6232C36) == 0xE6232C36 && Theme.c(0xBA1A222C) == 0xBA1A222C, "with the slate nothing changes");
        for (int i = 1; i < 5; i++) {
            Theme.loadSurface(i, 0);
            int base = Theme.SURFACES[i];
            check(Theme.surfaceColor(0xD91A222C) == (0xD9000000 | base), "preset " + i + ": the card colour becomes the background, keeping its transparency");
            int tile = Theme.surfaceColor(0xE6232C36), pressed = Theme.surfaceColor(0xF24F6272);
            check((tile >>> 24) == 0xE6 && Theme.lightness(tile) > Theme.lightness(0xFF000000 | base) && Theme.lightness(pressed) > Theme.lightness(tile), "preset " + i + ": a tile is lighter than a card and a pressed tile lighter still");
            check(Theme.surfaceColor(Theme.surfaceColor(0xCC1A222C)) == Theme.surfaceColor(0xCC1A222C) && Theme.surfaceColor(Theme.surfaceColor(0xE6232C36)) == Theme.surfaceColor(0xE6232C36), "preset " + i + ": mapping twice changes nothing");
        }
        Theme.loadSurface(Theme.CUSTOM, 0x301010);
        check(Theme.surfaceColor(0xCC1A222C) == 0xCC301010 && Theme.surfaceBase() == 0x301010, "a picked background is used");
        check(Theme.surfaceColor(0xFFFFFFFF) == 0xFFFFFFFF && Theme.surfaceColor(0xFF4FC3F7) == 0xFF4FC3F7 && Theme.surfaceColor(0xFF66BB6A) == 0xFF66BB6A, "text and signal colours keep their colour");
        Theme.light = true;
        check(Theme.surfaceColor(0xCC1A222C) == 0xCC1A222C, "the sunlight style has its own table, the background choice is not used there");
        Theme.light = false;
        Theme.load(0, 0, true);
        check(Theme.surfaceColor(0xCC1A222C) == 0xCC1A222C, "the night mode is not tinted by the background choice");
        Theme.load(0, 0, false);
        Theme.loadSurface(0, 0x1A222C);
        check(Theme.SURFACE_MAX_BRIGHTNESS <= 0.4f, "a picked background cannot be bright (the white text must be readable)");
        check(SettingsFile.isKnown("bgPreset") && SettingsFile.isKnown("bgCustom") && Integer.valueOf(0).equals(SettingsFile.defaultOf("bgPreset")) && Integer.valueOf(0x1A222C).equals(SettingsFile.defaultOf("bgCustom")), "the background choice is part of the backup");

        // ---------- kept and wired ----------
        check(SettingsFile.isKnown("themePreset") && SettingsFile.isKnown("themeCustom") && SettingsFile.isKnown("nightMode"), "the theme is part of the settings backup");
        check(Integer.valueOf(0).equals(SettingsFile.defaultOf("themePreset")) && Integer.valueOf(0x4FC3F7).equals(SettingsFile.defaultOf("themeCustom")) && Boolean.FALSE.equals(SettingsFile.defaultOf("nightMode")), "the default is the original blue, no night mode");
        String kt = "app/src/main/java/dev/ax12/announcer/";
        String act = read(kt + "MainActivity.kt"), card = read(kt + "CardStyle.kt"), sun = read(kt + "Sunlight.kt"), panel = read(kt + "SettingsPanel.kt");
        check(act.contains("Theme.load(Prefs.int(this, \"themePreset\", 0)") && act.indexOf("Theme.load(") < act.indexOf("Sunlight.on = Prefs.bool") && act.indexOf("Theme.load(") < act.indexOf("mainMenu = MainMenu("), "the theme is read before any screen is built");
        check(card.contains("val ACCENT: Int get() = Theme.accent()") && card.contains("val TITLE: Int get() = Theme.title()") && card.contains("val MENU: Int get() = Theme.c("), "the card style takes its colours from the theme");
        check(sun.contains("if (Theme.night) Theme.nightColor(color)") && sun.contains("Theme.accentOnLight"), "the panels follow the night mode, and the sunlight table is used with a chosen accent");
        check(panel.contains("themeRow(false)") && panel.contains("host.setThemePreset(i)") && panel.contains("host.pickThemeColor()") && panel.contains("host.nightOn()") && panel.contains("host.setNightOn(it)"), "Settings > Display has the swatches, the picker and the night switch");
        check(act.contains("Theme.loadSurface(Prefs.int(this, \"bgPreset\", 0)") && act.contains("Theme.light = Sunlight.on") && act.contains("Theme.light = on") && panel.contains("themeRow(true)") && panel.contains("host.setSurfacePreset(i)") && panel.contains("host.pickSurfaceColor()"), "Settings has the background swatches, and the sunlight switch tells the theme");
        check(sun.contains("else Theme.surfaceColor(color)"), "the panels take the chosen background");
        check(act.contains("setLayerPaint(nightPaint)") && act.contains("Theme.videoMatrix()"), "the night mode dims the video too");
        check(act.contains("Prefs.setBool(this@MainActivity, \"sunlight\", false)") && act.contains("Prefs.setBool(this, \"nightMode\", false)"), "the night mode and the sunlight theme exclude each other");
        check(act.contains("HSVToColor") && act.contains("tr(\"Hue\")") && act.contains("tr(\"Saturation\")") && act.contains("tr(\"Brightness\")"), "the picker has hue, saturation and brightness");
        String docs = read("docs/settings-and-setup.md");
        check(docs.contains("Night mode") && docs.contains("colour theme") || docs.contains("Colour theme"), "the docs describe the colour theme and the night mode");
        for (String l : new String[] {"tr", "de", "zh"}) {
            String t = read("app/src/main/assets/i18n/" + l + ".tsv");
            check(t.contains("Night mode (dim red)\t") && t.contains("Pick a color\t") && t.contains("Sky blue\t") && t.contains("Background color\t") && t.contains("Plum\t"), l + ": the theme texts are translated");
        }

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
