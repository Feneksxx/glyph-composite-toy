package com.feneksxx.glyphcomposite;

import android.content.SharedPreferences;

/**
 * Shared preference keys, defaults, brightness profiles, and migrations used across
 * the UI, preview renderer, notification listener, and toy service.
 */
final class GlyphSettings {
    static final String PREFS = "glyph_composite";

    static final String MASTER_BRIGHTNESS = "master_brightness";
    static final String CLOCK_BRIGHTNESS = "clock_brightness";
    static final String MUSIC_BRIGHTNESS = "music_brightness";
    static final String VOLUME_BRIGHTNESS = "volume_brightness";
    static final String BATTERY_BRIGHTNESS = "battery_brightness";
    static final String NOTIFICATION_BRIGHTNESS = "notification_brightness";
    static final String NOTIFICATION_FLASH_BRIGHTNESS = "notification_flash_brightness";

    static final String LARGE_CLOCK = "large_clock";
    static final String CLOCK_FONT = "clock_font";
    static final String CLOCK_TIME_FORMAT = "clock_time_format";
    static final String CLOCK_BLINK_COLON = "clock_blink_colon";
    static final String COMPACT_CHARGING_BATTERY = "compact_charging_battery";

    static final String VISUALIZER_ENABLED = "visualizer_enabled";
    static final String VISUALIZER_SCREEN_ON = "visualizer_screen_on";
    static final String VISUALIZER_SCREEN_OFF = "visualizer_screen_off";
    static final String VISUALIZER_STYLE = "visualizer_style";
    static final String VISUALIZER_SPEED = "visualizer_speed";

    static final String NOTIFICATION_STYLE = "notification_style";
    static final String NOTIFICATION_INVERT = "notification_invert";
    static final String NOTIFICATION_SMOOTHING = "notification_smoothing";
    static final String NOTIFICATION_CLOCK_GUARD = "notification_clock_guard";
    static final String NOTIFICATION_RESPECT_DND = "notification_respect_dnd";
    static final String NOTIFICATION_PACKAGES = "notification_packages";
    static final String NOTIFICATION_NONE = "__none__";

    static final String LONG_PRESS_ACTION = "long_press_action";
    static final String LIVE_DEVICE_PREVIEW = "live_device_preview";
    static final String LANGUAGE = "language";
    static final String LANGUAGE_SYSTEM = "system";
    static final String SETTINGS_VERSION = "settings_version";

    static final int FONT_DEFAULT = 0;
    static final int FONT_DOT = 1;
    static final int FONT_GRID = 2;
    static final int DEFAULT_CLOCK_FONT = FONT_DOT;

    static final int TIME_FORMAT_SYSTEM = 0;
    static final int TIME_FORMAT_24H = 1;
    static final int TIME_FORMAT_12H = 2;

    static final int LONG_PRESS_STATUS = 0;
    static final int LONG_PRESS_DISMISS_DOT = 1;
    static final int LONG_PRESS_TOGGLE_VISUALIZER = 2;
    static final int LONG_PRESS_CYCLE_PROFILE = 3;

    static final int MAX_BRIGHTNESS = 180;
    static final int MIN_MASTER_BRIGHTNESS = 18; // 10% floor prevents accidental blackout
    static final int DEFAULT_BRIGHTNESS = 120;
    static final int DEFAULT_MASTER_BRIGHTNESS = 180;

    static final int PROFILE_CUSTOM = -1;
    static final int PROFILE_MINIMAL = 0;
    static final int PROFILE_NOTHING = 1;
    static final int PROFILE_BRIGHT = 2;

    private static final int CURRENT_VERSION = 3;

    int master = DEFAULT_MASTER_BRIGHTNESS;
    int clock = DEFAULT_BRIGHTNESS;
    int music = DEFAULT_BRIGHTNESS;
    int volume = DEFAULT_BRIGHTNESS;
    int battery = DEFAULT_BRIGHTNESS;
    int notification = DEFAULT_BRIGHTNESS;
    int flash = DEFAULT_BRIGHTNESS;

    boolean largeClock = true;
    boolean compactCharging = true;
    int font = DEFAULT_CLOCK_FONT;
    int clockTimeFormat = TIME_FORMAT_SYSTEM;
    boolean blinkColon = false;

    boolean visualizerEnabled = true;
    boolean visualizerScreenOn = true;
    boolean visualizerScreenOff = true;
    int visualizerStyle = 0;
    int visualizerSpeed = 100;

    int notificationStyle = 0;
    boolean notificationInvert = true;
    int notificationSmoothing = 0;
    boolean clockGuard = true;
    boolean respectDnd = false;

    int longPressAction = LONG_PRESS_STATUS;
    boolean liveDevicePreview = false;

    static void migrate(SharedPreferences preferences) {
        if (preferences == null) return;
        int version = preferences.getInt(SETTINGS_VERSION, 0);
        if (version >= CURRENT_VERSION && preferences.contains(CLOCK_FONT)) return;
        SharedPreferences.Editor editor = preferences.edit();
        if (version < 1) {
            editor.putBoolean(LARGE_CLOCK, true);
        }
        if (version < 2) {
            // Dot matrix became the default clock font; preserve explicit Grid selection (2).
            if (preferences.getInt(CLOCK_FONT, 0) == 0) {
                editor.putInt(CLOCK_FONT, DEFAULT_CLOCK_FONT);
            }
        }
        if (!preferences.contains(CLOCK_FONT)) {
            editor.putInt(CLOCK_FONT, DEFAULT_CLOCK_FONT);
        }
        editor.putInt(SETTINGS_VERSION, CURRENT_VERSION).apply();
    }

    void load(SharedPreferences p) {
        if (p == null) return;
        master = clampMaster(p.getInt(MASTER_BRIGHTNESS, DEFAULT_MASTER_BRIGHTNESS));
        clock = clampComponent(p.getInt(CLOCK_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        music = clampComponent(p.getInt(MUSIC_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        volume = clampComponent(p.getInt(VOLUME_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        battery = clampComponent(p.getInt(BATTERY_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        notification = clampComponent(p.getInt(NOTIFICATION_BRIGHTNESS, DEFAULT_BRIGHTNESS));
        flash = clampComponent(p.getInt(NOTIFICATION_FLASH_BRIGHTNESS, DEFAULT_BRIGHTNESS));

        largeClock = p.getBoolean(LARGE_CLOCK, true);
        compactCharging = p.getBoolean(COMPACT_CHARGING_BATTERY, true);
        font = clamp(p.getInt(CLOCK_FONT, DEFAULT_CLOCK_FONT), 0, 2);
        clockTimeFormat = clamp(p.getInt(CLOCK_TIME_FORMAT, TIME_FORMAT_SYSTEM), 0, 2);
        blinkColon = p.getBoolean(CLOCK_BLINK_COLON, false);

        visualizerEnabled = p.getBoolean(VISUALIZER_ENABLED, true);
        visualizerScreenOn = p.getBoolean(VISUALIZER_SCREEN_ON, true);
        visualizerScreenOff = p.getBoolean(VISUALIZER_SCREEN_OFF, true);
        visualizerStyle = clamp(p.getInt(VISUALIZER_STYLE, 0), 0, 1);
        visualizerSpeed = clamp(p.getInt(VISUALIZER_SPEED, 100), 50, 200);

        notificationStyle = clamp(p.getInt(NOTIFICATION_STYLE, 0), 0, 11);
        notificationInvert = p.getBoolean(NOTIFICATION_INVERT, true);
        notificationSmoothing = clamp(p.getInt(NOTIFICATION_SMOOTHING, 0), 0, 1);
        clockGuard = p.getBoolean(NOTIFICATION_CLOCK_GUARD, true);
        respectDnd = p.getBoolean(NOTIFICATION_RESPECT_DND, false);

        longPressAction = clamp(p.getInt(LONG_PRESS_ACTION, LONG_PRESS_STATUS), 0, 3);
        liveDevicePreview = p.getBoolean(LIVE_DEVICE_PREVIEW, false);
    }

    int brightness(int componentValue) {
        if (componentValue <= 0) return 0;
        float component = Math.min(MAX_BRIGHTNESS, componentValue) / (float) MAX_BRIGHTNESS;
        float overall = clampMaster(master) / (float) MAX_BRIGHTNESS;
        return Math.round(component * overall * 255f);
    }

    static int clampMaster(int value) {
        return clamp(value, MIN_MASTER_BRIGHTNESS, MAX_BRIGHTNESS);
    }

    static int clampComponent(int value) {
        return clamp(value, 0, MAX_BRIGHTNESS);
    }

    static int[] profileValues(int profile) {
        // {master, clock, music, volume, battery, notification, flash}
        switch (profile) {
            case PROFILE_MINIMAL:
                return new int[] {108, 126, 72, 90, 72, 90, 108};
            case PROFILE_BRIGHT:
                return new int[] {180, 180, 162, 180, 162, 162, 180};
            case PROFILE_NOTHING:
            default:
                return new int[] {180, 120, 120, 120, 120, 120, 120};
        }
    }

    static void applyProfile(SharedPreferences preferences, int profile) {
        if (preferences == null) return;
        int[] v = profileValues(profile);
        preferences.edit()
                .putInt(MASTER_BRIGHTNESS, v[0])
                .putInt(CLOCK_BRIGHTNESS, v[1])
                .putInt(MUSIC_BRIGHTNESS, v[2])
                .putInt(VOLUME_BRIGHTNESS, v[3])
                .putInt(BATTERY_BRIGHTNESS, v[4])
                .putInt(NOTIFICATION_BRIGHTNESS, v[5])
                .putInt(NOTIFICATION_FLASH_BRIGHTNESS, v[6])
                .apply();
    }

    int matchingProfile() {
        for (int profile = PROFILE_MINIMAL; profile <= PROFILE_BRIGHT; profile++) {
            int[] v = profileValues(profile);
            if (master == v[0] && clock == v[1] && music == v[2] && volume == v[3]
                    && battery == v[4] && notification == v[5] && flash == v[6]) {
                return profile;
            }
        }
        return PROFILE_CUSTOM;
    }

    int nextProfile() {
        int current = matchingProfile();
        if (current == PROFILE_MINIMAL) return PROFILE_NOTHING;
        if (current == PROFILE_NOTHING) return PROFILE_BRIGHT;
        return PROFILE_MINIMAL;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
