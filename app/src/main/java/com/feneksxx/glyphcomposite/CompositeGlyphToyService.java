package com.feneksxx.glyphcomposite;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.PowerManager;
import android.text.format.DateFormat;
import android.util.Log;

import com.nothing.ketchum.Glyph;
import com.nothing.ketchum.GlyphException;
import com.nothing.ketchum.GlyphMatrixManager;
import com.nothing.ketchum.GlyphToy;

import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

/**
 * One-screen Glyph Toy: clock, notification dot & flash, battery/charging, volume bar,
 * bottom music visualizer, and long-press status overlay / actions.
 */
public class CompositeGlyphToyService extends Service {
    private static final String TAG = "GlyphCompositeToy";
    public static final String ACTION_RENDER_TEST_NOTIFICATION =
            "com.feneksxx.glyphcomposite.RENDER_TEST_NOTIFICATION";
    public static final String ACTION_RENDER_NOTIFICATION =
            "com.feneksxx.glyphcomposite.RENDER_NOTIFICATION";
    public static final String EXTRA_WAKE_FOR_FLASH = "wake_for_flash";

    private static final long DOT_VOLUME_ANIMATION_MS = 140L;
    private static final long VOLUME_HOLD_MS = 3500L;
    private static final long STATUS_OVERLAY_HOLD_MS = 4000L;
    private static final long ANIMATION_FRAME_DELAY_MS = 80L;
    private static final long POWER_SAVE_ANIMATION_FRAME_DELAY_MS = 111L;
    private static final long COMPACT_CHARGING_FRAME_DELAY_MS = 166L;
    private static final long OVERLAY_ANIMATION_FRAME_DELAY_MS = 50L;
    private static final long NOTIFICATION_WAKE_LOCK_MS = 12_000L;
    private static final int SDK_INTENSITY_SCALE = 16; // GlyphMatrixUtils maps 0..255 -> 0..4080

    private final GlyphSettings settings = new GlyphSettings();
    private final GlyphCompositeRenderer renderer = new GlyphCompositeRenderer();
    private final GlyphCompositeRenderer.FrameInput frameInput =
            new GlyphCompositeRenderer.FrameInput();
    private final int[] submittedPixels = new int[Phone3LedLayout.PIXEL_COUNT];
    private final int[] scaledPixels = new int[Phone3LedLayout.PIXEL_COUNT];
    private boolean hasSubmittedFrame;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile GlyphMatrixManager manager;
    private AudioManager audioManager;
    private MediaSessionManager mediaSessionManager;
    private ComponentName notificationListenerComponent;
    private PowerManager powerManager;
    private PowerManager.WakeLock notificationWakeLock;
    private SharedPreferences preferences;

    private float visualizerEnvelope = 0f;
    private long visualizerStartNanos = 0L;
    private long batteryAnimationStartNanos = 0L;
    private int lastMusicVolume = -1;
    private long volumeIndicatorUntil = 0L;
    private float dotVolumeFrom = 0f;
    private float dotVolumeTo = 0f;
    private float dotVolumeLevel = 0f;
    private long dotVolumeAnimationStarted = 0L;
    private long statusOverlayUntil = 0L;

    private int batteryLevel;
    private boolean batteryCharging;
    private boolean screenInteractive;
    private boolean audioPlaybackCallbackRegistered;
    private volatile boolean glyphConnected;
    private volatile boolean glyphInitInProgress;
    private volatile boolean managerInitialized;
    private volatile long managerGeneration;
    private volatile boolean serviceDestroyed;
    private boolean volumeReceiverRegistered;
    private boolean testReceiverRegistered;
    private boolean batteryReceiverRegistered;
    private boolean screenReceiverRegistered;
    private boolean timeTickReceiverRegistered;
    private long nextManagerReconnectAt;
    private long cachedClockMinute = Long.MIN_VALUE;
    private String cachedClockText = "";
    private String cachedDateText = "";

    private final Handler toyEventHandler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message msg) {
            if (msg.what == GlyphToy.MSG_GLYPH_TOY) {
                Bundle data = msg.getData();
                String event = data != null ? data.getString(GlyphToy.MSG_GLYPH_TOY_DATA) : null;
                if (GlyphToy.EVENT_AOD.equals(event)) {
                    handleAodTick();
                } else if (GlyphToy.EVENT_CHANGE.equals(event)) {
                    handleLongPress();
                }
            } else {
                super.handleMessage(msg);
            }
        }
    };
    private final Messenger serviceMessenger = new Messenger(toyEventHandler);

    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener =
            (sharedPreferences, key) -> {
                settings.load(sharedPreferences);
                cachedClockMinute = Long.MIN_VALUE;
                requestRenderNow();
            };

    private final AudioManager.AudioPlaybackCallback audioPlaybackCallback =
            new AudioManager.AudioPlaybackCallback() {
                @Override public void onPlaybackConfigChanged(
                        List<AudioPlaybackConfiguration> configs) {
                    requestRenderNow();
                }
            };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            batteryLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, batteryLevel);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
            boolean wasCharging = batteryCharging;
            batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            if (!wasCharging && batteryCharging) {
                batteryAnimationStartNanos = System.nanoTime();
            } else if (wasCharging && !batteryCharging) {
                batteryAnimationStartNanos = 0L;
            }
            requestRenderNow();
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            screenInteractive = powerManager != null && powerManager.isInteractive();
            if (intent != null && Intent.ACTION_SCREEN_ON.equals(intent.getAction())
                    && !glyphConnected && !glyphInitInProgress) {
                initGlyph();
            }
            requestRenderNow();
        }
    };

    private final BroadcastReceiver timeTickReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_TIME_TICK.equals(action)
                    || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                handleClockEnvironmentTick();
            }
        }
    };

    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (audioManager == null) return;
            int volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (lastMusicVolume == -1 || volume == lastMusicVolume) return;
            handleVolumeChanged(volume);
            handler.removeCallbacks(loop);
            handler.post(loop);
        }
    };

    private final BroadcastReceiver notificationReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            boolean isTest = ACTION_RENDER_TEST_NOTIFICATION.equals(intent.getAction());
            boolean wakeForFlash = isTest || intent.getBooleanExtra(EXTRA_WAKE_FOR_FLASH, false);
            if (wakeForFlash) {
                keepNotificationAnimationAwake();
            }
            requestRenderNow();
        }
    };

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (serviceDestroyed) return;
            long delay = 1500L;
            try {
                if (glyphConnected) {
                    renderFrame();
                    delay = nextFrameDelayMs();
                } else if (!glyphInitInProgress && !managerInitialized
                        && System.currentTimeMillis() >= nextManagerReconnectAt) {
                    nextManagerReconnectAt = System.currentTimeMillis() + 1500L;
                    initGlyph();
                }
            } catch (RuntimeException error) {
                Log.e(TAG, "Frame failed; retrying", error);
                delay = 500L;
            }
            if (!serviceDestroyed) handler.postDelayed(this, delay);
        }
    };

    @Override public IBinder onBind(Intent intent) {
        if (!glyphConnected && !glyphInitInProgress) initGlyph();
        return serviceMessenger.getBinder();
    }

    @Override public void onCreate() {
        super.onCreate();
        serviceDestroyed = false;
        registerReceiver(volumeReceiver,
                new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        volumeReceiverRegistered = true;

        IntentFilter renderFilter = new IntentFilter(ACTION_RENDER_TEST_NOTIFICATION);
        renderFilter.addAction(ACTION_RENDER_NOTIFICATION);
        registerReceiver(notificationReceiver, renderFilter, Context.RECEIVER_NOT_EXPORTED);
        testReceiverRegistered = true;

        Intent initialBattery = registerReceiver(batteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        batteryReceiverRegistered = true;
        if (initialBattery != null) batteryReceiver.onReceive(this, initialBattery);

        IntentFilter screenFilter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        screenFilter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, screenFilter);
        screenReceiverRegistered = true;

        IntentFilter timeFilter = new IntentFilter(Intent.ACTION_TIME_TICK);
        timeFilter.addAction(Intent.ACTION_TIME_CHANGED);
        timeFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(timeTickReceiver, timeFilter);
        timeTickReceiverRegistered = true;
    }

    @Override public boolean onUnbind(Intent intent) {
        teardownGlyphConnection(true);
        releaseNotificationWakeLock();
        return false;
    }

    @Override public void onDestroy() {
        serviceDestroyed = true;
        teardownGlyphConnection(false);
        if (volumeReceiverRegistered) {
            unregisterReceiver(volumeReceiver);
            volumeReceiverRegistered = false;
        }
        if (testReceiverRegistered) {
            unregisterReceiver(notificationReceiver);
            testReceiverRegistered = false;
        }
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver);
            batteryReceiverRegistered = false;
        }
        if (screenReceiverRegistered) {
            unregisterReceiver(screenReceiver);
            screenReceiverRegistered = false;
        }
        if (timeTickReceiverRegistered) {
            unregisterReceiver(timeTickReceiver);
            timeTickReceiverRegistered = false;
        }
        if (preferences != null) {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        }
        if (audioManager != null && audioPlaybackCallbackRegistered) {
            audioManager.unregisterAudioPlaybackCallback(audioPlaybackCallback);
            audioPlaybackCallbackRegistered = false;
        }
        releaseNotificationWakeLock();
        toyEventHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void teardownGlyphConnection(boolean turnOffMatrix) {
        handler.removeCallbacks(loop);
        glyphConnected = false;
        glyphInitInProgress = false;
        hasSubmittedFrame = false;
        managerGeneration++;
        GlyphMatrixManager active = manager;
        managerInitialized = false;
        manager = null;
        if (active != null) {
            try {
                if (turnOffMatrix) active.turnOff();
                active.unInit();
            } catch (RuntimeException ignored) {
                // Safe teardown when Nothing's binder has already disconnected.
            }
        }
    }

    private void initGlyph() {
        if (glyphInitInProgress || managerInitialized) return;
        glyphInitInProgress = true;
        preferences = getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE);
        GlyphSettings.migrate(preferences);
        settings.load(preferences);
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        mediaSessionManager = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        notificationListenerComponent = new ComponentName(this, GlyphNotificationListener.class);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        screenInteractive = powerManager != null && powerManager.isInteractive();
        if (audioManager != null && !audioPlaybackCallbackRegistered) {
            audioManager.registerAudioPlaybackCallback(audioPlaybackCallback, handler);
            audioPlaybackCallbackRegistered = true;
        }
        final GlyphMatrixManager connection = GlyphMatrixManager.getInstance(getApplicationContext());
        final long generation = ++managerGeneration;
        manager = connection;
        managerInitialized = true;
        connection.init(new GlyphMatrixManager.Callback() {
            @Override public void onServiceConnected(ComponentName name) {
                handler.post(() -> {
                    if (serviceDestroyed || manager != connection
                            || generation != managerGeneration) return;
                    try {
                        connection.register(Glyph.DEVICE_23112);
                    } catch (RuntimeException ignored) {
                        glyphInitInProgress = false;
                        glyphConnected = false;
                        managerInitialized = false;
                        if (!serviceDestroyed) handler.post(loop);
                        return;
                    }
                    glyphInitInProgress = false;
                    glyphConnected = true;
                    hasSubmittedFrame = false;
                    cachedClockMinute = Long.MIN_VALUE;
                    handler.removeCallbacks(loop);
                    handler.post(loop);
                });
            }

            @Override public void onServiceDisconnected(ComponentName name) {
                handler.post(() -> {
                    if (generation != managerGeneration) return;
                    glyphInitInProgress = false;
                    glyphConnected = false;
                    managerInitialized = false;
                    hasSubmittedFrame = false;
                    handler.removeCallbacks(loop);
                    if (!serviceDestroyed) handler.post(loop);
                });
            }
        });
    }

    private void handleClockEnvironmentTick() {
        cachedClockMinute = Long.MIN_VALUE;
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) batteryReceiver.onReceive(this, battery);
        requestRenderNow();
    }

    private void handleAodTick() {
        handleClockEnvironmentTick();
    }

    private void handleLongPress() {
        if (preferences == null) {
            preferences = getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE);
        }
        settings.load(preferences);
        long now = System.currentTimeMillis();
        switch (settings.longPressAction) {
            case GlyphSettings.LONG_PRESS_DISMISS_DOT:
                GlyphNotificationListener.dismissCurrentGlyph();
                break;
            case GlyphSettings.LONG_PRESS_TOGGLE_VISUALIZER:
                preferences.edit()
                        .putBoolean(GlyphSettings.VISUALIZER_ENABLED, !settings.visualizerEnabled)
                        .apply();
                settings.load(preferences);
                break;
            case GlyphSettings.LONG_PRESS_CYCLE_PROFILE:
                GlyphSettings.applyProfile(preferences, settings.nextProfile());
                settings.load(preferences);
                break;
            case GlyphSettings.LONG_PRESS_STATUS:
            default:
                statusOverlayUntil = now + STATUS_OVERLAY_HOLD_MS;
                break;
        }
        requestRenderNow();
    }

    private void requestRenderNow() {
        if (manager == null || !glyphConnected) return;
        handler.removeCallbacks(loop);
        handler.post(loop);
    }

    private void keepNotificationAnimationAwake() {
        if (powerManager == null) {
            powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        }
        if (powerManager == null) return;
        try {
            if (notificationWakeLock == null) {
                notificationWakeLock = powerManager.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK, TAG + ":notification-animation");
                notificationWakeLock.setReferenceCounted(false);
            }
            notificationWakeLock.acquire(NOTIFICATION_WAKE_LOCK_MS);
        } catch (RuntimeException ignored) {
            // Devices which reject the lock still use the normal Handler path.
        }
    }

    private void releaseNotificationWakeLock() {
        try {
            if (notificationWakeLock != null && notificationWakeLock.isHeld()) {
                notificationWakeLock.release();
            }
        } catch (RuntimeException ignored) {
            // Timed acquisition may have already released it.
        }
        notificationWakeLock = null;
    }

    private void renderFrame() {
        if (manager == null || !glyphConnected) return;
        settings.load(preferences);

        long nowMs = System.currentTimeMillis();
        long nowNanos = System.nanoTime();
        updateClockTexts(nowMs);
        updateVisualizerState(nowNanos);
        updateVolumeIndicator(nowMs);

        if (batteryCharging && batteryAnimationStartNanos == 0L) {
            batteryAnimationStartNanos = nowNanos;
        } else if (!batteryCharging) {
            batteryAnimationStartNanos = 0L;
        }

        GlyphNotificationListener.setOverlayTiming(
                GlyphOverlayAnimations.isOverlayStyle(settings.notificationStyle));

        frameInput.nowMs = nowMs;
        frameInput.clockText = cachedClockText;
        frameInput.dateText = cachedDateText;
        frameInput.colonVisible = !settings.blinkColon || !screenInteractive
                || (nowMs % 1000L) < 500L;
        frameInput.showClock = true;
        frameInput.showBattery = true;
        frameInput.showVolume = nowMs < volumeIndicatorUntil && audioManager != null;
        frameInput.showVisualizer = true;
        frameInput.showNotifications = true;
        frameInput.showStatusOverlay = nowMs < statusOverlayUntil;

        frameInput.batteryLevel = batteryLevel;
        frameInput.batteryCharging = batteryCharging;
        frameInput.batteryAnimSeconds = batteryCharging && batteryAnimationStartNanos != 0L
                ? (nowNanos - batteryAnimationStartNanos) / 1_000_000_000.0 : 0.0;

        if (frameInput.showVolume && audioManager != null) {
            frameInput.volumeMax = Math.max(1,
                    audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            frameInput.volumeCurrent = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            frameInput.volumeAnimatedLevel = dotVolumeLevel;
        }

        frameInput.visualizerEnvelope = visualizerEnvelope;
        frameInput.visualizerSeconds = visualizerStartNanos != 0L
                ? (nowNanos - visualizerStartNanos) / 1_000_000_000.0 : 0.0;

        frameInput.notificationFlashAlpha = GlyphNotificationListener.notificationFlashAlpha();
        frameInput.notificationEndingProgress =
                GlyphNotificationListener.notificationEndingProgress();
        frameInput.notificationDotAlpha = GlyphNotificationListener.notificationDotAlpha();
        frameInput.notificationActiveCount = GlyphNotificationListener.activeNotificationCount();

        int[] rawPixels = renderer.render(settings, frameInput);
        if (hasSubmittedFrame && Arrays.equals(rawPixels, submittedPixels)) return;

        for (int i = 0; i < rawPixels.length; i++) {
            scaledPixels[i] = rawPixels[i] * SDK_INTENSITY_SCALE;
        }
        try {
            if (glyphConnected && manager != null) {
                manager.setMatrixFrame(scaledPixels);
                System.arraycopy(rawPixels, 0, submittedPixels, 0, rawPixels.length);
                hasSubmittedFrame = true;
            }
        } catch (GlyphException | RuntimeException ignored) {
            // A frame may be rejected while Nothing's service is reconnecting.
        }
    }

    private void updateClockTexts(long nowMs) {
        long minute = nowMs / 60_000L;
        if (minute != cachedClockMinute) {
            cachedClockMinute = minute;
            boolean use24h;
            if (settings.clockTimeFormat == GlyphSettings.TIME_FORMAT_24H) {
                use24h = true;
            } else if (settings.clockTimeFormat == GlyphSettings.TIME_FORMAT_12H) {
                use24h = false;
            } else {
                use24h = DateFormat.is24HourFormat(this);
            }
            TimeZone tz = TimeZone.getDefault();
            cachedClockText = GlyphFontTables.formatClockText(nowMs, use24h, tz);
            cachedDateText = GlyphFontTables.formatDateText(nowMs, tz);
        }
    }

    private void updateVisualizerState(long nowNanos) {
        boolean active = isVisualizerActive();
        float target = active ? 1f : 0f;
        if (active && visualizerStartNanos == 0L) {
            visualizerStartNanos = nowNanos;
        }
        visualizerEnvelope += (target - visualizerEnvelope) * (active ? 0.30f : 0.28f);
        if (!active && visualizerEnvelope < 0.02f) {
            visualizerEnvelope = 0f;
            visualizerStartNanos = 0L;
        }
    }

    private long nextFrameDelayMs() {
        long now = System.currentTimeMillis();
        boolean powerSave = powerManager != null && powerManager.isPowerSaveMode();
        if (!powerSave && GlyphOverlayAnimations.isOverlayStyle(settings.notificationStyle)
                && GlyphNotificationListener.shouldShowNotificationFlash()) {
            return OVERLAY_ANIMATION_FRAME_DELAY_MS;
        }
        if (settings.visualizerEnabled && (isVisualizerActive() || visualizerEnvelope >= 0.02f)) {
            return powerSave ? POWER_SAVE_ANIMATION_FRAME_DELAY_MS : ANIMATION_FRAME_DELAY_MS;
        }
        if (GlyphNotificationListener.shouldShowNotificationFlash()) {
            return powerSave ? POWER_SAVE_ANIMATION_FRAME_DELAY_MS : ANIMATION_FRAME_DELAY_MS;
        }
        if (now < volumeIndicatorUntil) {
            return powerSave ? 160L : (screenInteractive ? 80L : 120L);
        }
        if (batteryCharging) {
            if (settings.compactCharging && batteryLevel < 100) {
                // In compact charging mode only the 3 Hz highlight moves; no need for 12.5 FPS.
                if (batteryLevel <= 0) {
                    long untilNextMinute = 60_000L - (now % 60_000L);
                    return Math.max(1_000L, untilNextMinute + 30L);
                }
                return powerSave ? 220L : COMPACT_CHARGING_FRAME_DELAY_MS;
            }
            return powerSave ? POWER_SAVE_ANIMATION_FRAME_DELAY_MS : ANIMATION_FRAME_DELAY_MS;
        }

        long delay;
        if (now < statusOverlayUntil) {
            delay = Math.max(100L, statusOverlayUntil - now + 20L);
        } else {
            long untilNextMinute = 60_000L - (now % 60_000L);
            delay = Math.max(1_000L, untilNextMinute + 30L);
        }
        if (settings.blinkColon && screenInteractive) {
            long untilHalfSecond = 500L - (now % 500L);
            delay = Math.min(delay, Math.max(50L, untilHalfSecond + 10L));
        }
        return delay;
    }

    private boolean isVisualizerActive() {
        boolean screenAllowed = screenInteractive
                ? settings.visualizerScreenOn : settings.visualizerScreenOff;
        return settings.visualizerEnabled && screenAllowed
                && audioManager != null && isMusicPlayingNow();
    }

    private boolean isMusicPlayingNow() {
        if (audioManager == null) return false;
        boolean streamActive;
        try {
            streamActive = audioManager.isMusicActive();
        } catch (RuntimeException ignored) {
            return false;
        }
        if (!streamActive) return false;
        if (screenInteractive) return true;

        boolean hasMediaUsage = false;
        boolean hasGameUsage = false;
        try {
            List<AudioPlaybackConfiguration> active =
                    audioManager.getActivePlaybackConfigurations();
            if (active == null || active.isEmpty()) return false;
            for (AudioPlaybackConfiguration playback : active) {
                int usage = playback.getAudioAttributes().getUsage();
                if (usage == AudioAttributes.USAGE_MEDIA) hasMediaUsage = true;
                else if (usage == AudioAttributes.USAGE_GAME) hasGameUsage = true;
            }
        } catch (RuntimeException ignored) {
            return false;
        }

        boolean hasMediaSessionData = false;
        boolean anyMediaSessionPlaying = false;
        if (!hasGameUsage && mediaSessionManager != null && notificationListenerComponent != null) {
            try {
                List<MediaController> controllers =
                        mediaSessionManager.getActiveSessions(notificationListenerComponent);
                if (controllers != null && !controllers.isEmpty()) {
                    hasMediaSessionData = true;
                    for (MediaController controller : controllers) {
                        PlaybackState state = controller.getPlaybackState();
                        if (state != null && isActiveMediaPlaybackState(state.getState())) {
                            anyMediaSessionPlaying = true;
                            break;
                        }
                    }
                }
            } catch (RuntimeException ignored) {
                // Notification access not granted or service unavailable; rely on active stream + playback usage.
            }
        }

        return evaluateMusicPlaying(streamActive, false, hasMediaUsage, hasGameUsage,
                hasMediaSessionData, anyMediaSessionPlaying);
    }

    static boolean isActiveMediaPlaybackState(int state) {
        return state == PlaybackState.STATE_PLAYING
                || state == PlaybackState.STATE_FAST_FORWARDING
                || state == PlaybackState.STATE_REWINDING;
    }

    static boolean evaluateMusicPlaying(
            boolean streamMusicActive,
            boolean screenInteractive,
            boolean hasMediaUsage,
            boolean hasGameUsage,
            boolean hasMediaSessionData,
            boolean anyMediaSessionPlaying) {
        if (!streamMusicActive) return false;
        if (screenInteractive) return true;
        if (!hasMediaUsage && !hasGameUsage) return false;
        if (!hasGameUsage && hasMediaSessionData && !anyMediaSessionPlaying) return false;
        return true;
    }

    private void updateVolumeIndicator(long now) {
        if (audioManager == null) return;
        int volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (lastMusicVolume == -1) {
            lastMusicVolume = volume;
            float initial = volume / (float) Math.max(1,
                    audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            dotVolumeFrom = initial;
            dotVolumeTo = initial;
            dotVolumeLevel = initial;
        } else if (volume != lastMusicVolume) {
            handleVolumeChanged(volume);
        }

        if (dotVolumeAnimationStarted != 0L) {
            long elapsed = now - dotVolumeAnimationStarted;
            if (elapsed < DOT_VOLUME_ANIMATION_MS) {
                float progress = Math.max(0f, elapsed / (float) DOT_VOLUME_ANIMATION_MS);
                float eased = progress * progress * (3f - 2f * progress);
                dotVolumeLevel = dotVolumeFrom + (dotVolumeTo - dotVolumeFrom) * eased;
            } else {
                dotVolumeLevel = dotVolumeTo;
                dotVolumeAnimationStarted = 0L;
            }
        } else {
            dotVolumeLevel = dotVolumeTo;
        }
    }

    private void handleVolumeChanged(int volume) {
        long now = System.currentTimeMillis();
        if (dotVolumeAnimationStarted != 0L) {
            float progress = Math.min(1f, (now - dotVolumeAnimationStarted)
                    / (float) DOT_VOLUME_ANIMATION_MS);
            float eased = progress * progress * (3f - 2f * progress);
            dotVolumeLevel = dotVolumeFrom + (dotVolumeTo - dotVolumeFrom) * eased;
        }
        lastMusicVolume = volume;
        dotVolumeFrom = dotVolumeLevel;
        dotVolumeTo = volume / (float) Math.max(1,
                audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        dotVolumeAnimationStarted = now;
        volumeIndicatorUntil = now + VOLUME_HOLD_MS;
    }
}
