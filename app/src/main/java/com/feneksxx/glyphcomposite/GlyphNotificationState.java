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
    static final long TRANSITION_MS = 900L;
    static final long EXIT_FADE_MS = 700L;
    static final long DOT_EXIT_FADE_MS = 350L;

    private final Set<String> activeKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> postedTimes = new ConcurrentHashMap<>();

    private volatile long latestNotificationAt = 0L;
    private volatile long flashExitAt = 0L;
    private volatile long dotExitAt = 0L;
    private volatile long testNotificationAt = 0L;
    private volatile String latestKey = null;
    private volatile boolean overlayTiming = false;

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
        latestNotificationAt = nowMs;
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
            if (elapsed >= 0L && elapsed < FLASH_WINDOW_MS + transitionMs()) {
                return flashAlphaForElapsed(elapsed);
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
            if (elapsed >= 0L && elapsed < FLASH_WINDOW_MS + transitionMs()) {
                return Math.max(0f, Math.min(1f,
                        (elapsed - FLASH_WINDOW_MS) / (float) transitionMs()));
            }
        }
        if (flashExitAt != 0L) {
            return Math.max(0f, Math.min(1f,
                    (nowMs - flashExitAt) / (float) exitFadeMs()));
        }
        if (latestNotificationAt == 0L) return 0f;
        return Math.max(0f, Math.min(1f,
                (nowMs - latestNotificationAt - FLASH_WINDOW_MS) / (float) transitionMs()));
    }

    float dotAlphaAt(long nowMs) {
        if (testNotificationAt != 0L
                && flashAlphaForElapsed(nowMs - testNotificationAt) > 0f) {
            return 0f;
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
        long elapsed = nowMs - latestNotificationAt;
        if (elapsed < FLASH_WINDOW_MS) return 0f;
        if (elapsed < FLASH_WINDOW_MS + transitionMs()) {
            return (elapsed - FLASH_WINDOW_MS) / (float) transitionMs();
        }
        return 1f;
    }

    private float flashAlphaForElapsed(long elapsed) {
        if (elapsed < 0L || elapsed >= FLASH_WINDOW_MS + transitionMs()) return 0f;
        long enter = enterFadeMs();
        if (elapsed < enter) return elapsed / (float) enter;
        if (elapsed < FLASH_WINDOW_MS) return 1f;
        return 1f - (elapsed - FLASH_WINDOW_MS) / (float) transitionMs();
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
