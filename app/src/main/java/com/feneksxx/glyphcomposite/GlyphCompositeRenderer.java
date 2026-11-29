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
        /** 0..1 fade of the long-press battery percent. */
        float statusAlpha = 1f;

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
        /** Quiet dots to draw (see {@link GlyphNotificationState#dotCountAt}). */
        int notificationActiveCount = 0;
        /** 0..1: how far the side dots are from the middle one, 1 = on their own LEDs. */
        float notificationDotSpread = 1f;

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
            drawStatusOverlay(input.batteryLevel, input.statusAlpha);
            if (input.showNotifications && input.notificationDotAlpha > 0f) {
                drawQuietDots(input.notificationDotAlpha, input.notificationActiveCount,
                        input.notificationDotSpread, false);
            }
            return pixels;
        }

        if (input.showVisualizer && s.visualizerEnabled && input.visualizerEnvelope >= 0.02f) {
            drawVisualizer(input.visualizerEnvelope, input.visualizerSeconds);
        }

        // The battery size decides the clock size: next to a small battery the clock stays
        // large, next to a large battery it shrinks to make room.
        int batterySize = input.batteryCharging && s.chargingLargeBattery
                ? GlyphBatteryStyles.SIZE_LARGE : s.batterySize;
        clockLarge = GlyphBatteryStyles.clockIsLarge(batterySize);
        if (input.showClock) {
            drawClock(input.clockText, clockLarge, input.colonVisible);
        }

        if (input.showBattery) {
            drawBattery(GlyphBatteryStyles.layout(s.batteryStyle, batterySize),
                    input.batteryLevel, input.batteryCharging, input.batteryAnimSeconds);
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

    /**
     * Long press on the Glyph button: the battery percent in the big clock font (the one chosen
     * in the settings), a 7x7 "%" sign and a thin progress line under it.
     */
    private void drawStatusOverlay(int batteryLevel, float alpha) {
        float fade = Math.max(0f, Math.min(1f, alpha));
        int level = Math.max(0, Math.min(100, batteryLevel));
        int digitsIntensity = Math.round(s.brightness(s.clock) * fade);
        if (digitsIntensity <= 0) return;

        final boolean bitmap = s.font == GlyphSettings.FONT_GRID || s.font == GlyphSettings.FONT_DOT;
        final int[][] font = s.font == GlyphSettings.FONT_GRID ? GlyphFontTables.GRID_LARGE_DIGITS
                : GlyphFontTables.DOT_LARGE_DIGITS;
        final int width = bitmap ? 4 : 3;
        final String digits = Integer.toString(level);
        final int percentWidth = GlyphFontTables.PERCENT_WIDTH;
        final int[] percentRows = s.font == GlyphSettings.FONT_DOT
                ? GlyphFontTables.GLYPH_PERCENT_ROUND : GlyphFontTables.GLYPH_PERCENT_LARGE;
        final int total = digits.length() * width + (digits.length() - 1) + 2 + percentWidth;
        final int top = 9;
        int x = (SIZE - total) / 2;
        for (int i = 0; i < digits.length(); i++) {
            int digit = digits.charAt(i) - '0';
            drawBigGlyph(bitmap ? font[digit] : GlyphFontTables.DIGITS[digit], bitmap, x, top,
                    digitsIntensity);
            x += width + 1;
        }
        x += 1;
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col < percentWidth; col++) {
                if ((percentRows[row] & (1 << (percentWidth - 1 - col))) != 0) {
                    drawPixel(x + col, top + row, digitsIntensity);
                }
            }
        }

        // Progress line under the number: a dim track and a bright fill with a soft end.
        int barIntensity = Math.round(s.brightness(s.battery > 0 ? s.battery : s.clock) * fade);
        if (barIntensity <= 0) return;
        int track = Math.max(1, Math.round(barIntensity * 0.14f));
        final int barWidth = 15;
        int barX = (SIZE - barWidth) / 2;
        float filled = level / 100f * barWidth;
        for (int i = 0; i < barWidth; i++) {
            float amount = Math.max(0f, Math.min(1f, filled - i));
            drawPixel(barX + i, 18, Math.round(track + (barIntensity - track) * amount));
        }
    }

    /** One 7-row glyph: a native 4x7 bitmap, or a 3x5 digit stretched to 7 rows. */
    private void drawBigGlyph(int[] rows, boolean bitmap, int startX, int startY, int intensity) {
        for (int row = 0; row < 7; row++) {
            if (bitmap) {
                for (int col = 0; col < 4; col++) {
                    if ((rows[row] & (1 << (3 - col))) != 0) {
                        drawPixel(startX + col, startY + row, intensity);
                    }
                }
            } else {
                int source = Math.min(4, Math.round(row * 4f / 6f));
                for (int col = 0; col < 3; col++) {
                    if ((rows[source] & (1 << (2 - col))) != 0) {
                        drawPixel(startX + col, startY + row, intensity);
                    }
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

    /**
     * Draws any battery picture: the outline, then the cells filled up to the level (the last
     * one partly, so the level reads smoothly), plus the charging effects: a highlight running
     * over the filled cells, a breathing outline on the icon, and a slow pulse when full.
     */
    private void drawBattery(GlyphBatteryStyles.Layout layout, int level, boolean charging,
            double seconds) {
        int intensity = s.brightness(s.battery);
        if (intensity <= 0) return;
        int safeLevel = Math.max(0, Math.min(100, level));
        boolean full = charging && safeLevel >= 100;

        int outline = Math.round(intensity * layout.frameLevel);
        if (full) {
            outline = fullChargePulseIntensity(outline, seconds, 0.68f);
        } else if (charging && layout.pulsingFrame) {
            int pulse = Math.round(35f
                    * (0.5f + 0.5f * (float) Math.sin(seconds * Math.PI * 2.0)));
            outline = Math.min(255, outline + pulse);
        }
        for (int[] pixel : layout.frame) {
            drawPixel(pixel[0], pixel[1], outline);
        }

        final int cellCount = layout.cells.length;
        final float filledAmount = safeLevel / 100f * cellCount;
        final int dim = Math.round(intensity * layout.track);
        if (full) {
            int fullIntensity = fullChargePulseIntensity(intensity, seconds, 0.76f);
            for (int[] cell : layout.cells) drawCell(cell, fullIntensity);
            return;
        }
        for (int i = 0; i < cellCount; i++) {
            float amount = Math.max(0f, Math.min(1f, filledAmount - i));
            drawCell(layout.cells[i], Math.round(dim + (intensity - dim) * amount));
        }
        if (charging) {
            int filled = (int) Math.floor(filledAmount + 0.001f);
            if (filled > 0) {
                int shineCell = (int) Math.floor(seconds * 3.0) % filled;
                drawCell(layout.cells[shineCell], Math.min(255, intensity + 80));
            }
        }
    }

    private void drawCell(int[] cell, int intensity) {
        for (int i = 0; i + 1 < cell.length; i += 2) {
            drawPixel(cell[i], cell[i + 1], intensity);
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
        final float ending = input.notificationEndingProgress;
        if (input.notificationFlashAlpha > 0f) {
            int flash = s.brightness(s.flash);
            if (flash > 0) {
                if (GlyphOverlayAnimations.isOverlayStyle(s.notificationStyle)) {
                    int clockTop = input.showClock && s.brightness(s.clock) > 0
                            ? (clockLarge ? 9 : 7) : -1;
                    overlayAnimations.draw(
                            s.notificationStyle,
                            overlaySurface,
                            flash,
                            input.notificationFlashAlpha,
                            ending,
                            t,
                            s.notificationInvert,
                            s.notificationSmoothing == 1,
                            s.clockGuard,
                            clockTop,
                            clockLarge ? 15 : 11);
                } else {
                    drawNotificationFlash(flash, s.notificationStyle, ending,
                            input.notificationFlashAlpha);
                }
            }
        }
        if (input.notificationDotAlpha > 0f) {
            // While the flash lands in the dot, the shape fades out as the dot fades in: the two
            // are added, so the centre pixel glides from one to the other without a dip.
            drawQuietDots(input.notificationDotAlpha, input.notificationActiveCount,
                    input.notificationDotSpread, ending > 0f);
        }
    }

    private void drawQuietDots(float dotAlpha, int activeCount, float spread, boolean crossfade) {
        int base = s.brightness(s.notification);
        if (base <= 0) return;
        // Never "set": while a flash melts into the dot, the dot must not wipe out the pixel.
        int centre = Math.round(base * dotAlpha);
        if (crossfade) drawPixelAdd(12, 4, centre);
        else drawPixelMax(12, 4, centre);
        // Subtle secondary dots when multiple unread notifications are waiting.
        // They glide out of (or back into) the middle dot and sit exactly on LEDs 10 and 14 at 1.
        if (activeCount >= 2) {
            float reach = 2f * Math.max(0f, Math.min(1f, spread));
            int side = Math.round(base * dotAlpha * 0.45f);
            drawSideDot(12f - reach, side);
            if (activeCount >= 3) {
                drawSideDot(12f + reach, side);
            }
        }
    }

    /** A dot at a fractional column of row 4: its light is shared by the two nearest LEDs. */
    private void drawSideDot(float x, int intensity) {
        int left = (int) Math.floor(x + 0.0001f);
        float part = Math.max(0f, x - left);
        drawPixelMax(left, 4, Math.round(intensity * (1f - part)));
        if (part > 0.001f) drawPixelMax(left + 1, 4, Math.round(intensity * part));
    }

    /** Amounts (0..1) of the seven small styles on the 3x3 cells around the dot, row by row. */
    private final float[] flashCells = new float[9];

    private static int flashCell(int dx, int dy) {
        return (dy + 1) * 3 + (dx + 1);
    }

    private void lightFlashCell(int x, int y, float amount) {
        int i = flashCell(x - 12, y - 4);
        if (amount > flashCells[i]) flashCells[i] = amount;
    }

    /**
     * The small styles live on the 3x3 pixels around the dot. When the flash ends the pattern
     * gives way to a ring of eight points that flies into the middle pixel, so every style
     * finishes the same way: it flows into the dot, and the dot itself lights up only after the
     * ring has arrived (the caller adds it, see {@link GlyphOverlayAnimations#landingDotAlpha}).
     *
     * <p>The points are drawn at sub-pixel positions (their light is shared by the LEDs around
     * them), so on 3x3 LEDs the motion is smooth instead of jumping between a few fixed rings, and
     * the last position is exactly the dot's LED.
     *
     * @param alpha 0..1 while the pattern is born; ignored while it ends
     */
    private void drawNotificationFlash(int intensity, int style, float ending, float alpha) {
        float cycle = (t % 1300L) / 1300f;
        Arrays.fill(flashCells, 0f);
        switch (style) {
            case 1: patternRadar(cycle); break;
            case 2: patternOrbit(cycle); break;
            case 3: patternSpiral(cycle); break;
            case 4: patternDiagonal(cycle); break;
            case 5: patternCheckerboard(cycle); break;
            case 6: patternFigureEight(cycle); break;
            default: patternBreathing(cycle); break;
        }

        final boolean leaving = ending > 0f;
        final float e = Math.max(0f, Math.min(1f, ending));
        final float intro = leaving ? 1f : Math.max(0f, Math.min(1f, alpha));
        // Pattern -> ring of points early in the ending; the ring is gone once the dot takes over.
        final float handOver = smoothstep(0f, 0.25f, e);
        final float land = GlyphOverlayAnimations.landingDotAlpha(e);
        if (leaving) {
            final float progress = Math.max(0f, Math.min(1f,
                    (e - 0.04f) / (GlyphOverlayAnimations.ARRIVE - 0.04f)));
            // Half linear, half eased: steady enough to read as one motion, gentle at both ends.
            final float reach = 1f - 0.5f * (progress + smoothstep(0f, 1f, progress));
            // The light concentrates as the points come together.
            final float level = 0.8f * (1f + 0.6f * (1f - reach) * (1f - reach));
            Arrays.fill(ringCells, 0f);
            for (int oy = -1; oy <= 1; oy++) {
                for (int ox = -1; ox <= 1; ox++) {
                    if (ox == 0 && oy == 0) continue;
                    splatFlashPoint(ox * reach, oy * reach, level);
                }
            }
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int i = flashCell(dx, dy);
                float amount = flashCells[i];
                if (leaving) {
                    amount = amount * (1f - handOver) + Math.min(1f, ringCells[i]) * handOver;
                    amount *= 1f - land;
                }
                amount *= intro;
                drawPixel(12 + dx, 4 + dy, Math.min(255, Math.round(intensity * amount)));
            }
        }
    }

    /** Amounts (0..1) of the ring of points that flies into the dot, on the same 3x3 cells. */
    private final float[] ringCells = new float[9];

    /** A point at a fractional offset from the dot: its light is shared by the four LEDs round it. */
    private void splatFlashPoint(float ox, float oy, float level) {
        int x0 = (int) Math.floor(ox + 0.0001f);
        int y0 = (int) Math.floor(oy + 0.0001f);
        float fx = Math.max(0f, ox - x0);
        float fy = Math.max(0f, oy - y0);
        addRingCell(x0, y0, level, (1f - fx) * (1f - fy));
        addRingCell(x0 + 1, y0, level, fx * (1f - fy));
        addRingCell(x0, y0 + 1, level, (1f - fx) * fy);
        addRingCell(x0 + 1, y0 + 1, level, fx * fy);
    }

    private void addRingCell(int dx, int dy, float level, float weight) {
        if (weight < 0.02f || dx < -1 || dx > 1 || dy < -1 || dy > 1) return;
        int i = flashCell(dx, dy);
        float v = level * Math.min(1f, weight * 1.6f);
        if (v > ringCells[i]) ringCells[i] = v;
    }

    private static float smoothstep(float from, float to, float x) {
        float v = Math.max(0f, Math.min(1f, (x - from) / (to - from)));
        return v * v * (3f - 2f * v);
    }

    private void patternBreathing(float cycle) {
        float radius = 0.05f + 1.30f * (0.5f - 0.5f * (float) Math.cos(cycle * Math.PI * 2.0));
        float centerPulse = 0.78f + 0.22f * (0.5f + 0.5f * (float) Math.sin(t / 170.0));
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                float delta = distance - radius;
                float amount = (float) Math.exp(-(delta * delta) / 0.13f) * 0.78f;
                if (dx == 0 && dy == 0) amount = Math.max(amount, 0.72f * centerPulse);
                flashCells[flashCell(dx, dy)] = amount;
            }
        }
    }

    private void patternRadar(float cycle) {
        float phase = cycle * (float) (Math.PI * 2.0);
        float pulse = 0.55f + 0.45f * (0.5f + 0.5f * (float) Math.sin(phase));
        lightFlashCell(12, 4, pulse);
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_RADAR_POINTS.length; i++) {
            float local = 0.5f + 0.5f * (float) Math.sin(phase - i * 1.57f);
            lightFlashCell(GlyphFontTables.NOTIFICATION_RADAR_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_RADAR_POINTS[i][1],
                    0.72f * Math.max(0f, local));
        }
    }

    private void patternOrbit(float cycle) {
        float position = cycle * 8f;
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_ORBIT_POINTS.length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, 8f - distance);
            lightFlashCell(GlyphFontTables.NOTIFICATION_ORBIT_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_ORBIT_POINTS[i][1],
                    0.90f * (float) Math.exp(-distance * distance / 1.8f));
        }
        lightFlashCell(12, 4, 0.32f);
    }

    private void patternSpiral(float cycle) {
        int length = GlyphFontTables.NOTIFICATION_SPIRAL_PATH.length;
        float position = cycle * length;
        for (int i = 0; i < length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, length - distance);
            lightFlashCell(GlyphFontTables.NOTIFICATION_SPIRAL_PATH[i][0],
                    GlyphFontTables.NOTIFICATION_SPIRAL_PATH[i][1],
                    (float) Math.exp(-distance * distance / 1.35f));
        }
    }

    private void patternDiagonal(float cycle) {
        float position = 2f - 2f * (float) Math.cos(cycle * Math.PI * 2.0);
        for (int i = 0; i < GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS.length; i++) {
            float distance = Math.abs(position - GlyphFontTables.NOTIFICATION_DIAGONAL_LEVELS[i]);
            lightFlashCell(GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS[i][0],
                    GlyphFontTables.NOTIFICATION_DIAGONAL_POINTS[i][1],
                    0.96f * (float) Math.exp(-distance * distance / 0.70f));
        }
    }

    private void patternCheckerboard(float cycle) {
        boolean primary = cycle < 0.5f;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                boolean primaryCell = (dx + dy) % 2 == 0;
                flashCells[flashCell(dx, dy)] = primaryCell == primary ? 1f : 0f;
            }
        }
    }

    private void patternFigureEight(float cycle) {
        int length = GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH.length;
        float position = cycle * length;
        for (int i = 0; i < length; i++) {
            float distance = Math.abs(position - i);
            distance = Math.min(distance, length - distance);
            lightFlashCell(GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH[i][0],
                    GlyphFontTables.NOTIFICATION_FIGURE_EIGHT_PATH[i][1],
                    0.94f * (float) Math.exp(-distance * distance / 1.05f));
        }
    }

    private void drawPixelAdd(int x, int y, int intensity) {
        if (!Phone3LedLayout.isValid(x, y)) return;
        int i = y * SIZE + x;
        pixels[i] = Math.min(255, pixels[i] + Math.max(0, intensity));
    }

    private void drawPixelMax(int x, int y, int intensity) {
        if (!Phone3LedLayout.isValid(x, y)) return;
        int i = y * SIZE + x;
        pixels[i] = Math.max(pixels[i], Math.max(0, Math.min(255, intensity)));
    }

    private void drawPixel(int x, int y, int intensity) {
        if (!Phone3LedLayout.isValid(x, y)) return;
        pixels[y * SIZE + x] = Math.max(0, Math.min(255, intensity));
    }
}
