package com.feneksxx.glyphcomposite;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Listens for user-selected app notifications, filters noisy background updates,
 * and drives {@link GlyphNotificationState} for the Glyph Matrix flash & quiet dot.
 */
public class GlyphNotificationListener extends NotificationListenerService {
    static final GlyphNotificationState STATE = new GlyphNotificationState();

    private static volatile GlyphNotificationListener instance;
    private static volatile Set<String> allowedPackages = Collections.emptySet();
    private static volatile boolean notificationsDisabled;

    static void setOverlayTiming(boolean overlayStyle) {
        STATE.setOverlayTiming(overlayStyle);
    }

    static boolean isConnected() {
        return instance != null;
    }

    @Override public void onListenerConnected() {
        instance = this;
        SharedPreferences prefs = getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(GlyphSettings.NOTIFICATION_PACKAGES,
                Collections.emptySet());
        applySavedPackages(saved);
        refreshActiveNotifications();
    }

    private static void applySavedPackages(Set<String> saved) {
        notificationsDisabled = saved.contains(GlyphSettings.NOTIFICATION_NONE);
        HashSet<String> allowed = new HashSet<>(saved);
        allowed.remove(GlyphSettings.NOTIFICATION_NONE);
        allowedPackages = Collections.unmodifiableSet(allowed);
    }

    private void refreshActiveNotifications() {
        STATE.clearAll(System.currentTimeMillis(), false);
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (RuntimeException ignored) {
            return;
        }
        if (active == null) return;
        for (StatusBarNotification sbn : active) {
            if (isRelevantNotification(sbn)) {
                STATE.seedExistingKey(sbn.getKey());
            }
        }
        requestGlyphRender(false);
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (!isRelevantNotification(sbn)) return;
        boolean suppressFlash = shouldSuppressFlashForDnd();
        boolean shouldFlash = STATE.onNotificationPosted(
                sbn.getKey(), System.currentTimeMillis(), suppressFlash);
        if (shouldFlash || !suppressFlash) {
            requestGlyphRender(shouldFlash);
        } else {
            // DND suppressed the bright flash; still update the quiet dot without wake lock.
            requestGlyphRender(false);
        }
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        long now = System.currentTimeMillis();
        boolean wasFlashing = STATE.isFlashVisibleAt(now);
        STATE.onNotificationRemoved(sbn.getKey(), now);
        requestGlyphRender(wasFlashing);
    }

    private boolean shouldSuppressFlashForDnd() {
        SharedPreferences prefs = getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(GlyphSettings.NOTIFICATION_RESPECT_DND, false)) {
            return false;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null
                && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
    }

    private boolean isRelevantNotification(StatusBarNotification sbn) {
        if (sbn == null) return false;
        Notification notification = sbn.getNotification();
        if (notification == null) return false;
        if (getPackageName().equals(sbn.getPackageName())) return false;
        if (notificationsDisabled) return false;
        if (!allowedPackages.isEmpty() && !allowedPackages.contains(sbn.getPackageName())) {
            return false;
        }
        if ((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0) return false;
        if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        if ((notification.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) return false;
        if (Notification.CATEGORY_TRANSPORT.equals(notification.category)
                || Notification.CATEGORY_PROGRESS.equals(notification.category)
                || Notification.CATEGORY_SERVICE.equals(notification.category)
                || Notification.CATEGORY_SYSTEM.equals(notification.category)) {
            return false;
        }
        if (notification.extras != null) {
            if (notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return false;
            int maxProgress = notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0);
            boolean indeterminate = notification.extras.getBoolean(
                    Notification.EXTRA_PROGRESS_INDETERMINATE, false);
            if (maxProgress > 0 || indeterminate) return false;
        }
        RankingMap rankingMap = getCurrentRanking();
        if (rankingMap != null) {
            Ranking ranking = new Ranking();
            if (rankingMap.getRanking(sbn.getKey(), ranking)
                    && ranking.getImportance() <= NotificationManager.IMPORTANCE_MIN) {
                return false;
            }
        }
        return true;
    }

    static void setAllowedPackages(Set<String> packages) {
        applySavedPackages(packages);
        STATE.clearAll(System.currentTimeMillis(), true);
        GlyphNotificationListener service = instance;
        if (service != null) service.refreshActiveNotifications();
    }

    /** Plays the notification animation without consulting app filters. */
    static void showTestNotification() {
        STATE.triggerTestNotification(System.currentTimeMillis());
    }

    /** Clears the active Glyph flash/dot locally (e.g. via long press) without cancelling system notifications. */
    static void dismissCurrentGlyph() {
        STATE.dismissLocally(System.currentTimeMillis());
    }

    @Override public void onListenerDisconnected() {
        if (instance == this) instance = null;
        STATE.clearAll(System.currentTimeMillis(), true);
        super.onListenerDisconnected();
    }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        STATE.clearAll(System.currentTimeMillis(), false);
        super.onDestroy();
    }

    private void requestGlyphRender(boolean wakeForFlash) {
        Intent intent = new Intent(CompositeGlyphToyService.ACTION_RENDER_NOTIFICATION)
                .setPackage(getPackageName())
                .putExtra(CompositeGlyphToyService.EXTRA_WAKE_FOR_FLASH, wakeForFlash);
        sendBroadcast(intent);
    }

    static boolean shouldShowNotificationFlash() {
        return STATE.isFlashVisibleAt(System.currentTimeMillis());
    }

    static boolean shouldShowNotificationDot() {
        return STATE.isDotVisibleAt(System.currentTimeMillis());
    }

    static float notificationFlashAlpha() {
        return STATE.flashAlphaAt(System.currentTimeMillis());
    }

    static float notificationEndingProgress() {
        return STATE.endingProgressAt(System.currentTimeMillis());
    }

    static float notificationDotAlpha() {
        return STATE.dotAlphaAt(System.currentTimeMillis());
    }

    static int activeNotificationCount() {
        return STATE.activeCount();
    }
}
