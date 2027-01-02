package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * (Client side) what a monster's body does of itself over whatever clip it's playing: its neck following its head, and
 * its tail its body, each part a little later than the last; and its habits (a blink, a tilt of its head, a shake of its
 * wings), now one, now another. Pure numbers, ticked with the monster; its model turns its bones by them each frame.
 */
public final class LivingMotion {
    /** Something it does now and then: every {@code min} to {@code max} ticks, taking {@code length}; {@code alone}: not while it's at another. */
    public record Habit(int min, int max, int length, boolean alone) {
    }

    private static final int KEPT = 40;

    private final RandomSource random;
    private final Habit[] habits;
    private final int[] due;
    private final int[] begun;
    private final int[] times;
    private final float[] body = new float[KEPT];
    private final float[] gazeYaw = new float[KEPT];
    private final float[] gazePitch = new float[KEPT];
    private final float[] climb = new float[KEPT];
    private final float[] weights;
    private final float[] before;
    private int age;
    /** How free it is for its habits that are {@code alone}, 0 to 1: one it was at dies away as it attacks, or its head's still down sniffing as it bites. */
    private float ease;
    private float easeBefore;

    public LivingMotion(long seed, int weights, Habit... habits) {
        this.random = RandomSource.create(seed);
        this.weights = new float[weights];
        this.before = new float[weights];
        this.habits = habits;
        this.due = new int[habits.length];
        this.begun = new int[habits.length];
        this.times = new int[habits.length];
        for (int i = 0; i < habits.length; i++) {
            this.due[i] = interval(habits[i]);
            this.begun[i] = Integer.MIN_VALUE / 2;
        }
    }

    private int interval(Habit h) {
        return h.min + this.random.nextInt(h.max - h.min + 1);
    }

    /**
     * A tick of it: which way its body faces, which way it looks (degrees from there, right and down), how fast it's going
     * up, whether it's free to do as it does (nothing scripted), and what each of its weights is to come to.
     */
    public void tick(float bodyYaw, float lookYaw, float lookPitch, double climb, boolean free, float... wants) {
        int i = this.age % KEPT;
        float last = this.age == 0 ? bodyYaw : this.body[(this.age - 1) % KEPT];
        this.body[i] = last + Mth.wrapDegrees(bodyYaw - last);
        this.gazeYaw[i] = lookYaw;
        this.gazePitch[i] = lookPitch;
        this.climb[i] = (float) climb;
        if (this.age == 0) {
            java.util.Arrays.fill(this.body, bodyYaw);
            java.util.Arrays.fill(this.climb, (float) climb);
        }
        this.age++;
        for (int w = 0; w < wants.length; w++) {
            this.before[w] = this.weights[w];
            this.weights[w] = Mth.approach(this.weights[w], wants[w], 0.1F);
        }
        this.easeBefore = this.ease;
        this.ease = Mth.approach(this.ease, free ? 1.0F : 0.0F, 0.125F);
        boolean busy = false;
        for (int h = 0; h < this.habits.length; h++) {
            busy |= this.habits[h].alone && this.age - this.begun[h] < this.habits[h].length;
        }
        for (int h = 0; h < this.habits.length; h++) {
            Habit habit = this.habits[h];
            if (this.age - this.begun[h] < habit.length || --this.due[h] > 0 || habit.alone && (busy || !free)) {
                continue;
            }
            this.begun[h] = this.age;
            this.times[h] = this.random.nextInt(1 << 16);
            this.due[h] = interval(habit);
            busy |= habit.alone;
        }
    }

    /** Whether it's been ticked at all (a statue or a shape isn't: nothing's added to those). */
    public boolean alive() {
        return this.age > 1;
    }

    private float at(float[] kept, double ago, float partial) {
        double t = Math.max(Math.max(0, this.age - KEPT), this.age - 2 + partial - Math.min(ago, KEPT - 3));
        int i = (int) t;
        return Mth.lerp((float) (t - i), kept[i % KEPT], kept[Math.min(i + 1, this.age - 1) % KEPT]);
    }

    /** How far its body faced to the right of where it faces now, {@code ago} ticks since. */
    public float bodyLag(double ago, float partial) {
        return at(this.body, ago, partial) - at(this.body, 0.0, partial);
    }

    public float lookYaw(double ago, float partial) {
        return at(this.gazeYaw, ago, partial);
    }

    public float lookPitch(double ago, float partial) {
        return at(this.gazePitch, ago, partial);
    }

    /** How much faster it was going up, {@code ago} ticks since. */
    public float climbLag(double ago, float partial) {
        return at(this.climb, ago, partial) - at(this.climb, 0.0, partial);
    }

    public float weight(int w, float partial) {
        return Mth.lerp(partial, this.before[w], this.weights[w]);
    }

    /** How far through habit {@code h} it is, 0 to 1; 0: it isn't at it. */
    public float through(int h, float partial) {
        float t = (this.age - this.begun[h] + partial) / this.habits[h].length;
        return t >= 1.0F ? 0.0F : t;
    }

    /** Which of {@code n} it's at habit {@code h} with, this time. */
    public int which(int h, int n) {
        return this.times[h] % n;
    }

    /** The habit sooner than it would be: {@code ticks} off the wait for it. */
    public void hasten(int h, int ticks) {
        this.due[h] -= ticks;
    }

    /** ...and how much of it there is: in, held, and out again. */
    public float habit(int h, float partial) {
        float t = through(h, partial);
        float k = Mth.clamp(Math.min(t, 1.0F - t) * 3.5F, 0.0F, 1.0F);
        return t == 0.0F ? 0.0F : k * k * (3.0F - 2.0F * k) * (this.habits[h].alone ? Mth.lerp(partial, this.easeBefore, this.ease) : 1.0F);
    }

    /** A wandering number, -1 to 1, that never quite repeats: {@code period} ticks or so from one side to the other. */
    public static float wander(double ticks, double period, double phase) {
        double a = ticks * Math.PI / period + phase;
        return (float) (0.6 * Math.sin(a) + 0.4 * Math.sin(a * 1.618 + phase * 2.3));
    }
}
