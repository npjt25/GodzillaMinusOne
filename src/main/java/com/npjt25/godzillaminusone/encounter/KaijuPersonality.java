package com.npjt25.godzillaminusone.encounter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * A Godzilla's temper, once a second: six meters, 0 to 100, rising and falling with what goes on round him, and from them
 * what he's about ({@link KaijuBehavior}), held at least a while before it changes (so he doesn't flit from one thing
 * to the next), escalating at once when he's hurt.
 * <ul>
 *   <li>Minus One: animalistic and territorial, easily provoked, vocal, quick to go straight for whoever it is, drawn to
 *       where people are.</li>
 *   <li>Minus Zero: patient and calculating, watching from under the water, stalking, staring down with his display or
 *       his roars, vanishing and coming back, long spells perfectly still; slow to anger, and harder to read.</li>
 * </ul>
 * Pure bookkeeping: what it means for him (who he goes for, where he goes, his roars) is GodzillaEntity's.
 */
public final class KaijuPersonality {
    public enum Profile {
        MINUS_ONE(45.0F, 30.0F, 3.0F, 1.0F, 5.0F, 200, 800, 0.0F),
        MINUS_ZERO(65.0F, 18.0F, 5.0F, 0.5F, 2.5F, 400, 1800, 0.25F);

        /** Aggression from which he hunts. */
        final float provoked;
        /** Aggression from a blow. */
        final float hurtAnger;
        /** Curiosity a second with someone about. */
        final float curiosityGain;
        /** Aggression lost a second. */
        final float calming;
        /** Territorial interest a second with someone close. */
        final float territorialGain;
        /** Shortest time (ticks) in a state before he moves on to another (being hurt aside). */
        final int minTicks;
        /** Shortest time (ticks) between the roars that tell what he's about. */
        final int roarEvery;
        /** Chance, a second with nobody about, that he goes perfectly still a while. */
        final float stillness;

        Profile(float provoked, float hurtAnger, float curiosityGain, float calming, float territorialGain, int minTicks,
                int roarEvery, float stillness) {
            this.provoked = provoked;
            this.hurtAnger = hurtAnger;
            this.curiosityGain = curiosityGain;
            this.calming = calming;
            this.territorialGain = territorialGain;
            this.minTicks = minTicks;
            this.roarEvery = roarEvery;
            this.stillness = stillness;
        }
    }

    /**
     * What's round him, this second: the nearest player ({@code playerDistance}, negative: none within reach;
     * {@code seen}: in his line of sight), whether he has a target ({@code hunting}), his health (0 to 1), whether he's
     * in deep water, and whether he's charging or just fired his breath ({@code breathing}).
     */
    public record Stimulus(double playerDistance, boolean seen, boolean hunting, float health, boolean inWater, boolean breathing) {
    }

    public final Profile profile;
    private KaijuBehavior state = KaijuBehavior.CALM;
    private int stateTicks;
    /** Set by command (/godzilla behavior set): held till reset. */
    @Nullable
    private KaijuBehavior forced;
    public float aggression;
    public float curiosity;
    public float awareness;
    public float territorial;
    public float exhaustion;
    public float interest;
    /** Ticks left of a spell of stillness (Minus Zero). */
    private int stillTicks;
    private long lastRoar = Long.MIN_VALUE / 2;
    /** How quickly his aggression and his curiosity rise (the server's settings: 1, as made). */
    private float aggressionRate = 1.0F;
    private float curiosityRate = 1.0F;

    public KaijuPersonality(Profile profile) {
        this.profile = profile;
    }

    public KaijuBehavior state() {
        return this.forced != null ? this.forced : this.state;
    }

    @Nullable
    public KaijuBehavior forced() {
        return this.forced;
    }

    public int stateTicks() {
        return this.stateTicks;
    }

    /** Holds him in {@code behavior} till {@link #release} (null: release now). */
    public void force(@Nullable KaijuBehavior behavior) {
        if (behavior != this.forced) {
            this.forced = behavior;
            this.stateTicks = 0;
        }
    }

    public void release() {
        force(null);
    }

    /** How quickly his aggression and curiosity rise from now on (1: as made). */
    public void rates(float aggression, float curiosity) {
        this.aggressionRate = Math.max(0.0F, aggression);
        this.curiosityRate = Math.max(0.0F, curiosity);
    }

    /** Puts him in {@code behavior} now, his meters to match, but not held there (an encounter moving him on). */
    public void nudge(KaijuBehavior behavior) {
        switch (behavior) {
            case AGGRESSIVE -> this.aggression = Math.max(this.aggression, this.profile.provoked + 5.0F);
            case ENRAGED -> this.aggression = Math.max(this.aggression, 90.0F);
            case CURIOUS -> {
                this.curiosity = Math.max(this.curiosity, 60.0F);
                this.awareness = Math.max(this.awareness, 40.0F);
                this.aggression = Math.min(this.aggression, this.profile.provoked - 10.0F);
            }
            case STALKING -> {
                this.interest = Math.max(this.interest, 70.0F);
                this.awareness = Math.max(this.awareness, 70.0F);
            }
            case RETREATING, CALM, DORMANT -> {
                this.aggression = Math.min(this.aggression, 10.0F);
                this.interest = Math.min(this.interest, 10.0F);
                this.territorial = Math.min(this.territorial, 10.0F);
                this.curiosity = Math.min(this.curiosity, 10.0F);
            }
            default -> {
            }
        }
        enter(behavior);
    }

    /** He's been hurt: angrier at once, and if that's enough, he hunts now (whatever he was about). */
    public void hurt(float share) {
        this.aggression = clamp(this.aggression + this.profile.hurtAnger * this.aggressionRate * (0.5F + Math.min(1.0F, share * 20.0F)));
        this.awareness = 100.0F;
        this.interest = clamp(this.interest + 30.0F);
        this.stillTicks = 0;
        if (this.forced == null && this.aggression >= this.profile.provoked && !this.state.hunts()) {
            enter(this.aggression >= 85.0F ? KaijuBehavior.ENRAGED : KaijuBehavior.AGGRESSIVE);
        }
    }

    /** His breath fired: it takes it out of him. */
    public void breathed() {
        this.exhaustion = clamp(this.exhaustion + 12.0F);
    }

    /**
     * A second passes ({@code seconds}: one, or more if he's been ticked less often): the meters move with what's round
     * him, and he changes what he's about if it's time. Returns the state he's just gone into, or null.
     */
    @Nullable
    public KaijuBehavior tick(Stimulus s, RandomSource random, int seconds) {
        this.stateTicks += 20 * seconds;
        for (int i = 0; i < seconds; i++) {
            meters(s);
        }
        if (this.forced != null) {
            return null;
        }
        if (this.stillTicks > 0) {
            this.stillTicks = Math.max(0, this.stillTicks - 20 * seconds);
        }
        KaijuBehavior wanted = wanted(s, random);
        if (wanted == this.state) {
            return null;
        }
        boolean escalation = wanted.hunts() && !this.state.hunts() && this.aggression >= this.profile.provoked + 15.0F;
        if (this.stateTicks < this.profile.minTicks && !escalation) {
            return null;
        }
        enter(wanted);
        return wanted;
    }

    private void meters(Stimulus s) {
        boolean near = s.playerDistance() >= 0.0;
        double d = near ? s.playerDistance() : 1000.0;
        // awareness: who's about, how near, whether he sees them
        if (near) {
            this.awareness = clamp(this.awareness + (float) (d < 48.0 ? 12.0 : d < 96.0 ? 6.0 : 2.0) * (s.seen() ? 1.0F : 0.4F));
        } else {
            this.awareness = clamp(this.awareness - 3.0F);
        }
        // curiosity: someone about who's done him no harm (and less so once he's angry)
        if (near && this.aggression < this.profile.provoked) {
            this.curiosity = clamp(this.curiosity + this.profile.curiosityGain * this.curiosityRate * (s.seen() ? 1.0F : 0.5F));
        } else {
            this.curiosity = clamp(this.curiosity - 1.5F);
        }
        // territorial: someone close
        if (near && d < 56.0) {
            this.territorial = clamp(this.territorial + this.profile.territorialGain);
        } else {
            this.territorial = clamp(this.territorial - 1.0F);
        }
        // aggression: fades, unless someone stays close in his territory
        if (this.territorial > 80.0F && near && d < 40.0) {
            this.aggression = clamp(this.aggression + (this.profile == Profile.MINUS_ONE ? 3.0F : 1.0F) * this.aggressionRate);
        } else {
            this.aggression = clamp(this.aggression - this.profile.calming);
        }
        // exhaustion: the hunt and his breath wear him out; rest, and it goes
        if (s.hunting() || s.breathing()) {
            this.exhaustion = clamp(this.exhaustion + (s.breathing() ? 1.5F : 0.6F));
        } else {
            this.exhaustion = clamp(this.exhaustion - 1.2F);
        }
        // interest in whoever it is: holds while he sees them
        if (near && s.seen()) {
            this.interest = clamp(this.interest + (d < 96.0 ? 4.0F : 2.0F));
        } else {
            this.interest = clamp(this.interest - 2.5F);
        }
    }

    /** What he'd be about now. */
    private KaijuBehavior wanted(Stimulus s, RandomSource random) {
        boolean near = s.playerDistance() >= 0.0;
        double d = near ? s.playerDistance() : 1000.0;
        boolean zero = this.profile == Profile.MINUS_ZERO;
        if (s.health() < 0.25F && this.exhaustion > 50.0F || this.exhaustion >= 95.0F && this.aggression < 60.0F) {
            return KaijuBehavior.RETREATING;
        }
        if (this.exhaustion >= 80.0F && this.aggression < 85.0F) {
            return KaijuBehavior.EXHAUSTED;
        }
        if (this.aggression >= 85.0F) {
            return KaijuBehavior.ENRAGED;
        }
        if (this.aggression >= this.profile.provoked) {
            return KaijuBehavior.AGGRESSIVE;
        }
        if (this.territorial >= 60.0F && near && d < 56.0) {
            // Minus Zero stares them down (his display, under water); Minus One roars his claim, and goes for them
            return zero ? KaijuBehavior.INTIMIDATING : KaijuBehavior.TERRITORIAL;
        }
        if (this.interest >= 50.0F && this.awareness >= 50.0F) {
            return zero ? KaijuBehavior.STALKING : this.aggression >= 25.0F ? KaijuBehavior.AGGRESSIVE : KaijuBehavior.CURIOUS;
        }
        if (this.curiosity >= 40.0F && this.awareness >= 30.0F) {
            return KaijuBehavior.CURIOUS;
        }
        if (this.awareness >= 30.0F) {
            return KaijuBehavior.ALERT;
        }
        if (zero && (this.stillTicks > 0 || this.state == KaijuBehavior.CALM && random.nextFloat() < this.profile.stillness * 0.1F)) {
            if (this.stillTicks <= 0) {
                this.stillTicks = 400 + random.nextInt(800);
            }
            return KaijuBehavior.DORMANT;
        }
        return KaijuBehavior.CALM;
    }

    private void enter(KaijuBehavior behavior) {
        this.state = behavior;
        this.stateTicks = 0;
        if (behavior != KaijuBehavior.DORMANT) {
            this.stillTicks = 0;
        }
    }

    /**
     * Whether he roars now to tell what he's about (going into {@code behavior}), at game time {@code now}: not more
     * often than his profile has it (Minus One's more vocal).
     */
    public boolean roarFor(KaijuBehavior behavior, long now) {
        boolean says = behavior == KaijuBehavior.TERRITORIAL || behavior == KaijuBehavior.INTIMIDATING || behavior == KaijuBehavior.ENRAGED
                || behavior == KaijuBehavior.AGGRESSIVE && this.profile == Profile.MINUS_ONE;
        if (!says || now - this.lastRoar < this.profile.roarEvery) {
            return false;
        }
        this.lastRoar = now;
        return true;
    }

    private static float clamp(float v) {
        return Mth.clamp(v, 0.0F, 100.0F);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Profile", this.profile.name());
        tag.putString("State", this.state.name());
        tag.putInt("StateTicks", this.stateTicks);
        if (this.forced != null) {
            tag.putString("Forced", this.forced.name());
        }
        tag.putFloat("Aggression", this.aggression);
        tag.putFloat("Curiosity", this.curiosity);
        tag.putFloat("Awareness", this.awareness);
        tag.putFloat("Territorial", this.territorial);
        tag.putFloat("Exhaustion", this.exhaustion);
        tag.putFloat("Interest", this.interest);
        tag.putInt("Still", this.stillTicks);
        return tag;
    }

    public static KaijuPersonality load(CompoundTag tag, Profile fallback) {
        Profile profile = fallback;
        try {
            profile = Profile.valueOf(tag.getString("Profile"));
        } catch (IllegalArgumentException ignored) {
        }
        KaijuPersonality p = new KaijuPersonality(profile);
        try {
            p.state = KaijuBehavior.valueOf(tag.getString("State"));
        } catch (IllegalArgumentException ignored) {
        }
        p.stateTicks = tag.getInt("StateTicks");
        if (tag.contains("Forced")) {
            try {
                p.forced = KaijuBehavior.valueOf(tag.getString("Forced"));
            } catch (IllegalArgumentException ignored) {
            }
        }
        p.aggression = tag.getFloat("Aggression");
        p.curiosity = tag.getFloat("Curiosity");
        p.awareness = tag.getFloat("Awareness");
        p.territorial = tag.getFloat("Territorial");
        p.exhaustion = tag.getFloat("Exhaustion");
        p.interest = tag.getFloat("Interest");
        p.stillTicks = tag.getInt("Still");
        return p;
    }

    /** For /godzilla debug behavior. */
    public String describe() {
        return String.format("%s%s (%ds) aggression %.0f curiosity %.0f awareness %.0f territorial %.0f exhaustion %.0f interest %.0f",
                state().id(), this.forced != null ? " [set]" : "", this.stateTicks / 20, this.aggression, this.curiosity, this.awareness,
                this.territorial, this.exhaustion, this.interest);
    }
}
