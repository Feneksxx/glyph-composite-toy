package com.feneksxx.glyphcomposite;

/**
 * Exact Phone (3) LED allocation, generated from the official
 * "Phone 3 Glyph Matrix LED allocation.svg" included with GDK 1.1.
 * A 1 means that the corresponding 25x25 coordinate is a physical LED.
 */
final class Phone3LedLayout {
    static final int MATRIX_SIZE = 25;
    static final int PIXEL_COUNT = MATRIX_SIZE * MATRIX_SIZE;

    private static final String[] SDK_ALLOCATION = {
        "0000000001111111000000000",
        "0000000111111111110000000",
        "0000011111111111111100000",
        "0000111111111111111110000",
        "0001111111111111111111000",
        "0011111111111111111111100",
        "0011111111111111111111100",
        "0111111111111111111111110",
        "0111111111111111111111110",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "1111111111111111111111111",
        "0111111111111111111111110",
        "0111111111111111111111110",
        "0011111111111111111111100",
        "0011111111111111111111100",
        "0001111111111111111111000",
        "0000111111111111111110000",
        "0000011111111111111100000",
        "0000000111111111110000000",
        "0000000001111111000000000"
    };

    private static final boolean[][] VALID_LEDS = createLedMap();
    static final int[] VALID_X;
    static final int[] VALID_Y;
    static final int[] VALID_INDICES;
    static final int LED_COUNT;

    static {
        int count = 0;
        for (int y = 0; y < MATRIX_SIZE; y++) {
            for (int x = 0; x < MATRIX_SIZE; x++) {
                if (VALID_LEDS[y][x]) count++;
            }
        }
        LED_COUNT = count;
        VALID_X = new int[count];
        VALID_Y = new int[count];
        VALID_INDICES = new int[count];
        int idx = 0;
        for (int y = 0; y < MATRIX_SIZE; y++) {
            for (int x = 0; x < MATRIX_SIZE; x++) {
                if (VALID_LEDS[y][x]) {
                    VALID_X[idx] = x;
                    VALID_Y[idx] = y;
                    VALID_INDICES[idx] = y * MATRIX_SIZE + x;
                    idx++;
                }
            }
        }
    }

    private Phone3LedLayout() { }

    static boolean isValid(int x, int y) {
        return x >= 0 && x < MATRIX_SIZE && y >= 0 && y < MATRIX_SIZE && VALID_LEDS[y][x];
    }

    private static boolean[][] createLedMap() {
        boolean[][] result = new boolean[MATRIX_SIZE][MATRIX_SIZE];
        for (int y = 0; y < SDK_ALLOCATION.length; y++) {
            for (int x = 0; x < SDK_ALLOCATION[y].length(); x++) {
                result[y][x] = SDK_ALLOCATION[y].charAt(x) == '1';
            }
        }
        return result;
    }
}
