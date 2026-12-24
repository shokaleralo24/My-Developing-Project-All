package com.rasvibe;

import android.content.Context;
import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

/**
 * App-wide theme: Light / Dark / Custom color.
 * The app UI is designed with dark colors; in Light mode every color goes
 * through c() (normal screens) or v() (controls shown over the video) and is
 * converted to a matching light-theme color.
 *
 * Custom mode is a real solid-color theme (no tint over Light/Dark):
 *  - the main background IS the chosen color,
 *  - cards / menus / dialogs are slightly lighter (or darker) shades of the same color,
 *  - text and icons are white or dark, whichever is readable on the chosen color,
 *  - buttons / highlights use a contrasting shade of the same color,
 *  - red / green / yellow status colors are kept but moved to a readable brightness,
 *  - black video scrims and shadows are never recolored.
 */
public final class RasTheme {

    public static final String PREFS = "RasVibePrefs";
    public static final String KEY_LIGHT = "app_theme_light";
    public static final String KEY_CUSTOM = "app_theme_custom";
    public static final String KEY_ACCENT = "app_theme_accent";

    public static final int DEFAULT_ACCENT = Color.rgb(56, 189, 248);

    private static final int DARK_TEXT = Color.rgb(15, 23, 42);
    /** Lightness of the darkest layer in the app's (dark) design: this layer becomes the chosen color. */
    private static final float DESIGN_BASE_L = 0.10f;

    private static boolean light = false;
    private static boolean custom = false;
    private static int accent = DEFAULT_ACCENT;

    // Custom palette (derived from the chosen color)
    private static float bgH = 198f, bgS = 0.93f, bgL = 0.6f;
    private static boolean bgDark = false;     // chosen color is dark -> white text
    private static int textColor = Color.WHITE;
    private static float accH = 198f, accS = 0.9f, accL = 0.7f;

    private RasTheme() {}

    public static void load(Context context) {
        android.content.SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        custom = p.getBoolean(KEY_CUSTOM, false);
        setAccentInternal(p.getInt(KEY_ACCENT, DEFAULT_ACCENT));
        light = custom ? !bgDark : p.getBoolean(KEY_LIGHT, false);
    }

    public static boolean isLight() {
        return light;
    }

    public static boolean isCustom() {
        return custom;
    }

    /** The color chosen for the custom theme (also remembered while Light/Dark is used). */
    public static int getAccent() {
        return accent;
    }

    public static void setLight(Context context, boolean value) {
        light = value;
        custom = false;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LIGHT, value)
                .putBoolean(KEY_CUSTOM, false)
                .apply();
    }

    /** Turns on the solid custom color theme. Light/dark text is picked automatically from the color. */
    public static void setCustom(Context context, int color) {
        custom = true;
        setAccentInternal(color);
        light = !bgDark;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CUSTOM, true)
                .putInt(KEY_ACCENT, accent)
                .apply();
    }

    private static void setAccentInternal(int color) {
        accent = ColorUtils.setAlphaComponent(color, 255);
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(accent, hsl);
        bgH = hsl[0];
        bgS = hsl[1];
        bgL = hsl[2];
        bgDark = ColorUtils.calculateLuminance(accent) < 0.42;
        textColor = bgDark ? Color.WHITE : DARK_TEXT;
        accH = bgH;
        accS = Math.max(0.55f, bgS);
        if (bgS < 0.08f) accS = bgS; // grey / black / white theme -> grey accent
        if (bgDark) {
            accL = clamp(Math.max(bgL + 0.38f, 0.66f), 0.55f, 0.86f);
        } else {
            accL = clamp(Math.min(bgL - 0.38f, 0.36f), 0.14f, 0.45f);
        }
    }

    /** "#rrggbb" of the custom color, or "" when the custom theme is off (used by HTML pages). */
    public static String accentHex() {
        if (!custom) return "";
        return String.format("#%06x", accent & 0xFFFFFF);
    }

    /**
     * Preview colors for a color that is not applied yet:
     * {background, card, text, secondary text, button, button text}.
     */
    public static int[] previewPalette(int color) {
        boolean oc = custom, ol = light;
        int oa = accent;
        custom = true;
        setAccentInternal(color);
        int[] out = new int[]{
                c(Color.rgb(18, 24, 38)),
                c(Color.argb(255, 35, 48, 67)),
                c(Color.WHITE),
                c(Color.rgb(148, 163, 184)),
                c(Color.rgb(56, 189, 248)),
                0
        };
        out[5] = textOn(out[4]);
        custom = oc;
        light = ol;
        setAccentInternal(oa);
        return out;
    }

    /** Theme color for normal screens, menus and dialogs. */
    public static int c(int color) {
        return map(color, false);
    }

    /** Theme color for player controls drawn over the video (scrims follow the theme too). */
    public static int v(int color) {
        return map(color, true);
    }

    /**
     * Color for text / seek bar drawn directly on the video (over the dark scrim).
     * Kept unchanged in every theme so it stays readable and never tints the picture.
     */
    public static int onVideo(int color) {
        return color;
    }

    /** Readable text / icon color on top of the given (already themed) background. */
    public static int textOn(int background) {
        if (!light && !custom) return Color.WHITE;
        if (Color.alpha(background) < 100) {
            if (custom) return textColor;
            return light ? DARK_TEXT : Color.WHITE;
        }
        int opaque = ColorUtils.setAlphaComponent(background, 255);
        return ColorUtils.calculateLuminance(opaque) < 0.42 ? Color.WHITE : DARK_TEXT;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double contrast(int a, int b) {
        double la = ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(a, 255));
        double lb = ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(b, 255));
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Solid custom theme: every design color is rebuilt from the chosen color. */
    private static int customize(int color) {
        int a = Color.alpha(color);
        if (a == 0) return color;
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        if (r == 0 && g == 0 && b == 0) return color; // shadows, dim layers, video scrims stay black

        float[] hsl = new float[3];
        ColorUtils.RGBToHSL(r, g, b, hsl);
        float h = hsl[0], s = hsl[1], l = hsl[2];
        boolean grey = (r == g && g == b) || s < 0.10f;
        boolean blueFamily = h >= 180f && h <= 250f;

        if (!grey && blueFamily && s >= 0.45f && l >= 0.28f && l <= 0.82f) {
            // Accent family (buttons, highlights, selections) -> contrasting shade of the chosen color
            float nl = clamp(accL + (l - 0.60f) * 0.35f, 0.08f, 0.92f);
            return ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(new float[]{accH, accS, nl}), a);
        }

        if (grey || blueFamily) {
            if (l <= 0.5f) {
                // Background layers: the base layer is exactly the chosen color,
                // higher layers (cards, menus, dialogs) step away from it.
                float d = (l - DESIGN_BASE_L) * 0.9f;
                float dir = bgL <= 0.72f ? 1f : -1f;
                float nl = clamp(bgL + dir * d, 0.02f, 0.98f);
                return ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(new float[]{bgH, bgS, nl}), a);
            }
            // Text / icons / dividers: readable color; secondary text is softened towards the background
            float soft = clamp((1f - l) / 0.5f, 0f, 1f) * 0.42f;
            int out = ColorUtils.blendARGB(textColor, accent, soft);
            return ColorUtils.setAlphaComponent(out, a);
        }

        // Status colors (red / green / yellow / orange): keep the hue, make sure they are readable
        if (a >= 120 && contrast(color, accent) < 2.2) {
            float nl = bgDark ? Math.max(l, Math.min(0.85f, bgL + 0.42f)) : Math.min(l, Math.max(0.18f, bgL - 0.42f));
            return ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(new float[]{h, s, nl}), a);
        }
        return color;
    }

    private static int map(int color, boolean overVideo) {
        if (custom) return customize(color);
        if (!light) return color;
        int a = Color.alpha(color);
        if (a == 0) return color;
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);

        // Pure black layers (shadows, dim layers, video scrims) always stay dark,
        // so no pale veil is ever drawn over the video picture.
        if (r == 0 && g == 0 && b == 0) {
            return color;
        }

        float[] hsl = new float[3];
        ColorUtils.RGBToHSL(r, g, b, hsl);
        float s = hsl[1];
        float l = hsl[2];
        float nl;

        boolean accentColor = s >= 0.45f && l >= 0.30f && l <= 0.72f;
        if (accentColor) {
            // Bright accent colors get a little deeper so they stay readable on light backgrounds
            nl = l > 0.5f ? Math.max(0.36f, l - 0.17f) : l;
        } else if (l <= 0.5f) {
            // Dark backgrounds / cards -> light backgrounds / cards (layer order is kept)
            nl = 1f - l * 0.6f;
        } else {
            // Light text / icons -> dark text / icons
            nl = Math.max(0.10f, 1.1f - l);
        }
        hsl[2] = Math.min(0.98f, Math.max(0f, nl));
        int out = ColorUtils.HSLToColor(hsl);
        return ColorUtils.setAlphaComponent(out, a);
    }
}
