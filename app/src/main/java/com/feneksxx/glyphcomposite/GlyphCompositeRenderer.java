package com.feneksxx.glyphcomposite;

import java.util.Arrays;

/**
 * Unified pure-Java renderer for the 25x25 Phone (3) Glyph Matrix.
 * Shared between {@link CompositeGlyphToyService} and {@link GlyphPreviewRenderer}
 * so the real hardware output and in-app previews cannot drift apart.
 */
final class GlyphCompositeRenderer {
    static final int SIZE = Phone3LedLayout.MATRIX_SIZE;

    static final class FrameInput {
        String clockText = "12:00";
        String dateText = "01.01";
        boolean colonVisible = true;
        boolean showClock = true;
        boolean showBattery = true;
        boolean showVolume = false;
        boolean showVisualizer = true;
        boolean showNotifications = true;
        boolean showStatusOverlay = false;

        int batteryLevel = 70;
        boolean batteryCharging = false;
        double batteryAnimSeconds = 0.0;

        int volumeCurrent = 0;
        int volumeMax = 16;
        float volumeAnimatedLevel = 0f;

        float visualizerEnvelope = 0f;
        double visualizerSeconds = 0.0;

        float notificationFlashAlpha = 0f;
        float notificationEndingProgress = 0f;
        float notificationDotAlpha = 0f;
        int notificationActiveCount = 0;

        long nowMs = 0L;
    }

    private final int[] pixels = new int[Phone3LedLayout.PIXEL_COUNT];
    private final GlyphOverlayAnimations overlayAnimations = new GlyphOverlayAnimations();
    private final GlyphOverlayAnimations.Surface overlaySurface = new GlyphOverlayAnimations.Surface() {
        @Override public int get(int x, int y) {
            return x < 0 || y < 0 || x >= SIZE || y >= SIZE ? 0 : pixels[y * SIZE + x];
        }

        @Override public void set(int x, int y, int intensity) {
            drawPixel(x, y, intensity);
        }
    };

    private GlyphSettings s;
    private long t;
    private boolean clockLarge;

    /**
     * Renders a single frame into a reused row-major 25x25 buffer of 0..255 intensities.
     */
    int[] render(GlyphSettings settings, FrameInput input) {
        this.s = settings;
        this.t = input.nowMs;
        Arrays.fill(pixels, 0);

        if (input.showStatusOverlay) {
            drawStatusOverlay(input.batteryLevel, input.dateText);
            if (input.showNotifications && input.notificationDotAlpha > 0f) {
                drawQuietDots(input.notificationDotAlpha, input.notificationActiveCount);
            }
            return pixels;
        }

        if (input.showVisualizer && s.visualizerEnabled && input.visualizerEnvelope >= 0.02f) {
            drawVisualizer(input.visualizerEnvelope, input.visualizerSeconds);
        }

        boolean chargingIconMode = input.batteryCharging && !s.compactCharging;
        clockLarge = !chargingIconMode && s.largeClock;
        if (input.showClock) {
            drawClock(input.clockText, clockLarge, input.colonVisible);
        }

        if (input.showBattery) {
            if (input.batteryCharging && s.compactCharging) {
                drawBatteryLevelLine(input.batteryLevel, true, input.batteryAnimSeconds);
            } else if (input.batteryCharging || !s.largeClock) {
                drawBatteryIcon(input.batteryLevel, input.batteryCharging, input.batteryAnimSeconds);
            } else {
                drawBatteryLevelLine(input.batteryLevel, false, 0.0);
            }
        }

        if (input.showVolume) {
            drawVolume(input.volumeCurrent, input.volumeMax, input.volumeAnimatedLevel);
        }

        if (input.showNotifications) {
            drawNotifications(input);
        }

        return pixels;
    }

    // --------------------------------------------------------- status overlay

    private void drawStatusOverlay(int batteryLevel, String dateText) {
        int batIntensity = s.brightness(s.battery > 0 ? s.battery : s.clock);
        int clkIntensity = s.brightness(s.clock);
        String batText = Math.max(0, Math.min(100, batteryLevel)) + "%";
        drawCompactString(batText, 6, batIntensity);
        if (dateText != null && !dateText.isEmpty()) {
            drawCompactString(dateText, 13, clkIntensity);
        }
    }

    private void drawCompactString(String text, int startY, int intensity) {
        if (intensity <= 0 || text == null || text.isEmpty()) return;
        int totalWidth = measureCompactWidth(text);
        int x = Math.max(2, (SIZE - totalWidth) / 2);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.') {
                drawPixel(x, startY + 4, intensity);
                x += 2;
            } else if (c == '%') {
                draw3x5Rows(GlyphFontTables.GLYPH_PERCENT, x, startY, intensity);
                x += 4;
            } else if (c >= '0' && c <= '9') {
                draw3x5Rows(GlyphFontTables.DIGITS[c - '0'], x, startY, intensity);
                x += 4;
            }
        }
    }

    private static int measureCompactWidth(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (i > 0) width += 1;
            width += (c == '.' || c == ':') ? 1 : 3;
        }
        return width;
    }

    private void draw3x5Rows(int[] rows, int startX, int startY, int intensity) {
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 3; col++) {
                if ((rows[row] & (1 << (2 - col))) != 0) {
                    drawPixel(startX + col, startY + row, intensity);
                }
            }
        }
    }

    // ------------------------------------------------------------------ clock

    private void drawClock(String time, boolean large, boolean colonVisible) {
        int intensity = s.brightness(s.clock);
        if (intensity <= 0 || time == null || time.isEmpty()) return;
        if (s.font == GlyphSettings.FONT_GRID) {
            if (large) {
                drawBitmapClock(time, GlyphFontTables.GRID_LARGE_DIGITS, 7, 9, 10, 14,
                        intensity, colonVisible);
            } else {
                drawBitmapClock(time, GlyphFontTables.GRID_CHARGING_DIGITS, 5, 7, 8, 10,
                        intensity, colonVisible);
            }
            return;
        }
        if (s.font == GlyphSettings.FONT_DOT) {
            if (large) {
                drawBitmapClock(time, GlyphFontTables.DOT_LARGE_DIGITS, 7, 9, 11, 13,
                        intensity, colonVisible);
            } else {
                drawBitmapClock(time, GlyphFontTables.DOT_CHARGING_DIGITS, 5, 7, 8, 10,
                        intensity, colonVisible);
            }
            return;
        }
        if (large) {
            drawDefaultClock(time, 9, 7, intensity, colonVisible);
        } else {
            drawDefaultClock(time, 7, 5, intensity, colonVisible);
        }
    }

    private static int measureClockWidth(String value, int digitWidth) {
        int width = 0;
        for (int i = 0; i < value.length(); i++) {
            if (i > 0) width += 1;
            width += value.charAt(i) == ':' ? 1 : digitWidth;
        }
        return width;
    }

    private void drawBitmapClock(String value, int[][] font, int rowCount, int top,
            int colonUpperY, int colonLowerY, int intensity, boolean colonVisible) {
        int x = (SIZE - measureClockWidth(value, 4)) / 2;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == ':') {
                if (colonVisible) {
                    drawPixel(x, colonUpperY, intensity);
                    drawPixel(x, colonLowerY, intensity);
                }
                x += 2;
                continue;
            }
            int digit = character - '0';
            if (digit < 0 || digit > 9) {
                x += 5;
                continue;
            }
            int[] rows = font[digit];
            for (int row = 0; row < rowCount; row++) {
                for (int column = 0; column < 4; column++) {
                    if ((rows[row] & (1 << (3 - column))) != 0) {
                        drawPixel(x + column, top + row, intensity);
                    }
                }
            }
            x += 5;
        }
    }

    private void drawDefaultClock(String value, int startY, int height, int intensity,
            boolean colonVisible) {
        int x = (SIZE - measureClockWidth(value, 3)) / 2;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == ':') {
                if (colonVisible) {
                    int upper = height == 7 ? 2 : 1;
                    int lower = height == 7 ? 4 : 3;
                    drawPixel(x, startY + upper, intensity);
                    drawPixel(x, startY + lower, intensity);
                }
                x += 2;
                continue;
            }
            int digit = character - '0';
            if (digit < 0 || digit > 9) {
                x += 4;
                continue;
            }
            int[] rows = GlyphFontTables.DIGITS[digit];
            for (int row = 0; row < height; row++) {
                int sourceRow = height == 7 ? Math.min(4, Math.round(row * 4f / 6f)) : row;
                for (int column = 0; column < 3; column++) {
                    if ((rows[sourceRow] & (1 << (2 - column))) != 0) {
                        drawPixel(x + column, startY + row, intensity);
                    }
                }
            }
            x += 4;
        }
    }

    // ---------------------------------------------------------------- battery

    private void drawBatteryIcon(int level, boolean charging, double seconds) {
        int intensity = s.brightness(s.battery);
        if (intensity <= 0) return;
        int left = 8, right = 16, top = 14, bottom = 18;
        int outline = intensity;
        boolean full = charging && level >= 100;
        if (full) {
            outline = fullChargePulseIntensity(intensity, seconds, 0.68f);
        } else if (charging) {
            int pulse = Math.round(35f
                    * (0.5f + 0.5f * (float) Math.sin(seconds * Math.PI * 2.0)));
            outline = Math.min(255, intensity + pulse);
        }
        for (int x = left; x <= right; x++) {
            drawPixel(x, top, outline);
            drawPixel(x, bottom, outline);
        }
        for (int y = top; y <= bottom; y++) {
            drawPixel(left, y, outline);
            drawPixel(right, y, outline);
        }
        drawPixel(17, 15, outline);
        drawPixel(17, 16, outline);
        drawPixel(17, 17, outline);

        int filledColumns = Math.round(Math.max(0, Math.min(100, level)) / 100f * 7);
        if (full) {
            int fullIntensity = fullChargePulseIntensity(intensity, seconds, 0.76f);
            for (int x = left + 1; x < right; x++) {
                for (int y = 15; y <= 17; y++) {
                    drawPixel(x, y, fullIntensity);
                }
            }
            int contact = fullChargePulseIntensity(intensity, seconds, 0.84f);
            drawPixel(17, 15, contact);
            drawPixel(17, 16, contact);
            drawPixel(17, 17, contact);
            return;
        }
        for (int x = 0; x < filledColumns; x++) {
            for (int y = 15; y <= 17; y++) {
                drawPixel(left + 1 + x, y, intensity);
            }
        }
        if (charging && filledColumns > 0) {
            int shineColumn = (int) Math.floor(seconds * 3.0) % filledColumns;
            int shine = Math.min(255, intensity + 80);
            drawPixel(left + 1 + shineColumn, 15, shine);
            drawPixel(left + 1 + shineColumn, 16, shine);
            drawPixel(left + 1 + shineColumn, 17, shine);
        }
    }

    private void drawBatteryLevelLine(int level, boolean charging, double seconds) {
        int intensity = s.brightness(s.battery);
        if (intensity <= 0) return;
        int dim = Math.round(intensity * 0.18f);
        final int lineLeft = 8;
        final int lineWidth = 9;
        float pixelHeight = Math.max(0f, Math.min(100, level)) / 100f * lineWidth;
        int filled = (int) Math.floor(pixelHeight);
        float fractional = pixelHeight - filled;
        for (int x = 0; x < lineWidth; x++) {
            int pixelIntensity = x < filled ? intensity : dim;
            if (x == filled && fractional > 0.001f) {
                pixelIntensity = Math.max(dim, Math.round(intensity * fractional));
            }
            drawPixel(lineLeft + x, 18, pixelIntensity);
        }
        if (charging && level >= 100) {
            int fullIntensity = fullChargePulseIntensity(intensity, seconds, 0.72f);
            for (int x = 0; x < lineWidth; x++) {
                drawPixel(lineLeft + x, 18, fullIntensity);
            }
            return;
        }
        if (charging && filled > 0) {
            int shine = (int) Math.floor(seconds * 3.0) % filled;
            drawPixel(lineLeft + shine, 18, Math.min(255, intensity + 80));
        }
    }

    private static int fullChargePulseIntensity(int intensity, double seconds, float minimum) {
        float phase = 0.5f - 0.5f * (float) Math.cos(seconds * Math.PI * 2.0 / 2.4);
        return Math.max(1, Math.round(intensity * (minimum + (1f - minimum) * phase)));
    }

    // ------------------------------------------------------------- visualizer

    private void drawVisualizer(float envelope, double baseSeconds) {
        int baseIntensity = s.brightness(s.music);
        if (baseIntensity <= 0) return;
        double speed = Math.max(0.5, Math.min(2.0, s.visualizerSpeed / 100.0));
        double seconds = baseSeconds * speed;
        int style = s.visualizerStyle;

        for (int i = 0; i < GlyphFontTables.VISUALIZER_BARS.length; i++) {
            int x = GlyphFontTables.VISUALIZER_BARS[i];
            int available = 0;
            for (int y = 21; y <= 24; y++) {
                if (Phone3LedLayout.isValid(x, y)) available++;
            }
            if (available == 0) continue;

            float level;
            if (style == 1) {
                float phase = (float) ((seconds * 3.40) % 6.0);
                float folded = phase <= 3f ? phase / 3f : (6f - phase) / 3f;
                float offset = 3f * (float) Math.pow(
                        Math.max(0f, Math.min(1f, folded)), 0.68f);
                float leftDistance = Math.abs(i - (3f - offset));
                float rightDistance = Math.abs(i - (3f + offset));
                float front = Math.max(
                        (float) Math.exp(-(leftDistance * leftDistance) / 0.58f),
                        (float) Math.exp(-(rightDistance * rightDistance) / 0.58f));
                float trail = Math.max(
                        (float) Math.exp(-(leftDistance * leftDistance) / 2.20f),
                        (float) Math.exp(-(rightDistance * rightDistance) / 2.20f));
                level = 0.05f + trail * 0.19f + front * 0.74f;
            } else {
                float primary = 0.5f + 0.5f * (float) Math.sin(seconds * 8.6 + i * 1.05);
                float secondary = 0.5f + 0.5f * (float) Math.sin(seconds * 4.3 + i * 0.67 + 1.2);
                float beat = 0.5f + 0.5f * (float) Math.sin(seconds * 12.5);
                level = 0.08f + primary * 0.64f + secondary * 0.18f + beat * 0.10f;
            }

            level *= envelope;
            int intensity = Math.min(255, baseIntensity + Math.round(55f * level));
            if (style == 1) {
                float pixelHeight = Math.max(0f, Math.min(available, level * available));
                int solidPixels = (int) Math.floor(pixelHeight);
                float fractional = pixelHeight - solidPixels;
                int lit = 0;
                for (int y = 21; y <= 24; y++) {
                    if (!Phone3LedLayout.isValid(x, y)) continue;
                    if (lit < solidPixels) {
                        drawPixel(x, y, intensity);
                    } else if (lit == solidPixels && fractional > 0.02f) {
                        drawPixel(x, y, Math.max(1,
                                Math.round(intensity * (0.16f + fractional * 0.84f))));
                    }
                    lit++;
                }
            } else {
                float pixelHeight = Math.max(0.25f * envelope,
                        Math.min(available, level * available));
                int solidPixels = (int) Math.floor(pixelHeight);
                float fractional = pixelHeight - solidPixels;
                int lit = 0;
                for (int y = 24; y >= 21; y--) {
                    if (!Phone3LedLayout.isValid(x, y)) continue;
                    if (lit < solidPixels) {
                        drawPixel(x, y, intensity);
                    } else if (lit == solidPixels && fractional > 0.02f) {
                        drawPixel(x, y, Math.max(1,
                                Math.round(intensity * (0.14f + fractional * 0.86f))));
                    }
                    lit++;
                }
            }
        }
    }

    // ----------------------------------------------------------------- volume

    private void drawVolume(int current, int max, float animatedDotLevel) {
        int bright = s.brightness(s.volume);
        if (bright <= 0) return;
        int safeMax = Math.max(1, max);
        int dim = Math.max(1, Math.round(bright * 0.12f));

        if (s.font == GlyphSettings.FONT_DOT) {
            float pixelHeight = Math.max(0f, Math.min(1f, animatedDotLevel)) * 7f;
            int filled = (int) Math.floor(pixelHeight);
            float fractional = pixelHeight - filled;
            for (int i = 0; i < 7; i++) {
                int y = 15 - i;
                int intensity = i < filled ? bright : 0;
                if (i == filled && fractional > 0.01f) {
                    float stepBrightness = fractional >= 0.5f ? 1f : 0.5f;
                    intensity = Math.round(bright * stepBrightness);
                }
                drawPixel(0, y, intensity);
                drawPixel(24, y, intensity);
            }
            return;
        }

        if (s.font == GlyphSettings.FONT_GRID) {
            float fraction = Math.max(0f, Math.min(1f, current / (float) safeMax));
            int edgeIntensity = Math.round(bright * fraction);
            for (int y : GlyphFontTables.OUTER_VOLUME_Y_LEVELS) {
                drawPixel(0, y, edgeIntensity);
                drawPixel(24, y, edgeIntensity);
            }
            return;
        }

        float level = current / (float) safeMax * 11f;
        for (int i = 0; i < GlyphFontTables.VOLUME_Y_LEVELS.length; i++) {
            float fill = Math.max(0f, Math.min(1f, level - i));
            int intensity = Math.round(dim + (bright - dim) * fill);
            int y = GlyphFontTables.VOLUME_Y_LEVELS[i];
            drawPixel(1, y, intensity);
            drawPixel(23, y, intensity);
        }

        if (current <= 0) {
            float phase = (t % 1500L) / 1500f;
            float breath = 0.5f - 0.5f * (float) Math.cos(phase * Math.PI * 2.0);
            float radius = 0.15f + breath * 1.85f;
            for (int y = 9; y <= 15; y++) {
                float distance = Math.abs(y - 12);
                float ring = (float) Math.exp(-((distance - radius) * (distance - radius)) / 0.42f);
                float centre = (float) Math.exp(-(distance * distance) / 0.80f);
                float amount = 0.04f + ring * 0.42f + centre * (0.22f * (1f - breath));
                int edgeIntensity = Math.round(dim + (bright - dim) * amount);
                drawPixel(0, y, edgeIntensity);
                drawPixel(24, y, edgeIntensity);
            }
        } else if (current >= safeMax) {
            float phase = (t % 1800L) / 1800f;
            float travel = phase < 0.5f ? phase * 2f : 2f - phase * 2f;
            float radius = travel * 3f;
            for (int y = 9; y <= 15; y++) {
                float distance = Math.abs(y - 12);
                float crest = (float) Math.exp(-((distance - radius) * (distance - radius)) / 0.55f);
                float shimmer = 0.05f * (0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2.0));
                float amount = 0.34f + shimmer + crest * 0.66f;
                int edgeIntensity = Math.min(255, Math.round(dim + (bright - dim) * amount));
                drawPixel(0, y, edgeIntensity);
                drawPixel(24, y, edgeIntensity);
            }
        }
    }

    // ----------------------------------------------------------- notification

    private void drawNotifications(FrameInput input) {
        if (input.notificationFlashAlpha > 0f) {
            int flash = s.brightness(s.flash);
            if (flash > 0) {
                if (GlyphOverlayAnimations.isOverlayStyle(s.notificationStyle)) {
                    overlayAnimations.draw(
                            s.notificationStyle,
                            overlaySurface,
                            flash,
                            input.notificationFlashAlpha,
                            input.notificationEndingProgress,
                            t,
                            s.notificationInvert,
                            s.notificationSmoothing == 1,
                            s.clockGuard ? (clockLarge ? 9 : 7) : -1,
                            clockLarge ? 15 : 11);
                } else {
                    drawNotificationFlash(
                            Math.round(flash * input.notificationFlashAlpha),
                            s.notificationStyle,
                            input.notificationEndingProgress);
                }
            }
        }
        if (input.notificationDotAlpha > 0f) {
            drawQuietDots(input.notificationDotAlpha, input.notificationActiveCount);
        }
    }

    private void drawQuietDots(float dotAlpha, int activeCount) {
        int base = s.brightness(s.notification);
        if (base <= 0) return;
        drawPixel(12, 4, Math.round(base * dotAlpha));
        // Subtle secondary dots when multiple unread notifications are waiting.
        if (activeCount >= 2) {
            int side = Math.round(base * dotAlpha * 0.45f);
            drawPixel(10, 4, side);
            if (activeCount >= 3) {
                drawPixel(14, 4, side);
            }
        }
    }

    private void drawNotificationFlash(int intensity, int style, float endingProgress) {
        float cycle = (t % 1300L) / 1300f;
        if (style == 3) { drawNotificationSpiral(intensity, cycle, endingProgress); return; }
        if (style == 4) { drawNotificationDiagonal(intensity, cycle); return; }
        if (style == 5) { drawNotificationCheckerboard(intensity, cycle, endingProgress > 0f); return; }
        if (style == 6) { drawNotificationFigureEight(intensity, cycle, endingProgress > 0f); return; }
        if (style == 1) { drawNotificationRadar(intensity, cycle); return; }
        if (style == 2) { drawNotificationOrbit(intensity, cycle); return; }

        float radius = 0.05f + 1.30f * (0.5f - 0.5f * (float) Math.cos(cycle * Math.PI * 2.0));
        float centerPulse = 0.78f + 0.22f * (0.5f + 0.5f * (float) Math.sin(t / 170.0));
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                float delta = distance - radius;
                float ring = (float) Math.exp(-(delta * delta) / 0.13f);
                float amount = ring * 0.78f;
                if (dx == 0 && dy == 0) amount = Math.max(amount, 0.72f * centerPulse);
                drawPixel(12 + dx, 4 + dy, Math.min(255, Math.round(intensity * amount)));
            }
        }
    }

    private void drawNotificationRadar(int intensity, float cycle) {
        float phase = cycle * (float) (Math.PI * 2.0);
        float pulse = 0.55f + 0.45f * (0.5f + 0.5f * (float) Math.sin(phase));
        drawPixel(12, 4, Math.round(intensity * pulse));
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_RADAR_POINTS.length; i++) {
            float local = 0.5f + 0.5f * (float) Math.sin(phase - i * 1.57f);
            drawPixel(GlyphFontTables.NOTIFICATION_RADAR_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_RADAR_POINTS[i][1],
                    Math.round(intensity * (0.72f * Math.max(0f, local))));
        }
    }

    private void drawNotificationOrbit(int intensity, float cycle) {
        float position = cycle * 8f;
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_ORBIT_POINTS.length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, 8f - distance);
            float amount = 0.90f * (float) Math.exp(-distance * distance / 1.8f);
            drawPixel(GlyphFontTables.NOTIFICATION_ORBIT_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_ORBIT_POINTS[i][1],
                    Math.round(intensity * amount));
        }
        drawPixel(12, 4, Math.round(intensity * 0.32f));
    }

    private void drawNotificationSpiral(int intensity, float cycle, float endingProgress) {
        float position = cycle * GlyphFontTables.NOTIFICATION_SPIRAL_PATH.length;
        float outerWeight = 1f - Math.max(0f, Math.min(1f, endingProgress));
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_SPIRAL_PATH.length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, GlyphFontTables.NOTIFICATION_SPIRAL_PATH.length - distance);
            float amount = outerWeight * (float) Math.exp(-distance * distance / 1.35f);
            drawPixel(GlyphFontTables.NOTIFICATION_SPIRAL_PATH[i][0],
                    GlyphFontTables.NOTIFICATION_SPIRAL_PATH[i][1],
                    Math.round(intensity * amount));
        }
        if (endingProgress > 0f) {
            float centerWeight = endingProgress * endingProgress * (3f - 2f * endingProgress);
            drawPixel(12, 4, Math.round(intensity * centerWeight));
        }
    }

    private void drawNotificationDiagonal(int intensity, float cycle) {
        float position = 2f - 2f * (float) Math.cos(cycle * Math.PI * 2.0);
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS.length; i++) {
            float distance = Math.abs(position - GlyphFontTables.NOTIFICATION_DIAGONAL_LEVELS[i]);
            float amount = 0.96f * (float) Math.exp(-distance * distance / 0.70f);
            drawPixel(GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS[i][1],
                    Math.round(intensity * amount));
        }
    }

    private void drawNotificationCheckerboard(int intensity, float cycle, boolean ending) {
        if (ending) {
            int corner = Math.round(intensity * 0.55f);
            drawPixel(12, 4, intensity);
            drawPixel(11, 3, corner);
            drawPixel(13, 3, corner);
            drawPixel(11, 5, corner);
            drawPixel(13, 5, corner);
            return;
        }
        boolean primary = cycle < 0.5f;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                boolean primaryCell = (dx + dy) % 2 == 0;
                drawPixel(12 + dx, 4 + dy, primaryCell == primary ? intensity : 0);
            }
        }
    }

    private void drawNotificationFigureEight(int intensity, float cycle, boolean ending) {
        if (ending) {
            drawPixel(12, 4, Math.min(255, Math.round(intensity * 1.25f)));
            return;
        }
        float position = cycle * GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH.length;
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH.length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH.length - distance);
            float amount = 0.94f * (float) Math.exp(-distance * distance / 1.05f);
            drawPixel(GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH[i][0],
                    GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH[i][1],
                    Math.round(intensity * amount));
        }
    }

    private void drawPixel(int x, int y, int intensity) {
        if (!Phone3LedLayout.isValid(x, y)) return;
        pixels[y * SIZE + x] = Math.max(0, Math.min(255, intensity));
    }
}
