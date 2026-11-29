package com.feneksxx.glyphcomposite;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Pure-Java bitmap font tables, animation path tables, and locale-safe clock/date formatters.
 * Formatting always emits ASCII digits so bitmap indexing is safe on every system locale.
 */
final class GlyphFontTables {
    private GlyphFontTables() { }

    static final int[][] DIGITS = {
        {7,5,5,5,7}, {2,2,2,2,2}, {7,1,7,4,7}, {7,1,7,1,7}, {5,5,7,1,1},
        {7,4,7,1,7}, {7,4,7,5,7}, {7,1,1,1,1}, {7,5,7,5,7}, {7,5,7,1,7}
    };

    static final int[][] GRID_DIGITS = {
        {7,5,5,5,7}, {2,2,0,2,2}, {7,1,3,4,7}, {7,1,3,1,7}, {5,5,7,1,3},
        {7,4,6,1,7}, {7,4,6,5,7}, {7,1,1,1,3}, {7,5,7,5,7}, {7,5,7,1,7}
    };

    static final int[][] DOT_DIGITS = {
        {2,5,5,5,2}, {2,2,2,2,2}, {6,1,2,4,3}, {6,1,2,1,6}, {5,5,7,1,1},
        {7,4,6,1,6}, {2,4,6,5,2}, {7,1,2,2,2}, {2,5,2,5,2}, {2,5,3,1,2}
    };

    static final int[][] GRID_LARGE_DIGITS = {
        {15,9,9,9,9,9,15}, {2,6,2,2,2,2,7},
        {15,1,1,15,8,8,15}, {15,1,1,7,1,1,15},
        {9,9,9,15,1,1,1}, {15,8,8,15,1,1,15},
        {15,8,8,15,9,9,15}, {15,1,1,1,1,1,1},
        {15,9,9,15,9,9,15}, {15,9,9,15,1,1,15}
    };

    static final int[][] DOT_LARGE_DIGITS = {
        {6,9,9,0,9,9,6}, {0,1,1,0,1,1,0},
        {6,1,1,6,8,8,6}, {6,1,1,6,1,1,6},
        {0,9,9,6,1,1,0}, {6,8,8,6,1,1,6},
        {6,8,8,6,9,9,6}, {6,1,1,0,1,1,0},
        {6,9,9,6,9,9,6}, {6,9,9,6,1,1,6}
    };

    static final int[][] DOT_CHARGING_DIGITS = {
        {6,9,0,9,6}, {1,1,0,1,1}, {6,1,6,8,6}, {6,1,6,1,6},
        {9,9,6,1,1}, {6,8,6,1,6}, {6,8,6,9,6}, {6,1,0,1,1},
        {6,9,6,9,6}, {6,9,6,1,6}
    };

    static final int[][] GRID_CHARGING_DIGITS = {
        {15,9,9,9,15}, {2,6,2,2,7}, {15,1,15,8,15}, {15,1,7,1,15},
        {9,9,15,1,1}, {15,8,15,1,15}, {15,8,15,9,15}, {15,1,1,1,1},
        {15,9,15,9,15}, {15,9,15,1,15}
    };

    /** Width of the '%' glyphs below in LEDs (they are all 7 LEDs tall). */
    static final int PERCENT_WIDTH = 7;

    /**
     * 7x7 '%' for the long-press battery percent (default and grid fonts): two small hollow
     * squares joined by a clean 45-degree slash, one LED between the slash and each square.
     * Each row is a bit mask, the leftmost LED being the highest of the 7 bits.
     * <pre>
     * ###...#
     * #.#..#.
     * ###.#..
     * ...#...
     * ..#.###
     * .#..#.#
     * #...###
     * </pre>
     */
    static final int[] GLYPH_PERCENT_LARGE = {113, 82, 116, 8, 23, 37, 71};

    /**
     * Same '%' with round rings (a diamond of 4 LEDs instead of a square), to match the dot font.
     * <pre>
     * .#....#
     * #.#..#.
     * .#..#..
     * ...#...
     * ..#..#.
     * .#..#.#
     * #....#.
     * </pre>
     */
    static final int[] GLYPH_PERCENT_ROUND = {33, 82, 36, 8, 18, 37, 66};

    static final int[] VISUALIZER_BARS = {6, 8, 10, 12, 14, 16, 18};
    static final int[] VOLUME_Y_LEVELS = {12, 11, 13, 10, 14, 9, 15, 8, 16, 7, 17};
    static final int[] OUTER_VOLUME_Y_LEVELS = {9, 10, 11, 12, 13, 14, 15};

    static final int[][] NOTIFICATION_RADAR_POINTS =
            {{12, 3}, {13, 4}, {12, 5}, {11, 4}};
    static final int[][] NOTIFICATION_ORBIT_POINTS =
            {{11, 3}, {12, 3}, {13, 3}, {13, 4}, {13, 5}, {12, 5}, {11, 5}, {11, 4}};
    static final int[][] NOTIFICATION_SPIRAL_PATH =
            {{11, 3}, {12, 3}, {13, 3}, {13, 4}, {13, 5}, {12, 5}, {11, 5}, {11, 4}};
    static final int[][] NOTIFICATION_DIAGONAL_POINTS =
            {{11, 3}, {12, 3}, {11, 4}, {13, 3}, {12, 4}, {11, 5}, {13, 4}, {12, 5}, {13, 5}};
    static final int[] NOTIFICATION_DIAGONAL_LEVELS =
            {0, 1, 1, 2, 2, 2, 3, 3, 4};
    static final int[][] NOTIFICATION_FIGURE_EIGHT_PATH =
            {{11, 3}, {12, 3}, {13, 3}, {13, 4}, {12, 4},
             {11, 4}, {11, 5}, {12, 5}, {13, 5}, {12, 4}};

    static String formatClockText(long utcMillis, boolean use24Hour, TimeZone timeZone) {
        Calendar cal = Calendar.getInstance(timeZone != null ? timeZone : TimeZone.getDefault(), Locale.US);
        cal.setTimeInMillis(utcMillis);
        int minute = cal.get(Calendar.MINUTE);
        if (use24Hour) {
            int hour = cal.get(Calendar.HOUR_OF_DAY);
            return String.format(Locale.US, "%02d:%02d", hour, minute);
        }
        int hour = cal.get(Calendar.HOUR);
        if (hour == 0) hour = 12;
        return String.format(Locale.US, "%d:%02d", hour, minute);
    }

    static String formatDateText(long utcMillis, TimeZone timeZone) {
        Calendar cal = Calendar.getInstance(timeZone != null ? timeZone : TimeZone.getDefault(), Locale.US);
        cal.setTimeInMillis(utcMillis);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int month = cal.get(Calendar.MONTH) + 1;
        return String.format(Locale.US, "%02d.%02d", day, month);
    }
}
