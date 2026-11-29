package com.feneksxx.glyphcomposite;

/**
 * Battery pictures for the 25x25 matrix: three styles, each in three sizes.
 *
 * <p>The size decides the clock too. With a <b>small</b> or a <b>medium</b> battery the clock
 * keeps its large size (rows 9..15): the small battery is thin (one LED tall, the icon three),
 * the medium one is three LEDs tall in every style and sits on rows 17..19. With a
 * <b>large</b> battery the clock shrinks (rows 7..11) and the battery grows into the rows it
 * frees (up to 14..18). The visualizer lives on rows 21..24 and the volume bar on the edge
 * columns, so nothing can overlap.
 *
 * <p>In every style and size the battery sits exactly halfway between the clock and the
 * visualizer: the same number of empty rows above it as below it.
 *
 * <p>Every picture, in every style and size, is exactly {@link #WIDTH} LEDs wide and centred on
 * the middle column (columns 8..16), so switching style or size never moves its edges.
 *
 * <p>A picture is a frame (outline pixels, always lit) and a row of cells that fill in order
 * as the level rises. Charging effects and the long-press overlay work on cells, so every style
 * gets the same behaviour. Pure Java: used by the real toy and by the in-app preview.
 */
final class GlyphBatteryStyles {
    static final int STYLE_LINE = 0;
    static final int STYLE_ICON = 1;
    static final int STYLE_SEGMENTS = 2;
    static final int STYLE_COUNT = 3;

    static final int SIZE_SMALL = 0;
    /** Large clock, battery three LEDs tall, centred between the clock and the visualizer. */
    static final int SIZE_MEDIUM = 1;
    static final int SIZE_LARGE = 2;
    static final int SIZE_COUNT = 3;

    /** Width of every battery picture in LEDs; they sit on columns 8..16, centred on column 12. */
    static final int WIDTH = 9;

    /** Last LED row any battery picture may use; the visualizer starts at row 21. */
    static final int LAST_ROW = 19;

    /** One battery picture. */
    static final class Layout {
        /** Outline pixels, always lit at full battery brightness. May be empty. */
        final int[][] frame;
        /** Cell i is the pixel list {x0, y0, x1, y1, ...}; cells fill in order, first to last. */
        final int[][] cells;
        /** Brightness of an empty cell relative to a full one (0 = dark). */
        final float track;
        /** Whether the outline breathes while charging (the others use the moving highlight). */
        final boolean pulsingFrame;
        /** Brightness of the outline relative to a full cell, so a full battery still reads. */
        final float frameLevel;

        Layout(int[][] frame, int[][] cells, float track, boolean pulsingFrame, float frameLevel) {
            this.frame = frame;
            this.cells = cells;
            this.track = track;
            this.pulsingFrame = pulsingFrame;
            this.frameLevel = frameLevel;
        }
    }

    private static final Layout[][] LAYOUTS = new Layout[STYLE_COUNT][SIZE_COUNT];

    static {
        LAYOUTS[STYLE_LINE][SIZE_SMALL] = line(8, 18, 9, 1, 0.18f);
        LAYOUTS[STYLE_LINE][SIZE_MEDIUM] = line(8, 17, 9, 3, 0.14f);
        LAYOUTS[STYLE_LINE][SIZE_LARGE] = line(8, 15, 9, 3, 0.14f);
        LAYOUTS[STYLE_ICON][SIZE_SMALL] = icon(17, 1, 0.6f);
        // The small icon is already three LEDs tall on rows 17..19, so the medium one is the same
        // (it is not offered for the icon, this only covers a size saved under another style).
        LAYOUTS[STYLE_ICON][SIZE_MEDIUM] = LAYOUTS[STYLE_ICON][SIZE_SMALL];
        LAYOUTS[STYLE_ICON][SIZE_LARGE] = icon(14, 3, 1f);
        LAYOUTS[STYLE_SEGMENTS][SIZE_SMALL] = segments(8, 18, 1, 1);
        LAYOUTS[STYLE_SEGMENTS][SIZE_MEDIUM] = segments(8, 17, 1, 3);
        LAYOUTS[STYLE_SEGMENTS][SIZE_LARGE] = segments(8, 15, 1, 3);
    }

    private GlyphBatteryStyles() { }

    static Layout layout(int style, int size) {
        int s = Math.max(0, Math.min(STYLE_COUNT - 1, style));
        return LAYOUTS[s][Math.max(0, Math.min(SIZE_COUNT - 1, size))];
    }

    /**
     * The sizes offered for a style, in the order they are shown. The icon has only two: its
     * small battery is already three LEDs tall, so a medium one would be the same picture.
     */
    static int[] sizeOptions(int style) {
        return style == STYLE_ICON
                ? new int[] {SIZE_SMALL, SIZE_LARGE}
                : new int[] {SIZE_SMALL, SIZE_MEDIUM, SIZE_LARGE};
    }

    /** The clock keeps its large size next to a small or medium battery and shrinks next to a large one. */
    static boolean clockIsLarge(int size) {
        return size != SIZE_LARGE;
    }

    // ------------------------------------------------------------- builders

    /** A progress bar: one cell per column, {@code thickness} rows tall. */
    private static Layout line(int left, int top, int width, int thickness, float track) {
        int[][] cells = new int[width][];
        for (int i = 0; i < width; i++) {
            int[] px = new int[thickness * 2];
            for (int r = 0; r < thickness; r++) {
                px[r * 2] = left + i;
                px[r * 2 + 1] = top + r;
            }
            cells[i] = px;
        }
        return new Layout(new int[0][], cells, track, false, 1f);
    }

    /**
     * An outlined battery, 9 LEDs wide with a contact on the right: an 8 LED body (columns
     * 8..15) plus the contact (column 16), so the whole picture is centred on column 12.
     * {@code top} is its first row, {@code inner} the number of interior rows; the interior is
     * 6 cells wide. In the small
     * icon the single interior row would be as bright as the outline, so the outline is dimmer.
     */
    private static Layout icon(int top, int inner, float frameLevel) {
        final int left = 8;
        final int right = 15;
        final int bottom = top + inner + 1;
        int count = 0;
        int[][] frame = new int[2 * (right - left + 1) + 2 * inner + inner][];
        for (int x = left; x <= right; x++) {
            frame[count++] = new int[] {x, top};
            frame[count++] = new int[] {x, bottom};
        }
        for (int y = top + 1; y < bottom; y++) {
            frame[count++] = new int[] {left, y};
            frame[count++] = new int[] {right, y};
            frame[count++] = new int[] {right + 1, y}; // the contact
        }
        final int cellCount = right - left - 1;
        int[][] cells = new int[cellCount][];
        for (int i = 0; i < cellCount; i++) {
            int[] px = new int[inner * 2];
            for (int r = 0; r < inner; r++) {
                px[r * 2] = left + 1 + i;
                px[r * 2 + 1] = top + 1 + r;
            }
            cells[i] = px;
        }
        return new Layout(frame, cells, 0f, true, frameLevel);
    }

    /** Five separate blocks of {@code w} x {@code h} LEDs with a one LED gap. */
    private static Layout segments(int left, int top, int w, int h) {
        int[][] cells = new int[5][];
        for (int i = 0; i < 5; i++) {
            int[] px = new int[w * h * 2];
            int n = 0;
            for (int r = 0; r < h; r++) {
                for (int c = 0; c < w; c++) {
                    px[n++] = left + i * (w + 1) + c;
                    px[n++] = top + r;
                }
            }
            cells[i] = px;
        }
        return new Layout(new int[0][], cells, 0.14f, false, 1f);
    }
}
