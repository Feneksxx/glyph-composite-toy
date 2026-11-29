package com.feneksxx.glyphcomposite;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java state machine for notification flash, transition-to-dot, quiet dot, and clean
 * dismissal. Separated from {@link GlyphNotificationListener} for deterministic unit testing.
 */
final class GlyphNotificationState {
    static final long FLASH_WINDOW_MS = 10_000L;
    static final long ENTER_FADE_MS = 280L;
    /** The small styles shrink into the dot; long enough to follow the motion. */
    static final long TRANSITION_MS = 1600L;
    static final long EXIT_FADE_MS = 900L;
    static final long DOT_EXIT_FADE_MS = 350L;
    /** A test notification leaves its dot for a few seconds so you can see where it lands. */
    static final long TEST_DOT_HOLD_MS = 3_000L;
    static final long TEST_DOT_EXIT_MS = 700L;
    /** Picking a style in the app plays it on the matrix with a shorter flash than the real 10 s. */
    static final long PREVIEW_FLASH_WINDOW_MS = 4_500L;

    private final Set<String> activeKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> postedTimes = new ConcurrentHashMap<>();

    private volatile long latestNotificationAt = 0L;
    private volatile long flashExitAt = 0L;
    private volatile long dotExitAt = 0L;
    private volatile long testNotificationAt = 0L;
    private volatile String latestKey = null;
    private volatile boolean overlayTiming = false;
    /** Whether the quiet dot was already lit when the latest flash began (then it hands over). */
    private volatile boolean latestHadDot = false;
    private volatile boolean testHadDot = false;
    /** Length of the flash of the running test (a real notification always uses 10 s). */
    private volatile long testFlashWindowMs = FLASH_WINDOW_MS;
    /** How many quiet dots were lit when the latest flash began (they hand over to the shape). */
    private volatile int latestStartCount = 0;
    private volatile int testStartCount = 0;

    void setOverlayTiming(boolean overlay) {
        this.overlayTiming = overlay;
    }

    long enterFadeMs() {
        return overlayTiming ? GlyphOverlayAnimations.ENTER_MS : ENTER_FADE_MS;
    }

    long transitionMs() {
        return overlayTiming ? GlyphOverlayAnimations.TRANSITION_MS : TRANSITION_MS;
    }

    long exitFadeMs() {
        return overlayTiming ? GlyphOverlayAnimations.EXIT_MS : EXIT_FADE_MS;
    }

    synchronized void clearAll(long nowMs, boolean fadeOutIfActive) {
        boolean flashWasActive = isFlashVisibleAt(nowMs);
        boolean dotWasActive = !activeKeys.isEmpty();
        activeKeys.clear();
        postedTimes.clear();
        latestKey = null;
        latestNotificationAt = 0L;
        testNotificationAt = 0L;
        if (fadeOutIfActive && flashWasActive) {
            flashExitAt = nowMs;
            dotExitAt = 0L;
        } else if (fadeOutIfActive && dotWasActive) {
            flashExitAt = 0L;
            dotExitAt = nowMs;
        } else {
            flashExitAt = 0L;
            dotExitAt = 0L;
        }
    }

    synchronized void seedExistingKey(String key) {
        activeKeys.add(key);
        postedTimes.put(key, 0L);
    }

    /**
     * Records a posted notification. Returns true if this is a brand-new notification key
     * (so the caller should wake the device and play the flash); in-place updates to an
     * already tracked key do not restart the 10-second flash.
     */
    synchronized boolean onNotificationPosted(String key, long nowMs, boolean suppressFlash) {
        boolean dotShown = dotAlphaAt(nowMs) >= 0.5f;
        int countBefore = activeKeys.size();
        boolean isNew = activeKeys.add(key);
        if (!isNew) {
            return false;
        }
        dotExitAt = 0L;
        flashExitAt = 0L;
        if (suppressFlash) {
            // Keep quiet dot without triggering the bright 10-second flash (e.g. during DND).
            postedTimes.put(key, 0L);
            if (latestNotificationAt == 0L) {
                latestKey = key;
            }
            return false;
        }
        postedTimes.put(key, nowMs);
        long running = latestNotificationAt == 0L ? -1L : nowMs - latestNotificationAt;
        if (running >= enterFadeMs() && running < FLASH_WINDOW_MS) {
            // A flash is already playing at full size (several messages in a row): keep it
            // going and give it a fresh window, instead of collapsing it into the dot and
            // growing it again.
            latestNotificationAt = nowMs - enterFadeMs();
        } else {
            latestNotificationAt = nowMs;
            latestHadDot = dotShown;
            latestStartCount = countBefore;
        }
        latestKey = key;
        return true;
    }

    synchronized void onNotificationRemoved(String key, long nowMs) {
        boolean wasFlashing = isFlashVisibleAt(nowMs);
        activeKeys.remove(key);
        postedTimes.remove(key);
        if (activeKeys.isEmpty()) {
            latestKey = null;
            latestNotificationAt = 0L;
            if (wasFlashing) {
                // Only play the flash exit animation if a flash was actually visible;
                // dismissing an old notification only fades out the quiet dot.
                flashExitAt = nowMs;
                dotExitAt = 0L;
            } else {
                flashExitAt = 0L;
                dotExitAt = nowMs;
            }
        } else if (key.equals(latestKey)) {
            String replacement = newestActiveKey();
            latestKey = replacement;
            latestNotificationAt = replacement == null
                    ? 0L : postedTimes.getOrDefault(replacement, 0L);
            flashExitAt = 0L;
            dotExitAt = 0L;
        }
    }

    synchronized void triggerTestNotification(long nowMs) {
        triggerTestNotification(nowMs, FLASH_WINDOW_MS);
    }

    synchronized void triggerTestNotification(long nowMs, long flashWindowMs) {
        testHadDot = dotAlphaAt(nowMs) >= 0.5f;
        testStartCount = activeKeys.size();
        testFlashWindowMs = flashWindowMs;
        testNotificationAt = nowMs;
        flashExitAt = 0L;
        dotExitAt = 0L;
    }

    synchronized void dismissLocally(long nowMs) {
        boolean wasFlashing = isFlashVisibleAt(nowMs);
        boolean hadDot = !activeKeys.isEmpty() || testNotificationAt != 0L;
        activeKeys.clear();
        postedTimes.clear();
        latestKey = null;
        latestNotificationAt = 0L;
        testNotificationAt = 0L;
        if (wasFlashing) {
            flashExitAt = nowMs;
            dotExitAt = 0L;
        } else if (hadDot) {
            flashExitAt = 0L;
            dotExitAt = nowMs;
        }
    }

    int activeCount() {
        return activeKeys.size();
    }

    boolean isFlashVisibleAt(long nowMs) {
        return flashAlphaAt(nowMs) > 0f;
    }

    boolean isDotVisibleAt(long nowMs) {
        return dotAlphaAt(nowMs) > 0f;
    }

    float flashAlphaAt(long nowMs) {
        if (testNotificationAt != 0L) {
            long elapsed = nowMs - testNotificationAt;
            if (elapsed >= 0L && elapsed < testTotalMs()) {
                return flashAlphaFor(elapsed, testFlashWindowMs, enterFadeMs(), transitionMs());
            }
            testNotificationAt = 0L;
        }
        if (activeKeys.isEmpty()) {
            if (flashExitAt == 0L) return 0f;
            float exit = (nowMs - flashExitAt) / (float) exitFadeMs();
            if (exit >= 1f) {
                flashExitAt = 0L;
                return 0f;
            }
            return Math.max(0f, 1f - exit);
        }
        if (latestNotificationAt == 0L) return 0f;
        return flashAlphaForElapsed(nowMs - latestNotificationAt);
    }

    float endingProgressAt(long nowMs) {
        if (testNotificationAt != 0L) {
            long elapsed = nowMs - testNotificationAt;
            if (elapsed >= 0L && elapsed < testTotalMs()) {
                return Math.max(0f, Math.min(1f,
                        (elapsed - testFlashWindowMs) / (float) transitionMs()));
            }
        }
        if (flashExitAt != 0L) {
            return Math.max(0f, Math.min(1f,
                    (nowMs - flashExitAt) / (float) exitFadeMs()));
        }
        if (latestNotificationAt == 0L) return 0f;
        return endingFor(nowMs - latestNotificationAt, FLASH_WINDOW_MS, transitionMs());
    }

    float dotAlphaAt(long nowMs) {
        if (testNotificationAt != 0L) {
            long elapsed = nowMs - testNotificationAt;
            if (elapsed >= 0L && elapsed < testTotalMs()) return testDotAlpha(elapsed);
        }
        if (activeKeys.isEmpty()) {
            if (dotExitAt == 0L) return 0f;
            float exit = (nowMs - dotExitAt) / (float) DOT_EXIT_FADE_MS;
            if (exit >= 1f) {
                dotExitAt = 0L;
                return 0f;
            }
            return Math.max(0f, 1f - exit);
        }
        if (latestNotificationAt == 0L) return 1f;
        return dotAlphaForElapsed(nowMs - latestNotificationAt, FLASH_WINDOW_MS, enterFadeMs(),
                transitionMs(), latestHadDot);
    }

    /**
     * How many quiet dots to draw now (0 or 1 = the middle one only, 2 adds the left one, 3 the
     * right one too). While a flash plays it is the number the notification found, so the dots
     * that were already there hand over to the shape; once the shape lands it is the new number.
     */
    int dotCountAt(long nowMs) {
        int now = activeKeys.size();
        if (testNotificationAt != 0L) {
            long elapsed = nowMs - testNotificationAt;
            if (elapsed >= 0L && elapsed < testTotalMs()) {
                return dotCountFor(elapsed, testFlashWindowMs, testStartCount, now);
            }
        }
        if (now == 0 || latestNotificationAt == 0L) return now;
        return dotCountFor(nowMs - latestNotificationAt, FLASH_WINDOW_MS, latestStartCount, now);
    }

    /** 0..1: how far the side dots are from the middle one (1 = on their own LEDs). */
    float dotSpreadAt(long nowMs) {
        if (testNotificationAt != 0L) {
            long elapsed = nowMs - testNotificationAt;
            if (elapsed >= 0L && elapsed < testTotalMs()) {
                return dotSpreadFor(elapsed, testFlashWindowMs, enterFadeMs(), transitionMs());
            }
        }
        if (activeKeys.isEmpty() || latestNotificationAt == 0L) return 1f;
        return dotSpreadFor(nowMs - latestNotificationAt, FLASH_WINDOW_MS, enterFadeMs(),
                transitionMs());
    }

    /** True while the flash or the dot is changing, i.e. while frames must keep coming. */
    boolean isAnimatingAt(long nowMs) {
        if (flashAlphaAt(nowMs) > 0f) return true;
        // A test also keeps its dot lit for a few seconds and then fades it: those frames have
        // to be drawn too, otherwise the dot would stay on until the next minute change.
        if (testActiveAt(nowMs)) return true;
        float dot = dotAlphaAt(nowMs);
        return dot > 0f && dot < 1f;
    }

    private boolean testActiveAt(long nowMs) {
        if (testNotificationAt == 0L) return false;
        long elapsed = nowMs - testNotificationAt;
        return elapsed >= 0L && elapsed < testTotalMs();
    }

    private long testTotalMs() {
        return testFlashWindowMs + transitionMs() + TEST_DOT_HOLD_MS + TEST_DOT_EXIT_MS;
    }

    private float testDotAlpha(long elapsed) {
        long land = testFlashWindowMs + transitionMs();
        if (elapsed < land) {
            return dotAlphaForElapsed(elapsed, testFlashWindowMs, enterFadeMs(), transitionMs(),
                    testHadDot);
        }
        if (testHadDot || elapsed < land + TEST_DOT_HOLD_MS) return 1f;
        return Math.max(0f, 1f - (elapsed - land - TEST_DOT_HOLD_MS) / (float) TEST_DOT_EXIT_MS);
    }

    private float flashAlphaForElapsed(long elapsed) {
        return flashAlphaFor(elapsed, FLASH_WINDOW_MS, enterFadeMs(), transitionMs());
    }

    // ------------------------------------------------------------------ timeline
    //
    // The timeline of one flash as pure functions of the time since it started, so the real
    // toy and the in-app preview play exactly the same thing.

    /** 0..1 while the shape is born, 1 while it plays, then it counts down during the ending. */
    static float flashAlphaFor(long elapsed, long flashWindow, long enter, long transition) {
        if (elapsed < 0L || elapsed >= flashWindow + transition) return 0f;
        if (elapsed < enter) return elapsed / (float) enter;
        if (elapsed < flashWindow) return 1f;
        return 1f - (elapsed - flashWindow) / (float) transition;
    }

    /** 0 while the flash plays, 0..1 while the shape shrinks back into the dot. */
    static float endingFor(long elapsed, long flashWindow, long transition) {
        if (elapsed <= flashWindow) return 0f;
        return Math.max(0f, Math.min(1f, (elapsed - flashWindow) / (float) transition));
    }

    /**
     * The quiet dot around one flash. Start: a dot that was already lit hands over to the
     * animation (fades while the shape grows out of it); with no dot yet, a point appears and is
     * taken over the same way. End: the dot stays dark until the shape has landed in it, then
     * lights up ({@link GlyphOverlayAnimations#landingDotAlpha}).
     */
    static float dotAlphaForElapsed(long elapsed, long flashWindow, long enter, long transition,
            boolean hadDot) {
        if (elapsed < flashWindow) {
            if (elapsed >= enter) return 0f;
            float p = Math.max(0f, elapsed / (float) enter);
            return hadDot ? 1f - p : 2.4f * p * (1f - p);
        }
        if (elapsed < flashWindow + transition) {
            return GlyphOverlayAnimations.landingDotAlpha(endingFor(elapsed, flashWindow, transition));
        }
        return 1f;
    }

    /** Dots to draw: the old number while the flash plays, the new one when it has landed. */
    static int dotCountFor(long elapsed, long flashWindow, int startCount, int endCount) {
        return elapsed < flashWindow ? startCount : endCount;
    }

    /**
     * Where the side dots are. Start: they glide into the middle dot as the shape is born. End:
     * once the shape has landed in the middle dot, they glide out of it onto their own LEDs
     * (10, 4) and (14, 4), arriving exactly when the ending is over. In between they are
     * hidden (the dot is dark), so only the position at the two ends matters.
     */
    static float dotSpreadFor(long elapsed, long flashWindow, long enter, long transition) {
        if (elapsed < 0L) return 1f;
        if (elapsed < enter) {
            float p = elapsed / (float) enter;
            return 1f - p * p * (3f - 2f * p);
        }
        if (elapsed < flashWindow) return 0f;
        if (elapsed < flashWindow + transition) {
            return GlyphOverlayAnimations.landingSpread(
                    endingFor(elapsed, flashWindow, transition));
        }
        return 1f;
    }

    private String newestActiveKey() {
        String newest = null;
        long newestTime = Long.MIN_VALUE;
        for (String key : activeKeys) {
            long time = postedTimes.getOrDefault(key, 0L);
            if (time > newestTime) {
                newestTime = time;
                newest = key;
            }
        }
        return newest;
    }
}
