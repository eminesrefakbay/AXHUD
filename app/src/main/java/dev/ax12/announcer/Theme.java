// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

/**
 * The colour theme: the accent colour (five presets, or any colour from the picker) and the night mode (everything dim and red, so that the
 * screen does not spoil the eyes' adaptation to the dark). The accent is the blue of the titles, the tile captions, the switches and the
 * selected rows; it follows the choice. The night mode turns every colour of the panels into a dim red of the same lightness, and the signal
 * colours into three reds that differ in brightness (good is dim, warning is stronger, bad is brightest). Plain Java, so it can be tested on a PC.
 */
public final class Theme {
    private Theme() {}

    public static final int DEFAULT_ACCENT = 0xFF4FC3F7;
    public static final int DEFAULT_TITLE = 0xFF9CDCFE;
    /** The five presets: sky blue (the original), green, amber, violet and coral. */
    public static final int[] PRESETS = {0xFF4FC3F7, 0xFF66BB6A, 0xFFFFB300, 0xFFB388FF, 0xFFFF7043};
    public static final int PRESET_COUNT = 5;
    /** The number of the choice "a colour from the picker". */
    public static final int CUSTOM = 5;

    public static final int NIGHT_ACCENT = 0xFFB00000;
    public static final int NIGHT_TITLE = 0xFFC80000;
    /** Red only (no green or blue), so that mapping a colour twice changes nothing. */
    public static final int NIGHT_GOOD = 0xFF700000, NIGHT_WARN = 0xFFA00000, NIGHT_BAD = 0xFFFF0000;
    /** How bright the red of the night mode gets at most (white text), and how much of that the video keeps. */
    public static final float NIGHT_PEAK = 0.80f, NIGHT_VIDEO = 0.55f;

    @SuppressWarnings("checkstyle:VisibilityModifier")
    public static volatile int preset = 0;
    public static volatile int custom = 0x4FC3F7;          // 24 bits, the picked colour
    public static volatile boolean night = false;

    /** The backgrounds of boxes, buttons and tiles: five presets (slate, the original; charcoal; navy; forest; plum) or a dark colour from the picker. */
    public static final int[] SURFACES = {0x1A222C, 0x1C1C1E, 0x14213D, 0x12261B, 0x2A1A33};
    public static final int SURFACE_DEFAULT = 0x1A222C;
    /** The darkest-family colours of the panels, measured from the original slate: a tile is a little lighter, a pressed tile much lighter. */
    private static final int[] FAMILY = {0x1A222C, 0x232C36, 0x2C3844, 0x4F6272, 0x11161C, 0x0B1016};
    /** How bright a picked background may be (the white text must stay readable on it). */
    public static final float SURFACE_MAX_BRIGHTNESS = 0.35f;

    public static volatile int surfacePreset = 0;
    public static volatile int surfaceCustom = 0x1A222C;
    /** Whether the light (sunlight) style is on: the backgrounds are then the light table's, not these. Set by the screen. */
    public static volatile boolean light = false;

    public static void loadSurface(int presetValue, int customRgb) {
        surfacePreset = clampPreset(presetValue);
        surfaceCustom = customRgb & 0xFFFFFF;
    }

    /** The slate or the chosen background, as 24 bits. */
    public static int surfaceBase() { return surfaceBase(surfacePreset, surfaceCustom); }

    public static int surfaceBase(int presetValue, int customRgb) {
        int p = clampPreset(presetValue);
        return p == CUSTOM ? (customRgb & 0xFFFFFF) : SURFACES[p];
    }

    /**
     * A colour of the dark style with the chosen background: the colours of the slate family keep their alpha and their distance from the
     * slate (a tile is a little lighter than a card, a pressed tile much lighter), moved onto the chosen background. Other colours stay.
     */
    public static int surfaceColor(int argb) {
        int base = surfaceBase();
        if (base == SURFACE_DEFAULT || light || night) return argb;
        int rgb = argb & 0xFFFFFF;
        boolean member = false;
        for (int f : FAMILY) if (f == rgb) { member = true; break; }
        if (!member) return argb;
        int out = argb & 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int d = ((rgb >> shift) & 255) - ((SURFACE_DEFAULT >> shift) & 255);
            int v = Math.max(0, Math.min(255, ((base >> shift) & 255) + d));
            out |= v << shift;
        }
        return out;
    }

    public static void load(int presetValue, int customRgb, boolean nightOn) {
        preset = clampPreset(presetValue);
        custom = customRgb & 0xFFFFFF;
        night = nightOn;
    }

    public static int clampPreset(int v) { return v >= 0 && v <= CUSTOM ? v : 0; }

    /** The accent colour of the choice (not the night one). */
    public static int choice() { return choice(preset, custom); }

    public static int choice(int presetValue, int customRgb) {
        int p = clampPreset(presetValue);
        return p == CUSTOM ? (0xFF000000 | (customRgb & 0xFFFFFF)) : PRESETS[p];
    }

    public static int accent() { return night ? NIGHT_ACCENT : choice(); }

    /** The colour of titles and headings: a lighter tone of the accent (the original light blue for the original accent). */
    public static int title() { return night ? NIGHT_TITLE : titleOf(choice()); }

    public static int titleOf(int accent) { return accent == DEFAULT_ACCENT ? DEFAULT_TITLE : ShapeGeometry.mix(accent, 0xFFFFFFFF, 0.45f); }

    /** Whether the accent is not the original one (then the sunlight table has no counterpart for it). */
    public static boolean customised() { return !night && choice() != DEFAULT_ACCENT; }

    /** The accent for light panels (the sunlight style): the same hue, dark enough to read on white. */
    public static int accentOnLight(int accent) { return ShapeGeometry.mix(accent, 0xFF000000, 0.5f); }

    public static int titleOnLight(int accent) { return ShapeGeometry.mix(accent, 0xFF000000, 0.6f); }

    /** A colour of the dark style: unchanged, or its dim red in the night mode. */
    public static int c(int color) { return night ? nightColor(color) : surfaceColor(color); }

    /** The lightness of a colour, 0 to 1. */
    public static float lightness(int argb) {
        return (0.2126f * ((argb >> 16) & 255) + 0.7152f * ((argb >> 8) & 255) + 0.0722f * (argb & 255)) / 255f;
    }

    /** The dim red of a colour: its lightness in the red channel only, so it keeps its alpha and its place in the order of brightness. */
    public static int nightColor(int argb) {
        int a = argb >>> 24;
        if ((argb & 0xFFFF) == 0) return argb;                 // already red only
        switch (argb | 0xFF000000) {
            case 0xFF66BB6A: return (a << 24) | (NIGHT_GOOD & 0xFFFFFF);          // good
            case 0xFFFFB300: case 0xFFFFC107: return (a << 24) | (NIGHT_WARN & 0xFFFFFF);          // warning
            case 0xFFEF5350: case 0xFFFF8A80: return (a << 24) | (NIGHT_BAD & 0xFFFFFF);           // bad
            case 0xFF4FC3F7: return (a << 24) | (NIGHT_ACCENT & 0xFFFFFF);
            case 0xFF9CDCFE: return (a << 24) | (NIGHT_TITLE & 0xFFFFFF);
            default: break;
        }
        int r = Math.round(255f * NIGHT_PEAK * lightness(argb));
        return (a << 24) | (Math.max(0, Math.min(255, r)) << 16);
    }

    /** The matrix (4 by 5, row by row) that turns the video red and dim: the red channel is the lightness times [NIGHT_VIDEO]. */
    public static float[] videoMatrix() {
        float k = NIGHT_VIDEO;
        return new float[] {
            0.2126f * k, 0.7152f * k, 0.0722f * k, 0, 0,
            0, 0, 0, 0, 0,
            0, 0, 0, 0, 0,
            0, 0, 0, 1, 0
        };
    }
}
