package com.feneksxx.glyphcomposite;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.View;

import java.util.TimeZone;

/**
 * Animated picture of the Phone (3) Glyph Matrix.
 *
 * <p>Uses proportions from Nothing's "Phone 3 Glyph Toy icon specification" (512 px canvas,
 * 36 px margin, 13.05 px LED, #1C1C1C = 0%, #FFFFFF = 100%) in both full round-plate mode and
 * cropped option-tile mode. Only redraws static scenes on minute boundaries or setting changes,
 * and throttles off-screen animated tiles inside scroll containers.
 */
final class GlyphMatrixView extends View {
    interface FrameListener {
        void onFrameRendered(int[] pixels);
    }

    private static final long FRAME_DELAY_MS = 50L;
    private static final long OFFSCREEN_POLL_MS = 250L;

    // Measured from the official specification figure (units: px of the 512 px canvas).
    private static final float CANVAS = 512f;
    private static final float FIRST_LED = 35.64f;
    private static final float LED_PITCH = 17.82f;
    private static final float LED_SIZE = 13.05f;

    private static final int[] RAMP = new int[256];
    static {
        for (int i = 0; i < 256; i++) {
            int gray = 0x1C + Math.round((0xFF - 0x1C) * i / 255f);
            RAMP[i] = 0xFF000000 | (gray << 16) | (gray << 8) | gray;
        }
    }

    private final GlyphPreviewRenderer renderer = new GlyphPreviewRenderer();
    private final GlyphSettings baseSettings = new GlyphSettings();
    private final GlyphSettings effectiveSettings = new GlyphSettings();
    private final SharedPreferences preferences;
    private final Paint platePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ledPaint = new Paint();
    private final Rect visibleRect = new Rect();
    private final long startMillis = SystemClock.uptimeMillis();

    private GlyphPreviewRenderer.Scene scene = GlyphPreviewRenderer.Scene.ALL;
    private int cropX;
    private int cropY;
    private int cropW = GlyphPreviewRenderer.SIZE;
    private int cropH = GlyphPreviewRenderer.SIZE;
    private boolean round = true;
    private float cornerRadius;

    private int fontOverride = -1;
    private int visualizerStyleOverride = -1;
    private int notificationStyleOverride = -1;
    private int smoothingOverride = -1;

    private long clockMinute = Long.MIN_VALUE;
    private String clockText = "12:00";
    private String dateText = "01.01";
    private boolean running;
    private boolean prefsRegistered;
    private FrameListener frameListener;

    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener =
            (sharedPreferences, key) -> {
                baseSettings.load(sharedPreferences);
                clockMinute = Long.MIN_VALUE;
                restartTickerMode();
                invalidate();
            };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (isStaticEffectiveScene()) {
                invalidate();
                scheduleNextTick();
                return;
            }
            if (isShown() && getLocalVisibleRect(visibleRect)) {
                invalidate();
                postOnAnimationDelayed(this, FRAME_DELAY_MS);
            } else {
                postDelayed(this, OFFSCREEN_POLL_MS);
            }
        }
    };

    GlyphMatrixView(Context context) {
        super(context);
        preferences = context.getSharedPreferences(GlyphSettings.PREFS, Context.MODE_PRIVATE);
        baseSettings.load(preferences);
        platePaint.setColor(0xFF000000);
    }

    void setFrameListener(FrameListener listener) {
        this.frameListener = listener;
    }

    void setScene(GlyphPreviewRenderer.Scene newScene) {
        if (newScene == scene) return;
        scene = newScene;
        restartTickerMode();
        invalidate();
    }

    void setCrop(int x, int y, int width, int height, float cornerRadiusPx) {
        cropX = x;
        cropY = y;
        cropW = width;
        cropH = height;
        round = false;
        cornerRadius = cornerRadiusPx;
        requestLayout();
        invalidate();
    }

    void setOverrides(int font, int visualizerStyle, int notificationStyle) {
        fontOverride = font;
        visualizerStyleOverride = visualizerStyle;
        notificationStyleOverride = notificationStyle;
    }

    void setSmoothingOverride(int smoothing) {
        smoothingOverride = smoothing;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (round) {
            int width = getDefaultSize(getSuggestedMinimumWidth(), widthSpec);
            int height = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                    ? MeasureSpec.getSize(heightSpec) : width;
            setMeasuredDimension(width, height);
            return;
        }
        int width = getDefaultSize(getSuggestedMinimumWidth(), widthSpec);
        setMeasuredDimension(width, Math.round(width * (cropH / (float) cropW)));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;

        prepareEffectiveSettings();
        updateClockAndDate();
        int[] pixels = renderer.render(scene, effectiveSettings,
                SystemClock.uptimeMillis() - startMillis, clockText, dateText);

        if (frameListener != null) {
            frameListener.onFrameRendered(pixels);
        }

        float originX, originY, pitch, led, firstLed;
        if (round) {
            float plate = Math.min(w, h);
            float k = plate / CANVAS;
            originX = (w - plate) / 2f;
            originY = (h - plate) / 2f;
            pitch = LED_PITCH * k;
            led = LED_SIZE * k;
            firstLed = FIRST_LED * k;
            canvas.drawCircle(w / 2f, h / 2f, plate / 2f, platePaint);

            for (int i = 0; i < Phone3LedLayout.LED_COUNT; i++) {
                int x = Phone3LedLayout.VALID_X[i];
                int y = Phone3LedLayout.VALID_Y[i];
                ledPaint.setColor(RAMP[pixels[Phone3LedLayout.VALID_INDICES[i]]]);
                float left = originX + firstLed + x * pitch;
                float top = originY + firstLed + y * pitch;
                canvas.drawRect(left, top, left + led, top + led, ledPaint);
            }
            return;
        }

        pitch = w / (float) cropW;
        led = pitch * (LED_SIZE / LED_PITCH);
        firstLed = (pitch - led) / 2f;
        canvas.drawRoundRect(0f, 0f, w, h, cornerRadius, cornerRadius, platePaint);

        int toX = cropX + cropW;
        int toY = cropY + cropH;
        for (int y = cropY; y < toY; y++) {
            for (int x = cropX; x < toX; x++) {
                if (!Phone3LedLayout.isValid(x, y)) continue;
                ledPaint.setColor(RAMP[pixels[y * GlyphPreviewRenderer.SIZE + x]]);
                float left = firstLed + (x - cropX) * pitch;
                float top = firstLed + (y - cropY) * pitch;
                canvas.drawRect(left, top, left + led, top + led, ledPaint);
            }
        }
    }

    private void prepareEffectiveSettings() {
        effectiveSettings.master = baseSettings.master;
        effectiveSettings.clock = baseSettings.clock;
        effectiveSettings.music = baseSettings.music;
        effectiveSettings.volume = baseSettings.volume;
        effectiveSettings.battery = baseSettings.battery;
        effectiveSettings.notification = baseSettings.notification;
        effectiveSettings.flash = baseSettings.flash;
        effectiveSettings.largeClock = baseSettings.largeClock;
        effectiveSettings.compactCharging = baseSettings.compactCharging;
        effectiveSettings.font = fontOverride >= 0 ? fontOverride : baseSettings.font;
        effectiveSettings.clockTimeFormat = baseSettings.clockTimeFormat;
        effectiveSettings.blinkColon = baseSettings.blinkColon;
        effectiveSettings.visualizerEnabled = baseSettings.visualizerEnabled;
        effectiveSettings.visualizerScreenOn = baseSettings.visualizerScreenOn;
        effectiveSettings.visualizerScreenOff = baseSettings.visualizerScreenOff;
        effectiveSettings.visualizerStyle = visualizerStyleOverride >= 0
                ? visualizerStyleOverride : baseSettings.visualizerStyle;
        effectiveSettings.visualizerSpeed = baseSettings.visualizerSpeed;
        effectiveSettings.notificationStyle = notificationStyleOverride >= 0
                ? notificationStyleOverride : baseSettings.notificationStyle;
        effectiveSettings.notificationInvert = baseSettings.notificationInvert;
        effectiveSettings.notificationSmoothing = smoothingOverride >= 0
                ? smoothingOverride : baseSettings.notificationSmoothing;
        effectiveSettings.clockGuard = baseSettings.clockGuard;
        effectiveSettings.respectDnd = baseSettings.respectDnd;

        if (smoothingOverride >= 0
                && !GlyphOverlayAnimations.isOverlayStyle(effectiveSettings.notificationStyle)) {
            effectiveSettings.notificationStyle = GlyphOverlayAnimations.STYLE_HEART;
        }
    }

    private boolean isStaticEffectiveScene() {
        prepareEffectiveSettings();
        return GlyphPreviewRenderer.isStaticScene(scene, effectiveSettings);
    }

    private void updateClockAndDate() {
        long nowMs = System.currentTimeMillis();
        long minute = nowMs / 60_000L;
        if (minute != clockMinute) {
            clockMinute = minute;
            boolean use24h;
            if (effectiveSettings.clockTimeFormat == GlyphSettings.TIME_FORMAT_24H) {
                use24h = true;
            } else if (effectiveSettings.clockTimeFormat == GlyphSettings.TIME_FORMAT_12H) {
                use24h = false;
            } else {
                use24h = DateFormat.is24HourFormat(getContext());
            }
            TimeZone tz = TimeZone.getDefault();
            clockText = GlyphFontTables.formatClockText(nowMs, use24h, tz);
            dateText = GlyphFontTables.formatDateText(nowMs, tz);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!prefsRegistered) {
            preferences.registerOnSharedPreferenceChangeListener(preferenceListener);
            prefsRegistered = true;
            baseSettings.load(preferences);
        }
        startTicker();
    }

    @Override protected void onDetachedFromWindow() {
        stopTicker();
        if (prefsRegistered) {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
            prefsRegistered = false;
        }
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            baseSettings.load(preferences);
            clockMinute = Long.MIN_VALUE;
            startTicker();
        } else {
            stopTicker();
        }
    }

    private void restartTickerMode() {
        if (!running) return;
        removeCallbacks(ticker);
        scheduleNextTick();
    }

    private void startTicker() {
        if (running) return;
        running = true;
        scheduleNextTick();
    }

    private void stopTicker() {
        running = false;
        removeCallbacks(ticker);
    }

    private void scheduleNextTick() {
        if (!running) return;
        if (isStaticEffectiveScene()) {
            long now = System.currentTimeMillis();
            long untilNextMinute = 60_000L - (now % 60_000L) + 30L;
            postDelayed(ticker, Math.max(500L, untilNextMinute));
        } else {
            postOnAnimation(ticker);
        }
    }
}
