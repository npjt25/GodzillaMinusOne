package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * How Ghidorah's and King Ghidorah's wings go as they fly (client side: which of their flight clips each plays, from
 * how it's moving; tools/flight_wings.py makes the clips). Flying on steadily, a few beats (2 to 4) and then a long glide
 * (6 to 10 seconds), each a little different, so it never beats like clockwork; banking through turns as it glides
 * (its wing on the inside of the turn down, its heads into it: fly_bank_left / fly_bank_right, the body's roll the
 * renderer's); climbing, harder beats (fly_ascend); gliding down (fly_descend); diving, wings half folded (fly_dive);
 * hanging in the air, deep quick beats (fly_hover); and coming down to land, braking (fly_land).
 *
 * <p>A glide ends, and a run of beats is counted, at the end of a beat (where the beat starts and the glide holds the
 * wings: level), so the change from one to the other (GeckoLib blends them over the controller's transition) is smooth.
 * Climbing, diving and the rest change over when it starts to (held a little first, so a moment's wobble doesn't flick
 * it from one to another).
 */
public final class FlightRhythm {
    /** The clips, by their names after "animation.ghidorah." or "animation.king_ghidorah.". */
    public enum Clip {
        FLAP("fly_flap"), GLIDE("fly_glide"), BANK_LEFT("fly_bank_left"), BANK_RIGHT("fly_bank_right"), HOVER("fly_hover"),
        ASCEND("fly_ascend"), DESCEND("fly_descend"), DIVE("fly_dive"), LAND("fly_land");

        public final String clip;

        Clip(String clip) {
            this.clip = clip;
        }

        /** Whether it's a run of beats or a glide (flying on steadily: the rhythm's own) rather than a manoeuvre. */
        boolean cruising() {
            return this == FLAP || this == GLIDE || this == BANK_LEFT || this == BANK_RIGHT;
        }
    }

    // (blocks a tick, degrees a tick: what counts as climbing, diving, turning... for both of them: Ghidorah flies at
    // 1.3 blocks a tick, King Ghidorah 1.6)
    public static final double CLIMB = 0.3;
    public static final double SINK = -0.25;
    public static final double DIVE = -1.2;
    public static final double STILL = 0.3;
    // (and what it takes to come out of one again: less, so one near the line isn't flicked in and out of it, each
    // time starting its stroke over)
    public static final double CLIMB_OFF = 0.15;
    public static final double SINK_OFF = -0.12;
    public static final double DIVE_OFF = -0.8;
    public static final double STILL_OFF = 0.45;
    public static final float BANK_ON = 1.2F;
    public static final float BANK_OFF = 0.6F;
    /** How long a manoeuvre is held at least (ticks) before another. */
    public static final int HOLD = 10;
    // (a run of 2 to 4 beats, most often 2; then a glide of 6 to 10 seconds: their beats are long, 3 to 4 seconds, so
    // with glides any shorter they'd be beating more than gliding, and gliding is how they mostly look flying on)
    public static final int MIN_BEATS = 2;
    public static final int MAX_BEATS = 4;
    public static final int MIN_GLIDE = 120;
    public static final int MAX_GLIDE = 200;

    private final int beatTicks;
    private final int transition;
    private final RandomSource random;
    private Clip clip = Clip.FLAP;
    private int ticks;
    private int beats;
    private int glideFor;
    private int glided;
    private double climb;
    private double speed;
    private float turn;
    private boolean started;

    /** beatTicks: one of its cruising beats (ticks); transition: its controller's blend from one clip to the next. */
    public FlightRhythm(int beatTicks, int transition, long seed) {
        this.beatTicks = beatTicks;
        this.transition = transition;
        this.random = RandomSource.create(seed);
        this.beats = beats();
    }

    /** How many beats in a run: 2 (more often than not), 3, now and then 4. */
    private int beats() {
        float r = this.random.nextFloat();
        return r < 0.55F ? 2 : r < 0.9F ? 3 : 4;
    }

    /** Back to the start (on the ground again): its next flight starts with a run of beats. */
    public void reset() {
        this.started = false;
        this.clip = Clip.FLAP;
        this.ticks = 0;
        this.glided = 0;
        this.beats = beats();
    }

    /**
     * One tick of its flight: how far it went up ({@code climb}, blocks; down negative) and across ({@code speed}), how
     * far it turned to its left ({@code turnLeft}, degrees), and whether it's coming down to land ({@code landing}).
     * Returns the clip it plays now.
     */
    public Clip tick(double climb, double speed, float turnLeft, boolean landing) {
        if (!this.started) {
            this.started = true;
            this.climb = climb;
            this.speed = speed;
            this.turn = turnLeft;
        } else {
            this.climb += (climb - this.climb) * 0.25;
            this.speed += (speed - this.speed) * 0.25;
            this.turn += (turnLeft - this.turn) * 0.25F;
        }
        this.ticks++;
        Clip want = manoeuvre(landing);
        if (want != null) {
            if (want != this.clip && (this.ticks >= HOLD || this.clip.cruising() || want == Clip.LAND)) {
                change(want);
            }
            return this.clip;
        }
        if (!this.clip.cruising()) {
            if (this.ticks < HOLD) {
                return this.clip;
            }
            // (out of a climb, a dive, a hover: on with a few beats)
            this.beats = MIN_BEATS + this.random.nextInt(2);
            change(Clip.FLAP);
            return this.clip;
        }
        if (this.clip == Clip.FLAP) {
            if (this.ticks >= this.transition + this.beats * this.beatTicks) {
                this.glideFor = MIN_GLIDE + this.random.nextInt(MAX_GLIDE - MIN_GLIDE + 1);
                this.glided = 0;
                change(banking(Clip.GLIDE));
            }
            return this.clip;
        }
        // gliding (or banking as it glides)
        this.glided++;
        if (this.glided >= this.glideFor) {
            this.beats = beats();
            change(Clip.FLAP);
            return this.clip;
        }
        Clip bank = banking(this.clip);
        if (bank != this.clip) {
            change(bank);
        }
        return this.clip;
    }

    /** What it's doing other than flying on steadily, if anything. */
    private Clip manoeuvre(boolean landing) {
        if (landing || this.speed < STILL && this.climb < SINK) {
            return Clip.LAND;
        }
        Clip now = this.clip;
        if (this.climb < DIVE || now == Clip.DIVE && this.climb < DIVE_OFF) {
            return Clip.DIVE;
        }
        if (this.climb > CLIMB || now == Clip.ASCEND && this.climb > CLIMB_OFF) {
            return Clip.ASCEND;
        }
        if (this.speed < STILL || now == Clip.HOVER && this.speed < STILL_OFF) {
            return Clip.HOVER;
        }
        if (this.climb < SINK || now == Clip.DESCEND && this.climb < SINK_OFF) {
            return Clip.DESCEND;
        }
        return null;
    }

    /** Gliding: banked into a turn (or out of one) as it's turning. */
    private Clip banking(Clip gliding) {
        float t = this.turn;
        boolean banked = gliding == Clip.BANK_LEFT || gliding == Clip.BANK_RIGHT;
        float on = banked ? BANK_OFF : BANK_ON;
        if (t > on) {
            return Clip.BANK_LEFT;
        }
        if (t < -on) {
            return Clip.BANK_RIGHT;
        }
        return Clip.GLIDE;
    }

    private void change(Clip to) {
        this.clip = to;
        this.ticks = 0;
    }

    public Clip clip() {
        return this.clip;
    }

    /** How long it's been at this clip (ticks). */
    public int clipTicks() {
        return this.ticks;
    }

    /** Its turn to its left, smoothed (degrees a tick). */
    public float turn() {
        return this.turn;
    }

    /** Its bank for a turn this sharp (degrees, its right wing down: the renderer's roll): 10-35 degrees turning. */
    public static float bankFor(float turnRight) {
        float roll = turnRight * 9.0F;
        if (Math.abs(roll) < 1.0E-3F) {
            return 0.0F;
        }
        return Mth.clamp(roll, -35.0F, 35.0F);
    }
}
