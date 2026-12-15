package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.FlightRhythm;
import com.npjt25.godzillaminusone.entity.FlightRhythm.Clip;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Ghidorah's and King Ghidorah's wings flying (entity.FlightRhythm): flying on steadily, a run of 2 to 4 beats and then a
 * long glide, over and over; banking into turns as they glide; climbing, gliding down, diving, hanging in the air and
 * coming in to land each their own; none of it flicking from one to another.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class FlightGameTests {
    private static final String FLOOR = "test_floor";
    // (flying on: about how fast each goes, blocks a tick)
    private static final double CRUISE = 1.3;

    private static void check(boolean ok, String why) {
        if (!ok) {
            throw new IllegalStateException(why);
        }
    }

    /** Flying straight on for a while: beats then glides, the runs and glides each as long as they should be. */
    private static void cruise(int beatTicks, int transition, long seed) {
        FlightRhythm r = new FlightRhythm(beatTicks, transition, seed);
        Clip last = null;
        int run = 0;
        int flapping = 0;
        int gliding = 0;
        int runs = 0;
        int glides = 0;
        boolean first = true;
        for (int t = 0; t < 6000; t++) {
            Clip c = r.tick(0.0, CRUISE, 0.0F, false);
            check(c == Clip.FLAP || c == Clip.GLIDE, "flying straight on it should only beat or glide, not " + c);
            if (t == 0) {
                check(c == Clip.FLAP, "it should set off beating its wings");
            }
            if (c == last) {
                run++;
            } else {
                if (first) {
                    // (its first run: from the tick it took off, one short of the rest)
                    first = last == null;
                } else if (last == Clip.FLAP) {
                    int beats = (run - transition) / beatTicks;
                    check((run - transition) % beatTicks == 0, "a run of beats should end at the end of a beat (" + run + " ticks)");
                    check(beats >= FlightRhythm.MIN_BEATS && beats <= FlightRhythm.MAX_BEATS, "a run of " + beats + " beats");
                    runs++;
                    flapping += run;
                } else if (last == Clip.GLIDE) {
                    check(run >= FlightRhythm.MIN_GLIDE && run <= FlightRhythm.MAX_GLIDE + 1, "a glide " + run + " ticks long");
                    glides++;
                    gliding += run;
                }
                last = c;
                run = 1;
            }
        }
        check(runs >= 10 && glides >= 10, "it should go from beats to glides and back over and over (" + runs + " runs, " + glides + " glides)");
        check(gliding > flapping / 2, "it should glide a good part of the time (" + gliding + " ticks gliding, " + flapping + " beating)");
    }

    /** Some ticks of the same movement: the clip it plays at the end. */
    private static Clip fly(FlightRhythm r, int ticks, double climb, double speed, float turnLeft, boolean landing) {
        Clip c = r.clip();
        for (int i = 0; i < ticks; i++) {
            c = r.tick(climb, speed, turnLeft, landing);
        }
        return c;
    }

    /** Gets one gliding (straight on until it is). */
    private static FlightRhythm gliding(int beatTicks) {
        FlightRhythm r = new FlightRhythm(beatTicks, 10, 7L);
        for (int i = 0; i < 2000 && r.clip() != Clip.GLIDE; i++) {
            r.tick(0.0, CRUISE, 0.0F, false);
        }
        check(r.clip() == Clip.GLIDE, "it should have come to a glide flying on");
        return r;
    }

    @GameTest(template = FLOOR, batch = "gmo_flight_rhythm", timeoutTicks = 20)
    public static void flyingonbeatsthenglides(GameTestHelper helper) {
        cruise(GhidorahEntity.FLAP_TICKS, GhidorahEntity.FLIGHT_TRANSITION, 1L);
        cruise(GhidorahEntity.FLAP_TICKS, GhidorahEntity.FLIGHT_TRANSITION, 99L);
        cruise(KingGhidorahEntity.FLAP_TICKS, KingGhidorahEntity.FLIGHT_TRANSITION, 2L);
        cruise(KingGhidorahEntity.FLAP_TICKS, KingGhidorahEntity.FLIGHT_TRANSITION, -5L);
        // (two of them flying side by side shouldn't beat in step)
        FlightRhythm a = new FlightRhythm(GhidorahEntity.FLAP_TICKS, GhidorahEntity.FLIGHT_TRANSITION, 11L);
        FlightRhythm b = new FlightRhythm(GhidorahEntity.FLAP_TICKS, GhidorahEntity.FLIGHT_TRANSITION, 12345L);
        int same = 0;
        for (int t = 0; t < 3000; t++) {
            if (a.tick(0.0, CRUISE, 0.0F, false) == b.tick(0.0, CRUISE, 0.0F, false)) {
                same++;
            }
        }
        check(same < 2950, "two flying side by side shouldn't beat and glide in step");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_flight_rhythm", timeoutTicks = 20)
    public static void itbanksintoturnsasitglides(GameTestHelper helper) {
        FlightRhythm r = gliding(GhidorahEntity.FLAP_TICKS);
        check(fly(r, 12, 0.0, CRUISE, 3.0F, false) == Clip.BANK_LEFT, "turning left as it glides it should bank left");
        check(fly(r, 6, 0.0, CRUISE, 1.0F, false) == Clip.BANK_LEFT, "easing the turn it should stay banked (not flick level and back)");
        check(fly(r, 12, 0.0, CRUISE, 0.0F, false) == Clip.GLIDE, "straightening up it should level out");
        check(fly(r, 12, 0.0, CRUISE, -3.0F, false) == Clip.BANK_RIGHT, "turning right as it glides it should bank right");
        check(FlightRhythm.bankFor(3.0F) > 10.0F && FlightRhythm.bankFor(-3.0F) < -10.0F, "a sharp turn should roll it 10 degrees or more");
        check(FlightRhythm.bankFor(100.0F) == 35.0F && FlightRhythm.bankFor(-100.0F) == -35.0F, "it should never roll more than 35 degrees");
        check(FlightRhythm.bankFor(0.0F) == 0.0F, "flying straight it shouldn't roll");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_flight_rhythm", timeoutTicks = 20)
    public static void climbingdivinghoveringlanding(GameTestHelper helper) {
        FlightRhythm r = gliding(KingGhidorahEntity.FLAP_TICKS);
        check(fly(r, 8, 0.8, CRUISE, 0.0F, false) == Clip.ASCEND, "climbing it should beat hard (fly_ascend)");
        check(fly(r, 3, -2.0, CRUISE, 0.0F, false) == Clip.ASCEND, "it should hold a climb a moment before diving (no flicking)");
        check(fly(r, 20, -2.0, CRUISE, 0.0F, false) == Clip.DIVE, "dropping fast it should dive, wings folded");
        check(fly(r, 14, -0.6, CRUISE, 0.0F, false) == Clip.DESCEND, "coming down gently it should glide down");
        check(fly(r, 20, 0.0, 0.0, 0.0F, false) == Clip.HOVER, "hanging in the air it should beat to hold itself up");
        check(fly(r, 20, -0.5, 0.05, 0.0F, false) == Clip.LAND, "dropping slowly straight down it should brake, coming in to land");
        // a climb easing off a little holds (not flicked between climbing and beating on, its stroke started over each
        // time), and levelling off it beats on
        FlightRhythm c = gliding(KingGhidorahEntity.FLAP_TICKS);
        check(fly(c, 12, 0.4, CRUISE, 0.0F, false) == Clip.ASCEND, "climbing it should beat hard (fly_ascend)");
        for (int i = 0; i < 40; i++) {
            check(c.tick(i % 2 == 0 ? 0.32 : 0.2, CRUISE, 0.0F, false) == Clip.ASCEND,
                    "climbing on about as steeply it should hold its climb (tick " + i + ": " + c.clip() + ")");
        }
        Clip level = fly(c, 30, 0.0, CRUISE, 0.0F, false);
        check(level == Clip.FLAP, "levelling off it should beat on (" + level + ")");
        FlightRhythm s = gliding(GhidorahEntity.FLAP_TICKS);
        check(s.tick(0.0, CRUISE, 0.0F, true) == Clip.LAND, "coming in to land it should brake at once");
        Clip back = fly(s, 30, 0.0, CRUISE, 0.0F, false);
        check(back == Clip.FLAP, "flying on again after it should beat its wings (" + back + ")");
        s.reset();
        check(s.clip() == Clip.FLAP && s.clipTicks() == 0, "on the ground again its next flight should start with beats");
        helper.succeed();
    }
}
