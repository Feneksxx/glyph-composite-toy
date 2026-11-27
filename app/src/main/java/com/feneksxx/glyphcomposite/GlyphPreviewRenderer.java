package com.feneksxx.glyphcomposite;

/**
 * Generates simulated demo frames for {@link GlyphMatrixView} and live-on-device previews
 * by feeding simulated device state into {@link GlyphCompositeRenderer}.
 */
final class GlyphPreviewRenderer {
    static final int SIZE = GlyphCompositeRenderer.SIZE;

    enum Scene {
        ALL,
        CHARGING,
        VOLUME,
        NOTIFICATION,
        NOTIFICATION_WITH_CLOCK,
        CLOCK,
        VISUALIZER,
        NOTIFICATION_ONLY,
        STATUS_OVERLAY
    }

    private static final int DEMO_BATTERY_LEVEL = 70;
    private static final int DEMO_VOLUME_MAX = 16;
    private static final int DEMO_VOLUME_STATIC = 11;

    private static final long ENTER_FADE_MS = 280L;
    private static final long FLASH_WINDOW_MS = 3500L;
    private static final long TRANSITION_MS = 900L;
    private static final long QUIET_DOT_MS = 1600L;
    private static final long VOLUME_CYCLE_MS = 7600L;

    private final GlyphCompositeRenderer renderer = new GlyphCompositeRenderer();
    private final GlyphCompositeRenderer.FrameInput input = new GlyphCompositeRenderer.FrameInput();

    int[] render(Scene scene, GlyphSettings settings, long timeMs, String clockText, String dateText) {
        input.clockText = clockText;
        input.dateText = dateText;
        input.colonVisible = !settings.blinkColon || (timeMs % 1000L) < 600L;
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
        input.showStatusOverlay = false;

        boolean origVisualizerEnabled = settings.visualizerEnabled;
        boolean origLargeClock = settings.largeClock;

        switch (scene) {
            case ALL:
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = true;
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
                int vol = volumeStep(timeMs);
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = true;
                input.volumeCurrent = vol;
                input.volumeAnimatedLevel = vol / (float) DEMO_VOLUME_MAX;
                input.showVisualizer = false;
                input.showNotifications = false;
                break;
            case NOTIFICATION:
                input.showClock = true;
                input.showBattery = true;
                input.showVolume = true;
                input.showVisualizer = true;
                input.showNotifications = true;
                populateNotificationCycle(settings.notificationStyle, timeMs);
                break;
            case NOTIFICATION_WITH_CLOCK:
                input.showClock = true;
                settings.largeClock = true;
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                populateNotificationCycle(settings.notificationStyle, timeMs);
                break;
            case CLOCK:
                input.showClock = true;
                settings.largeClock = true;
                input.colonVisible = true;
                input.showBattery = false;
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
            case STATUS_OVERLAY:
                input.showStatusOverlay = true;
                input.showClock = false;
                input.showBattery = false;
                input.showVolume = false;
                input.showVisualizer = false;
                input.showNotifications = true;
                input.notificationDotAlpha = 1f;
                break;
        }

        try {
            return renderer.render(settings, input);
        } finally {
            settings.visualizerEnabled = origVisualizerEnabled;
            settings.largeClock = origLargeClock;
        }
    }

    private void populateNotificationCycle(int style, long timeMs) {
        boolean overlay = GlyphOverlayAnimations.isOverlayStyle(style);
        long enter = overlay ? GlyphOverlayAnimations.ENTER_MS : ENTER_FADE_MS;
        long transition = overlay ? GlyphOverlayAnimations.TRANSITION_MS : TRANSITION_MS;
        long elapsed = timeMs % (FLASH_WINDOW_MS + transition + QUIET_DOT_MS);

        if (elapsed < enter) {
            input.notificationFlashAlpha = elapsed / (float) enter;
        } else if (elapsed < FLASH_WINDOW_MS) {
            input.notificationFlashAlpha = 1f;
        } else if (elapsed < FLASH_WINDOW_MS + transition) {
            input.notificationFlashAlpha = 1f - (elapsed - FLASH_WINDOW_MS) / (float) transition;
        } else {
            input.notificationFlashAlpha = 0f;
        }

        input.notificationEndingProgress = elapsed < FLASH_WINDOW_MS ? 0f
                : Math.max(0f, Math.min(1f, (elapsed - FLASH_WINDOW_MS) / (float) transition));

        if (elapsed < FLASH_WINDOW_MS) {
            input.notificationDotAlpha = 0f;
        } else if (elapsed < FLASH_WINDOW_MS + transition) {
            input.notificationDotAlpha = (elapsed - FLASH_WINDOW_MS) / (float) transition;
        } else {
            input.notificationDotAlpha = 1f;
        }
    }

    private static int volumeStep(long t) {
        long p = t % VOLUME_CYCLE_MS;
        if (p < 2000L) return (int) (p * DEMO_VOLUME_MAX / 2000L);
        if (p < 3800L) return DEMO_VOLUME_MAX;
        if (p < 5800L) return DEMO_VOLUME_MAX - (int) ((p - 3800L) * DEMO_VOLUME_MAX / 2000L);
        return 0;
    }

    static boolean isStaticScene(Scene scene, GlyphSettings settings) {
        if (scene == Scene.CLOCK || scene == Scene.STATUS_OVERLAY) return true;
        return scene == Scene.ALL && !settings.blinkColon && !settings.visualizerEnabled;
    }
}
