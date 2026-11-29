package com.feneksxx.glyphcomposite;

import java.util.Arrays;

/**
 * Notification animations that travel across the whole matrix and over everything already
 * drawn on it: an edge ring (four looks) and a heart.
 *
 * <p>Life cycle shared by every style: the shape is born out of the notification dot at
 * (12, 4), grows to full size, plays its loop, and when the flash ends it shrinks back and
 * lands in the same dot. The dot stays dark while the shape is still travelling and lights up
 * only once the shape has arrived ({@link #ARRIVE}), so the ending reads as "the animation
 * turned into the dot". Lines are soft (sub-pixel positions plus a glow), so motion never
 * "jumps" from LED to LED.
 *
 * <p>Where the animation touches pixels that are already lit (clock, battery, volume,
 * visualizer) it can invert them like a negative filter: lit pixels go dark and dark pixels
 * take the animation's light. Without inversion the animation is simply drawn on top.
 *
 * <p>Two smoothing modes. <b>Soft</b> (default) hides the 25x25 grid with glow: sub-pixel
 * positions, a halo around the line and a faint body. <b>Crisp</b> lights as few LEDs as
 * possible: the line is one pixel wide and smoothness comes from brightness along the path
 * (a head shared by two neighbouring LEDs, short trails, particles that fly into the dot)
 * instead of from lighting the pixels next to it.
 *
 * <p>Used by both the real Glyph toy and the in-app preview so they cannot drift apart. It
 * does not touch Android: pixels are read and written through a {@link Surface}.
 */
final class GlyphOverlayAnimations {
    /** The frame being built. {@code set} must ignore coordinates without an LED. */
    interface Surface {
        int get(int x, int y);
        void set(int x, int y, int intensity);
    }

    /** Notification style ids: 0..6 are the original animations, these continue the list. */
    static final int STYLE_RING_SPIN = 7;
    static final int STYLE_RING_HEARTBEAT = 8;
    static final int STYLE_RING_CHASE = 9;
    static final int STYLE_RING_FILL = 10;
    static final int STYLE_HEART = 11;
    static final int FIRST_STYLE = STYLE_RING_SPIN;
    static final int STYLE_COUNT = 5;

    /** Slower birth / return than the small styles, so the motion can be followed. */
    static final long ENTER_MS = 450L;
    static final long TRANSITION_MS = 2200L;
    static final long EXIT_MS = 1200L;

    /**
     * Part of the ending (0..1) after which the shape has arrived in the dot. Until then the dot
     * is dark; after it the dot takes over. Shared by every notification style, by the real
     * toy and by the in-app preview.
     */
    static final float ARRIVE = 0.75f;

    /** Brightness of the quiet dot while the flash is ending: dark until the shape lands. */
    static float landingDotAlpha(float ending) {
        return smooth(ARRIVE, 1f, ending);
    }

    /**
     * Where the side dots are while the flash ends (0 = in the middle dot, 1 = on their own
     * LEDs): they leave the middle dot right after the shape has landed in it.
     */
    static float landingSpread(float ending) {
        return smooth(ARRIVE, 1f, ending);
    }

    static boolean isOverlayStyle(int style) {
        return style >= FIRST_STYLE && style < FIRST_STYLE + STYLE_COUNT;
    }

    private static final int SIZE = Phone3LedLayout.MATRIX_SIZE;
    private static final float DOT_X = 12f;
    private static final float DOT_Y = 4f;
    private static final float CENTER = 12f;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    /** Pixels per heart unit: a small heart, about 7 LEDs wide and 6 tall, above the clock. */
    private static final float HEART_SCALE = 5.3f;
    /**
     * Row of the heart's tip when it is full size. Low enough that a free row stays above the
     * heart for its glow; a small clock (which starts at row 7) pulls it up so it never touches.
     */
    private static final float HEART_TIP_Y = 7.0f;
    /** One heart cycle: a light runs once around the outline, the heart beats twice. */
    private static final long HEART_CYCLE_MS = 2000L;

    /** Edge LEDs (a valid LED with a missing neighbour), ordered clockwise from the top. */
    private static final int[] RING_X;
    private static final int[] RING_Y;
    private static final float[] RING_ANGLE;
    private static final int N;

    static {
        int[] xs = new int[SIZE * SIZE];
        int[] ys = new int[SIZE * SIZE];
        double[] angle = new double[SIZE * SIZE];
        int count = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!Phone3LedLayout.isValid(x, y)) continue;
                boolean edge = !Phone3LedLayout.isValid(x - 1, y) || !Phone3LedLayout.isValid(x + 1, y)
                        || !Phone3LedLayout.isValid(x, y - 1) || !Phone3LedLayout.isValid(x, y + 1);
                if (!edge) continue;
                xs[count] = x;
                ys[count] = y;
                double a = Math.atan2(x - 12.0, 12.0 - y); // 0 at the top, clockwise
                angle[count] = a < 0 ? a + Math.PI * 2.0 : a;
                count++;
            }
        }
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) order[i] = i;
        Arrays.sort(order, (p, q) -> Double.compare(angle[p], angle[q]));
        RING_X = new int[count];
        RING_Y = new int[count];
        RING_ANGLE = new float[count];
        for (int i = 0; i < count; i++) {
            RING_X[i] = xs[order[i]];
            RING_Y[i] = ys[order[i]];
            RING_ANGLE[i] = (float) angle[order[i]];
        }
        N = count;
    }

    private final float[] ringLevel = new float[N];
    /** Light the animation adds, and how strongly it inverts what is under it (0..1 each). */
    private final float[] light = new float[SIZE * SIZE];
    private final float[] inv = new float[SIZE * SIZE];
    private final float[] scratch = new float[SIZE * SIZE];
    private boolean crisp;
    private int clockTop = -1;
    private int clockBottom = -1;
    private float heartTip = HEART_TIP_Y;

    /** How much the animation is toned down over the clock text. */
    private static final float CLOCK_LIGHT_CUT = 0.55f;
    private static final float CLOCK_INVERT_CUT = 0.65f;
    /** The heart passes completely "behind" the clock: nothing is drawn or inverted there. */
    private static final float HEART_CLOCK_CUT = 1f;
    private float guardReach = 1.6f;
    private float lightCut = CLOCK_LIGHT_CUT;
    private float invertCut = CLOCK_INVERT_CUT;

    /**
     * @param base   full brightness of the animation, 0..255
     * @param alpha  0..1 while the shape is being born, then 1
     * @param ending 0 while the flash runs, 0..1 while the shape shrinks into the dot
     * @param nowMs  any monotonic clock, animations loop on it
     * @param invert invert already lit pixels where the animation overlaps them
     * @param crisp  crisp smoothing (fewest LEDs) instead of the soft glow
     * @param clockGuardOn tone the animation down over the clock so the time stays readable
     * @param clockTop first and last LED row of the clock text, or -1 when there is no clock.
     *               Besides the guard it keeps the heart clear of the clock
     */
    void draw(int style, Surface surface, int base, float alpha, float ending, long nowMs,
            boolean invert, boolean crisp, boolean clockGuardOn, int clockTop, int clockBottom) {
        this.crisp = crisp;
        this.clockTop = clockGuardOn ? clockTop : -1;
        this.clockBottom = clockBottom;
        this.heartTip = clockTop >= 0 ? Math.min(HEART_TIP_Y, clockTop - 1f) : HEART_TIP_Y;
        this.guardReach = style == STYLE_HEART ? 1.0f : 1.6f;
        this.lightCut = style == STYLE_HEART ? HEART_CLOCK_CUT : CLOCK_LIGHT_CUT;
        this.invertCut = style == STYLE_HEART ? HEART_CLOCK_CUT : CLOCK_INVERT_CUT;
        Arrays.fill(light, 0f);
        Arrays.fill(inv, 0f);
        final boolean leaving = ending > 0f;
        final float e = clamp01(ending);
        final float intro = leaving ? 1f : clamp01(alpha);
        // How far the quiet dot has taken over: 0 until the shape has arrived in it.
        final float landing = leaving ? landingDotAlpha(e) : 0f;
        // Size factor around the dot: 0 = a point in the dot, 1 = full size.
        final float size;
        if (leaving) {
            float t = clamp01(e / ARRIVE);
            size = 1f - t * t * (3f - 2f * t);
        } else {
            size = style == STYLE_HEART ? easeOutBack(intro) : 1f - (float) Math.pow(1f - intro, 3.0);
        }
        // The shape keeps its full light all the way to the dot and only hands over after it.
        final float fade = leaving ? 1f - landing : smooth(0f, 0.45f, intro);
        // 0 = full size, 1 = a point in the dot: the light concentrates a little on arrival.
        final float gather = leaving ? 1f - size : 0f;
        // Effects that cross the inside of the matrix fade in and out instead of popping.
        final float inner = leaving ? 1f - smooth(0f, 0.22f, e) : smooth(0.85f, 1f, intro);
        final float beat = beatFor(nowMs);

        if (style == STYLE_HEART) {
            drawHeart(size, fade, gather, leaving, e, nowMs);
        } else {
            drawRing(style, size, fade, gather, beat, leaving, e, intro, inner, nowMs);
        }
        if (leaving) drawSpark(e);

        for (int i = 0; i < light.length; i++) {
            int x = i % SIZE;
            int y = i / SIZE;
            // Over the clock the animation passes "behind" the digits: weaker light and a
            // much weaker invert, so a digit may dim a little but never loses its shape.
            float guard = clockGuard(x, y);
            float l = light[i] * (1f - lightCut * guard);
            float k = invert ? inv[i] * (1f - invertCut * guard) : 0f;
            if (l < 0.004f && k < 0.004f) continue;
            float add = base * l;
            float under = surface.get(x, y);
            float plain = Math.max(under, add);
            float negative = Math.max(0f, add - under);
            surface.set(x, y, Math.max(0, Math.min(255, Math.round(plain + (negative - plain) * k))));
        }
    }

    /** 1 inside the clock's rectangle (columns 2..22 and its rows), fading out over a LED. */
    private float clockGuard(int x, int y) {
        if (clockTop < 0) return 0f;
        float dy = Math.max(Math.max(clockTop - y, y - clockBottom), 0);
        float dx = Math.max(Math.max(2 - x, x - 22), 0);
        return clamp01(guardReach - dy) * clamp01(guardReach - dx);
    }

    // ------------------------------------------------------------------- ring

    private void drawRing(int style, float size, float fade, float gather, float beat,
            boolean leaving, float e, float intro, float inner, long nowMs) {
        float headAngle = 0f;
        switch (style) {
            case STYLE_RING_HEARTBEAT:
                Arrays.fill(ringLevel, crisp ? 0.12f + 0.88f * beat : 0.10f + 0.90f * beat);
                break;
            case STYLE_RING_CHASE: chase(nowMs); break;
            case STYLE_RING_FILL: fill(nowMs); break;
            default: headAngle = spin(nowMs); break;
        }
        // The pattern settles into an even ring slowly, while the ring is already shrinking, so
        // the ring never "flashes" at the start of the ending.
        final float relax = leaving ? smooth(0f, 0.5f, e) : 0f;
        // The light concentrates a little as the ring gets close to the dot.
        final float boost = 1f + 0.33f * gather * gather;
        if (crisp) {
            drawRingCrisp(style, size, fade, boost, leaving, e, intro, inner, nowMs, headAngle);
            return;
        }

        // When the ring is very small, switch from individual splatted particles to a clean
        // radial glow centered at the dot. This avoids the ugly pixel cluster that many
        // overlapping splats create when they all land on the same 2x2 patch of LEDs.
        // The crossfade begins when size drops below 0.35 (about 4 LEDs from the dot).
        final float gatherGlow = leaving ? smooth(0.35f, 0.08f, size) : 0f;

        if (gatherGlow < 0.995f) {
            // Individual ring particles: their weight fades out as the glow takes over.
            float particleWeight = 1f - gatherGlow;
            for (int i = 0; i < N; i++) {
                float level = Math.min(1f,
                        (ringLevel[i] + (0.75f - ringLevel[i]) * relax) * fade * boost);
                float x = DOT_X + (RING_X[i] - DOT_X) * size;
                float y = DOT_Y + (RING_Y[i] - DOT_Y) * size;
                splat(x, y, level * particleWeight);
            }
        }

        if (gatherGlow > 0.005f) {
            // A clean radial glow that shrinks into the dot. Its radius tracks the ring size,
            // but no smaller than half a pixel so the last frame is a smooth point, not a pop.
            float glowRadius = Math.max(0.45f, size * 12f);
            float peak = Math.min(1f, fade * boost) * gatherGlow;
            for (int y = Math.max(0, (int)(DOT_Y - glowRadius - 1.5f));
                 y <= Math.min(SIZE - 1, (int)(DOT_Y + glowRadius + 1.5f)); y++) {
                for (int x = Math.max(0, (int)(DOT_X - glowRadius - 1.5f));
                     x <= Math.min(SIZE - 1, (int)(DOT_X + glowRadius + 1.5f)); x++) {
                    float dx = x - DOT_X;
                    float dy = y - DOT_Y;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    float l = peak * (float) Math.exp(-(d * d) / (glowRadius * glowRadius * 0.45f));
                    if (l < 0.004f) continue;
                    plot(x, y, l, smooth(0.08f, 0.34f, l));
                }
            }
        }

        bloom(style == STYLE_RING_HEARTBEAT ? 0.18f + 0.22f * beat : 0.30f);

        if (inner <= 0.01f) return;
        // Effects that cross the inside of the matrix, where the clock and other objects are.
        if (style == STYLE_RING_SPIN) {
            stampWedge(headAngle, 0.95f, 0.24f * fade * inner);
        } else if (style == STYLE_RING_HEARTBEAT) {
            float p = (nowMs % 1500L) / 1500f;
            shockwave((p - 0.10f) / 0.55f, 0.95f * inner);
            shockwave((p - 0.30f) / 0.50f, 0.45f * inner);
        } else if (style == STYLE_RING_FILL) {
            float q = (nowMs % 2400L) / 2400f;
            shockwave((q - 0.70f) / 0.18f, 0.70f * inner);
        }
    }

    // ------------------------------------------------------------ crisp ring

    /**
     * Crisp ring: every LED of the ring is a particle. While the shape is born or leaves, each
     * particle flies along a straight line to or from the dot with a short trail behind it;
     * in the loop the pattern itself (comet, beat, lights) carries the motion.
     *
     * <p>When the particles are very close to the dot (size &lt; 0.35), they crossfade into a
     * clean radial glow so the ending reads as a smooth point that melts into the dot.
     */
    private void drawRingCrisp(int style, float size, float fade, float boost, boolean leaving,
            float e, float intro, float inner, long nowMs, float headAngle) {
        // While growing the pattern starts as an even ring so the shape reads; while leaving it
        // settles into one gradually.
        float relax = leaving ? smooth(0f, 0.5f, e) : 1f - smooth(0.55f, 1f, intro);
        boolean moving = size < 0.995f;
        float dir = leaving ? 1f : -1f; // the trail lies behind the direction of travel

        // Smooth crossfade from individual particles to a radial glow when very close to the dot.
        final float gatherGlow = leaving ? smooth(0.35f, 0.08f, size) : 0f;

        if (gatherGlow < 0.995f) {
            float particleWeight = 1f - gatherGlow;
            for (int i = 0; i < N; i++) {
                float level = Math.min(1f,
                        (ringLevel[i] + (0.6f - ringLevel[i]) * relax) * fade * boost);
                if (level < 0.02f) continue;
                plotRounded(i, size, level * particleWeight);
                if (moving) {
                    plotRounded(i, clamp01(size + dir * 0.07f), level * 0.40f * particleWeight);
                    plotRounded(i, clamp01(size + dir * 0.14f), level * 0.18f * particleWeight);
                }
            }
        }

        if (gatherGlow > 0.005f) {
            // A tight radial glow that shrinks into the dot: one pixel radius converging smoothly.
            float glowRadius = Math.max(0.4f, size * 12f);
            float peak = Math.min(1f, fade * boost) * gatherGlow;
            for (int y = Math.max(0, (int)(DOT_Y - glowRadius - 1.2f));
                 y <= Math.min(SIZE - 1, (int)(DOT_Y + glowRadius + 1.2f)); y++) {
                for (int x = Math.max(0, (int)(DOT_X - glowRadius - 1.2f));
                     x <= Math.min(SIZE - 1, (int)(DOT_X + glowRadius + 1.2f)); x++) {
                    float dx = x - DOT_X;
                    float dy = y - DOT_Y;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    float l = peak * (float) Math.exp(-(d * d) / (glowRadius * glowRadius * 0.40f));
                    if (l < 0.004f) continue;
                    plot(x, y, l, smooth(0.08f, 0.34f, l));
                }
            }
        }

        if (inner <= 0.01f) return;
        if (style == STYLE_RING_SPIN) {
            spokes(headAngle, fade * inner);
        } else if (style == STYLE_RING_HEARTBEAT) {
            float p = (nowMs % 1500L) / 1500f;
            thinWave((p - 0.10f) / 0.55f, 0.90f * inner);
        } else if (style == STYLE_RING_FILL) {
            float q = (nowMs % 2400L) / 2400f;
            thinWave((q - 0.70f) / 0.18f, 0.70f * inner);
        }
    }

    private void plotRounded(int ringIndex, float size, float level) {
        int x = Math.round(DOT_X + (RING_X[ringIndex] - DOT_X) * size);
        int y = Math.round(DOT_Y + (RING_Y[ringIndex] - DOT_Y) * size);
        plot(x, y, level, smooth(0.08f, 0.34f, level));
    }

    /** A one-pixel radar beam from the middle to the edge, with two fading echoes behind it. */
    private void spokes(float headAngle, float fade) {
        final float[] levels = {0.34f, 0.17f, 0.08f};
        final float[] invert = {1f, 0.7f, 0.35f};
        for (int g = 0; g < levels.length; g++) {
            float angle = headAngle - g * 0.20f;
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            for (float r = 3f; r <= 12.2f; r += 0.5f) {
                plot(Math.round(CENTER + r * sin), Math.round(CENTER - r * cos),
                        levels[g] * fade, invert[g]);
            }
        }
    }

    /** A circle one pixel thick that contracts from the edge to the middle while it fades. */
    private void thinWave(float progress, float peak) {
        if (progress <= 0f || progress >= 1f) return;
        float radius = 12.3f * (1f - smooth(0f, 1f, progress));
        if (radius < 0.8f) return;
        float level = peak * (float) Math.pow(1f - progress, 0.7) * smooth(0f, 0.08f, progress);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x - CENTER;
                float dy = y - CENTER;
                float d = Math.abs((float) Math.sqrt(dx * dx + dy * dy) - radius);
                if (d >= 0.85f) continue;
                float l = level * smooth(0.85f, 0.35f, d);
                plot(x, y, l, smooth(0.08f, 0.34f, l));
            }
        }
    }

    /** A bright comet with a long soft tail runs clockwise; returns the comet's angle. */
    private float spin(long nowMs) {
        float theta = (nowMs % 1700L) / 1700f * TWO_PI;
        float head = indexFromAngle(theta);
        float core = (crisp ? 0.10f : 0.18f) * N;
        float tail = (crisp ? 0.24f : 0.50f) * N;
        float tailPeak = crisp ? 0.30f : 0.28f;
        float floor = crisp ? 0f : 0.10f;
        for (int i = 0; i < N; i++) {
            float behind = wrap(head - i);
            float level = behind < core ? (float) Math.pow(1f - behind / core, crisp ? 1.8 : 1.5) : 0f;
            if (behind < tail) {
                level = Math.max(level, tailPeak * (float) Math.pow(1f - behind / tail, 2.0));
            }
            // The head sits between two LEDs: its brightness is shared by both.
            float ahead = wrap(i - head);
            float lead = crisp ? 1f : 1.2f;
            if (ahead < lead) level = Math.max(level, 1f - ahead / lead);
            ringLevel[i] = Math.max(floor, level);
        }
        return theta;
    }

    /** Twelve comets with short tails chase each other around the ring. */
    private void chase(long nowMs) {
        final int lights = 12;
        float spacing = N / (float) lights;
        // Use double to avoid float precision loss on large nowMs values, then cast.
        float shift = (float) ((nowMs * 0.014) % (double) spacing);
        for (int i = 0; i < N; i++) {
            float behind = ((shift - i) % spacing + spacing) % spacing;
            float ahead = spacing - behind;
            float level = Math.max((float) Math.exp(-behind / (crisp ? 0.9f : 1.5f)),
                    (float) Math.exp(-ahead * ahead / 0.35f));
            ringLevel[i] = Math.max(crisp ? 0f : 0.07f, level);
        }
    }

    /** The ring draws itself clockwise like a progress circle, flashes, holds and fades. */
    private void fill(long nowMs) {
        float q = (nowMs % 2400L) / 2400f;
        float end = Math.min(1f, q / 0.70f) * N;
        float fade = q < 0.84f ? 1f : Math.max(0f, 1f - (q - 0.84f) / 0.16f);
        float flash = gauss(q, 0.72f, 0.035f);
        for (int i = 0; i < N; i++) {
            float covered = Math.max(0f, Math.min(1f, end - i));
            float nearHead = (float) Math.exp(-Math.max(0f, end - i) / 3f);
            float lit = covered * (0.62f + 0.38f * nearHead);
            lit = Math.max(lit, covered * flash);
            ringLevel[i] = Math.max(crisp ? 0f : 0.07f, lit * fade);
        }
    }

    /** Light and negative zone behind a rotating beam, from the middle to the edge. */
    private void stampWedge(float headAngle, float span, float peak) {
        if (peak <= 0f) return;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x - CENTER;
                float dy = y - CENTER;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                if (r < 2.5f || r > 12.6f) continue;
                float angle = (float) Math.atan2(dx, -dy);
                if (angle < 0f) angle += TWO_PI;
                float behind = ((headAngle - angle) % TWO_PI + TWO_PI) % TWO_PI;
                float amount;
                if (behind < span) {
                    amount = (float) Math.pow(1f - behind / span, 1.5);
                } else if (behind > TWO_PI - 0.10f) {
                    amount = 1f - (TWO_PI - behind) / 0.10f;
                } else {
                    continue;
                }
                float radial = smooth(2.5f, 5.5f, r);
                float l = peak * amount * radial;
                plot(x, y, l, smooth(0.03f, 0.10f, l));
            }
        }
    }

    /** A thin circle that contracts from the edge towards the middle while it fades. */
    private void shockwave(float progress, float peak) {
        if (progress <= 0f || progress >= 1f) return;
        float radius = 12.3f * (1f - smooth(0f, 1f, progress));
        if (radius < 0.8f) return;
        float level = peak * (float) Math.pow(1f - progress, 0.7) * smooth(0f, 0.08f, progress);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float dx = x - CENTER;
                float dy = y - CENTER;
                float d = (float) Math.sqrt(dx * dx + dy * dy) - radius;
                if (d > 1.8f || d < -1.8f) continue;
                float l = level * (float) Math.exp(-d * d / 0.7f);
                plot(x, y, l, smooth(0.08f, 0.34f, l));
            }
        }
    }

    // ------------------------------------------------------------------ heart

    /**
     * A small heart above the clock, in the free rows of the matrix, so neither the clock nor
     * the battery can touch it. It grows out of the notification dot, beats (lub-dub: the body
     * brightens, the heart swells a little and a soft halo flashes), a light runs round its
     * outline, and when the flash ends it shrinks back into the dot.
     *
     * <p>The shape comes from an exact distance function, so the contour stays clean at any size
     * and the beat never makes it jump from LED to LED.
     */
    private void drawHeart(float size, float fade, float gather, boolean leaving, float e,
            long nowMs) {
        final float q = (nowMs % HEART_CYCLE_MS) / (float) HEART_CYCLE_MS;
        // Beat and runner fade in once the heart is grown and fade out as it starts to leave.
        final float life = leaving ? 1f - smooth(0f, 0.25f, e) : smooth(0.7f, 1f, size);
        final float beat = life * Math.min(1f, Math.max(gauss(q, 0.05f, 0.035f),
                0.70f * gauss(q, 0.21f, 0.045f)));

        // The resting shape (without beat) determines the layout and the heart's center.
        final float rest = HEART_SCALE;
        final float restScale = Math.max(0.03f, rest * size);
        final float cx = CENTER;
        // The heart grows from the dot at (12, 4); at full size its tip rests on heartTip.
        final float restCy = DOT_Y + (heartTip - 0.552f * rest - DOT_Y) * size;

        // Beat swells around the heart's area centroid (heart-unit py ≈ 0.65), so top lobes,
        // sides, and lower V-slopes expand evenly in all directions instead of only top or bottom.
        // Crisp has no outer glow halo, so it uses a slightly larger swell for symmetric edge motion.
        final float full = rest * (1f + (crisp ? 0.14f : 0.11f) * beat);
        final float scale = Math.max(0.03f, full * size);
        // Shift cy (midpoint py = 0.552) so the pixel at py = 0.65 stays fixed during the beat.
        final float cy = restCy + (0.65f - 0.552f) * (scale - restScale);
        // The light concentrates a little as the heart gets close to the dot.
        final float boost = 1f + 0.9f * gather * gather;

        final float headAngle = q * TWO_PI;
        final float body = 0.38f + 0.42f * beat;
        final float rimRest = 0.30f + 0.20f * beat;

        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                // Heart units: tip at the bottom, about 1.2 wide and 1.1 high.
                float sd = heartDistance((x - cx) / scale, (cy - y) / scale + 0.552f) * scale;
                if (sd > 3.2f) continue;

                float inside = crisp ? smooth(0.5f, -0.5f, sd) : clamp01(0.5f - sd / 1.1f);
                float rim = crisp ? smooth(0.85f, 0.35f, Math.abs(sd + 0.2f))
                        : (float) Math.exp(-(sd + 0.3f) * (sd + 0.3f) / 0.55f);

                float runner = 0f;
                if (life > 0f && rim > 0.05f) {
                    float angle = (float) Math.atan2(x - cx, cy - y);
                    if (angle < 0f) angle += TWO_PI;
                    float behind = ((headAngle - angle) % TWO_PI + TWO_PI) % TWO_PI;
                    runner = behind < TWO_PI - 0.25f
                            ? (float) Math.exp(-behind / 0.85f)
                            : 1f - (behind - (TWO_PI - 0.25f)) / 0.25f; // bright tip of the light
                    runner *= life;
                }

                float l = Math.max(body * inside, Math.min(1f, rimRest + 0.85f * runner) * rim);
                if (!crisp && sd > 0f) {
                    l = Math.max(l, 0.34f * beat * (float) Math.exp(-sd * sd / 1.8f));
                }
                l = Math.min(1f, l * fade * boost);
                if (l < 0.004f) continue;
                plot(x, y, l, smooth(0.08f, 0.34f, l));
            }
        }
    }

    /** Signed distance to a heart with its tip at the origin (negative inside). */
    private static float heartDistance(float px, float py) {
        px = Math.abs(px);
        if (py + px > 1f) {
            float dx = px - 0.25f;
            float dy = py - 0.75f;
            return (float) Math.sqrt(dx * dx + dy * dy) - 0.35355339f;
        }
        float ax = px;
        float ay = py - 1f;
        float m = 0.5f * Math.max(px + py, 0f);
        float bx = px - m;
        float by = py - m;
        float d = (float) Math.sqrt(Math.min(ax * ax + ay * ay, bx * bx + by * by));
        return px > py ? d : -d;
    }

    /**
     * A gentle glow around the dot at the moment the shape lands in it: a soft halo that
     * slowly expands outward and fades, so the landing reads as a calm exhale rather than
     * a burst. Peaks well after the shape arrives and dies out very smoothly.
     */
    private void drawSpark(float e) {
        // Wider, slower envelope: fade-in starts earlier, fade-out is longer
        float sparkIn = smooth(ARRIVE - 0.12f, ARRIVE + 0.06f, e);
        float sparkOut = 1f - smooth(ARRIVE + 0.06f, 1f, e);
        float spark = sparkIn * sparkOut;
        // Extra cubic softening so the peak is rounded, not a sharp triangle
        spark = spark * spark * (3f - 2f * spark);
        if (spark <= 0f) return;
        // The halo expands slowly from the dot outward.
        float expand = smooth(ARRIVE - 0.06f, 1f, e);
        float radius = 0.2f + expand * 1.2f;
        for (int y = Math.max(0, (int)(DOT_Y - 3)); y <= Math.min(SIZE - 1, (int)(DOT_Y + 3)); y++) {
            for (int x = Math.max(0, (int)(DOT_X - 3)); x <= Math.min(SIZE - 1, (int)(DOT_X + 3)); x++) {
                if (x == (int) DOT_X && y == (int) DOT_Y) continue; // skip the dot itself
                float dx = x - DOT_X;
                float dy = y - DOT_Y;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                // Wider Gaussian ring profile for softer edges
                float ring = (float) Math.exp(-((d - radius) * (d - radius)) / 0.55f);
                float l = 0.20f * spark * ring;
                if (l < 0.004f) continue;
                plot(x, y, l, 0f);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Puts a point on the grid with sub-pixel accuracy (bilinear), keeping the brightest. */
    private void splat(float x, float y, float level) {
        if (level < 0.004f) return;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        splatCell(x0, y0, level, (1f - fx) * (1f - fy));
        splatCell(x0 + 1, y0, level, fx * (1f - fy));
        splatCell(x0, y0 + 1, level, (1f - fx) * fy);
        splatCell(x0 + 1, y0 + 1, level, fx * fy);
    }

    private void splatCell(int x, int y, float level, float weight) {
        if (weight < 0.02f) return;
        float l = level * Math.min(1f, weight * 1.6f);
        plot(x, y, l, smooth(0.08f, 0.34f, l));
    }

    /** Soft glow: every cell borrows a share of its brightest neighbour. */
    private void bloom(float amount) {
        System.arraycopy(light, 0, scratch, 0, light.length);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float near = 0f;
                if (x > 0) near = Math.max(near, scratch[y * SIZE + x - 1]);
                if (x < SIZE - 1) near = Math.max(near, scratch[y * SIZE + x + 1]);
                if (y > 0) near = Math.max(near, scratch[(y - 1) * SIZE + x]);
                if (y < SIZE - 1) near = Math.max(near, scratch[(y + 1) * SIZE + x]);
                float glow = near * amount;
                int i = y * SIZE + x;
                if (glow > light[i]) {
                    light[i] = glow;
                    inv[i] = Math.max(inv[i], smooth(0.08f, 0.34f, glow));
                }
            }
        }
    }

    private void plot(int x, int y, float l, float k) {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
        int i = y * SIZE + x;
        if (l > light[i]) light[i] = l;
        if (k > inv[i]) inv[i] = k;
    }

    /** Position on the ring (as an index) of the edge LED at the given clockwise angle. */
    private static float indexFromAngle(float theta) {
        for (int i = 0; i < N; i++) {
            float a0 = RING_ANGLE[i];
            float a1 = i + 1 < N ? RING_ANGLE[i + 1] : RING_ANGLE[0] + TWO_PI;
            float t = theta;
            if (i + 1 >= N && t < a0) t += TWO_PI;
            if (t >= a0 && t < a1) return i + (a1 > a0 ? (t - a0) / (a1 - a0) : 0f);
        }
        return 0f;
    }

    /** Strong beat, softer beat, rest: used by the pulsing ring and by the heart. */
    private static float beatFor(long nowMs) {
        float p = (nowMs % 1500L) / 1500f;
        return Math.min(1f, gauss(p, 0.12f, 0.06f) + 0.75f * gauss(p, 0.30f, 0.07f));
    }

    private static float wrap(float value) {
        return ((value % N) + N) % N;
    }

    private static float gauss(float x, float centre, float width) {
        float d = (x - centre) / width;
        return (float) Math.exp(-d * d);
    }

    private static float easeOutBack(float t) {
        final float c1 = 1.15f;
        float u = t - 1f;
        return 1f + (c1 + 1f) * u * u * u + c1 * u * u;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float smooth(float from, float to, float x) {
        float t = clamp01((x - from) / (to - from));
        return t * t * (3f - 2f * t);
    }
}
