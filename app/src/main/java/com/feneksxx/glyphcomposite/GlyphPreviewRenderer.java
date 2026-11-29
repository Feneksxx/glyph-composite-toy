package com.feneksxx.glyphcomposite;

/**
 * Generates simulated demo frames for {@link GlyphMatrixView} by feeding simulated device
 * state into {@link GlyphCompositeRenderer}.
 */
final class GlyphPreviewRenderer {
    static final int SIZE = GlyphCompositeRenderer.SIZE;

    enum Scene {
        ALL,
        CHARGING,
        VOLUME,
        NOTIFICATION,
        NOTIFICATION_WITH_CLOCK,
        /** Do Not Disturb with the flash switched off: clock, battery and only the quiet dot. */
        NOTIFICATION_QUIET,
        CLOCK,
        /** Clock and battery alone: the pictures on the battery style and size tiles. */
        BATTERY,
        VISUALIZER,
        NOTIFICATION_ONLY,
        STATUS_OVERLAY
    }

    private static final int DEMO_BATTERY_LEVEL = 70;
    private static final int DEMO_VOLUME_MAX = 16;
    private static final int DEMO_VOLUME_STATIC = 11;

    /** The preview plays the same timeline as the real toy, just with a shorter flash. */
    private static final long FLASH_WINDOW_MS = 3500L;
    private static final long QUIET_DOT_MS = 1600L;
    private static final long VOLUME_CYCLE_MS = 7600L;
    private static final long STATUS_HOLD_MS = 4000L;
    private static final long STATUS_GAP_MS = 1200L;
    private static final long STATUS_FADE_IN_MS = 250L;
    private static final long STATUS_FADE_OUT_MS = 450L;

    private final GlyphCompositeRenderer renderer = new GlyphCompositeRenderer();
    private final GlyphCompositeRenderer.FrameInput input = new GlyphCompositeRenderer.FrameInput();

    private int liveVolume = -1;
    private int liveVolumeMax = DEMO_VOLUME_MAX;

    /** Real volume from the phone's buttons; -1 goes back to the demo sweep of the slider. */
    void setLiveVolume(int current, int max) {
        liveVolume = current;
        liveVolumeMax = Math.max(1, max);
    }

    int[] render(Scene scene, GlyphSettings settings, long timeMs, String clockText, String dateText) {
        input.clockText = clockText;
        input.dateText = dateText;
        input.colonVisible = !settings.blinkColon || (timeMs % (2 * GlyphSettings.COLON_HALF_PERIOD_MS)) < GlyphSettings.COLON_HALF_PERIOD_MS;
        input.nowMs = timeMs;
        input.batteryLevel = DEMO_BATTERY_LEVEL;
        input.batteryCharging = false;
        input.batteryAnimSeconds = timeMs / 1000.0;
        input.volumeMax = DEMO_VOLUME_MAX;
        input.volumeCurrent = DEMO_VOLUME_STATIC;
        input.volumeAnimatedLevel = DEMO_VOLUME_STATIC / (float) DEMO_VOLUME_MAX;
        input.visualizerEnvelope = 1f;
        input.visualizerSeconds = timeMs / 1000.0;
        input.notificationFlashAlpha = 0f;
        input.notificationEndingProgress = 0f;
        input.notificationDotAlpha = 0f;
        input.notificationActiveCount = 1;
        input.notificationDotSpread = 1f;
        input.showStatusOverlay = false;
        input.statusAlpha = 1f;

        boolean origVisualizerEnabled = settings.visualizerEnabled;
        int origBatterySize = settings.batterySize;
        boolean origChargingLarge = settings.chargingLargeBattery;

        switch (scene) {
            case ALL:
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = false;
                input.showVisualizer = true;
                input.showNotifications = true;
                input.notificationDotAlpha = 1f;
                break;
            case CHARGING:
                input.showClock = true;
                input.showBattery = true;
                input.batteryCharging = true;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = false;
                break;
            case VOLUME:
                // The only scene with the volume bar: it appears when volume is being changed.
                int vol = liveVolume >= 0 ? liveVolume : volumeStep(timeMs);
                int volMax = liveVolume >= 0 ? liveVolumeMax : DEMO_VOLUME_MAX;
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = true;
                input.volumeMax = volMax;
                input.volumeCurrent = vol;
                input.volumeAnimatedLevel = vol / (float) volMax;
                input.showVisualizer = false;
                input.showNotifications = false;
                break;
            case NOTIFICATION:
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = false;
                input.showVisualizer = true;
                input.showNotifications = true;
                populateNotificationCycle(settings.notificationStyle, timeMs);
                break;
            case NOTIFICATION_WITH_CLOCK:
                input.showClock = true;
                settings.batterySize = GlyphBatteryStyles.SIZE_SMALL; // the large clock
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                populateNotificationCycle(settings.notificationStyle, timeMs);
                break;
            case NOTIFICATION_QUIET:
                // Do Not Disturb: no flash at all, the notification only leaves its quiet dot.
                input.showClock = true;
                input.colonVisible = true; // a still picture
                input.showBattery = true;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                input.notificationDotAlpha = 1f;
                break;
            case CLOCK:
                input.showClock = true;
                settings.batterySize = GlyphBatteryStyles.SIZE_SMALL; // the large clock
                input.colonVisible = true;
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = false;
                break;
            case BATTERY:
                input.showClock = true;
                input.colonVisible = true;
                settings.chargingLargeBattery = false;
                input.showBattery = true;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = false;
                break;
            case VISUALIZER:
                settings.visualizerEnabled = true;
                input.showClock = false;
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = true;
                input.showNotifications = false;
                break;
            case NOTIFICATION_ONLY:
                input.showClock = false;
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                populateNotificationCycle(settings.notificationStyle, timeMs);
                break;
            case STATUS_OVERLAY: {
                // 4 seconds of battery percent (with the same fades as on the phone), then the
                // normal clock for a moment, and again.
                long p = timeMs % (STATUS_HOLD_MS + STATUS_GAP_MS);
                float alpha = Math.min(Math.min(1f, p / (float) STATUS_FADE_IN_MS),
                        Math.min(1f, (STATUS_HOLD_MS - p) / (float) STATUS_FADE_OUT_MS));
                alpha = Math.max(0f, alpha);
                alpha = alpha * alpha * (3f - 2f * alpha);
                input.showStatusOverlay = p < STATUS_HOLD_MS;
                input.statusAlpha = alpha;
                input.showClock = !input.showStatusOverlay;
                input.showBattery = !input.showStatusOverlay;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                input.notificationDotAlpha = 1f;
                break;
            }
        }

        try {
            return renderer.render(settings, input);
        } finally {
            settings.visualizerEnabled = origVisualizerEnabled;
            settings.batterySize = origBatterySize;
            settings.chargingLargeBattery = origChargingLarge;
        }
    }

    /**
     * One full loop of the notification preview: the flash, its return into the dot and a quiet
     * moment. The app has to keep this scene up for at least this long, or the ending is cut off.
     */
    static long notificationCycleMs(int style) {
        boolean overlay = GlyphOverlayAnimations.isOverlayStyle(style);
        long transition = overlay ? GlyphOverlayAnimations.TRANSITION_MS
                : GlyphNotificationState.TRANSITION_MS;
        return FLASH_WINDOW_MS + transition + QUIET_DOT_MS;
    }

    private void populateNotificationCycle(int style, long timeMs) {
        boolean overlay = GlyphOverlayAnimations.isOverlayStyle(style);
        long enter = overlay ? GlyphOverlayAnimations.ENTER_MS : GlyphNotificationState.ENTER_FADE_MS;
        long transition = overlay ? GlyphOverlayAnimations.TRANSITION_MS
                : GlyphNotificationState.TRANSITION_MS;
        long cycle = notificationCycleMs(style);
        long elapsed = timeMs % cycle;
        // The preview walks through 1, 2 and 3 waiting notifications, one per cycle, so every
        // ending can be seen landing on every dot layout. Each cycle starts with the dots the
        // previous one ended with, just as a new notification finds them on the phone.
        long index = timeMs / cycle;
        int endCount = 1 + (int) (index % 3);
        int startCount = 1 + (int) ((index + 2) % 3);

        // The very same functions as on the phone. The quiet dot is always there when a cycle
        // starts (it is what the previous cycle ended in), so the shape grows out of it.
        input.notificationFlashAlpha = GlyphNotificationState.flashAlphaFor(
                elapsed, FLASH_WINDOW_MS, enter, transition);
        input.notificationEndingProgress = GlyphNotificationState.endingFor(
                elapsed, FLASH_WINDOW_MS, transition);
        input.notificationDotAlpha = GlyphNotificationState.dotAlphaForElapsed(
                elapsed, FLASH_WINDOW_MS, enter, transition, true);
        input.notificationActiveCount = GlyphNotificationState.dotCountFor(
                elapsed, FLASH_WINDOW_MS, startCount, endCount);
        input.notificationDotSpread = GlyphNotificationState.dotSpreadFor(
                elapsed, FLASH_WINDOW_MS, enter, transition);
    }

    private static int volumeStep(long t) {
        long p = t % VOLUME_CYCLE_MS;
        if (p < 2000L) return (int) (p * DEMO_VOLUME_MAX / 2000L);
        if (p < 3800L) return DEMO_VOLUME_MAX;
        if (p < 5800L) return DEMO_VOLUME_MAX - (int) ((p - 3800L) * DEMO_VOLUME_MAX / 2000L);
        return 0;
    }

    static boolean isStaticScene(Scene scene, GlyphSettings settings) {
        if (scene == Scene.CLOCK || scene == Scene.BATTERY || scene == Scene.NOTIFICATION_QUIET) {
            return true;
        }
        return scene == Scene.ALL && !settings.blinkColon && !settings.visualizerEnabled;
    }
}
