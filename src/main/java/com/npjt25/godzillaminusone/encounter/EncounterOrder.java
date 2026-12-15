package com.npjt25.godzillaminusone.encounter;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Where an encounter (or his personality) has a Godzilla go and what to do there (GodzillaEntity's EncounterGoal):
 * <ul>
 *   <li>{@link Kind#GO_TO}: walk (or swim) to {@code pos};</li>
 *   <li>{@link Kind#OBSERVE}: keep about {@code radius} from {@code player}, facing them, watching;</li>
 *   <li>{@link Kind#CIRCLE}: circle {@code player} at {@code radius}, {@code dir} 1 clockwise, -1 the other way;</li>
 *   <li>{@link Kind#STALK}: keep about {@code radius} behind {@code player} as they go;</li>
 *   <li>{@link Kind#WITHDRAW}: head off to {@code pos} (the sea) and away;</li>
 *   <li>{@link Kind#HOLD}: stay where he is (facing {@code player}, if there's one).</li>
 * </ul>
 * {@code submerged}: keep under the water while swimming (his back and plates out of sight). {@code speed}: how fast
 * (1: his own pace).
 */
public record EncounterOrder(Kind kind, @Nullable Vec3 pos, @Nullable UUID player, double radius, int dir, double speed, boolean submerged) {
    public enum Kind {
        GO_TO, OBSERVE, CIRCLE, STALK, WITHDRAW, HOLD
    }

    public static EncounterOrder goTo(Vec3 pos, double speed, boolean submerged) {
        return new EncounterOrder(Kind.GO_TO, pos, null, 0.0, 1, speed, submerged);
    }

    public static EncounterOrder observe(UUID player, double radius, boolean submerged) {
        return new EncounterOrder(Kind.OBSERVE, null, player, radius, 1, 0.6, submerged);
    }

    public static EncounterOrder circle(UUID player, double radius, int dir, boolean submerged) {
        return new EncounterOrder(Kind.CIRCLE, null, player, radius, dir, 0.7, submerged);
    }

    public static EncounterOrder stalk(UUID player, double radius, boolean submerged) {
        return new EncounterOrder(Kind.STALK, null, player, radius, 1, 0.75, submerged);
    }

    public static EncounterOrder withdraw(Vec3 pos) {
        return new EncounterOrder(Kind.WITHDRAW, pos, null, 0.0, 1, 0.9, true);
    }

    public static EncounterOrder hold(@Nullable UUID player, boolean submerged) {
        return new EncounterOrder(Kind.HOLD, null, player, 0.0, 1, 0.0, submerged);
    }
}
