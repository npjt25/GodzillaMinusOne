package com.npjt25.godzillaminusone.entity;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Where a Godzilla really is, for a heavy shell to hit: his body, neck, tail, head and open mouth, as he stands, charges his
 * breath or swims (not the box the game goes by, which his head's well out in front of). Worked out from where he is and
 * which way he faces, on the server: no animation's looked at.
 */
public final class KaijuBody {
    public enum Region {
        BODY, HEAD, MOUTH
    }

    /** Where a shell's flight meets him. */
    public record Hit(Region region, Vec3 at) {
    }

    /** Everything within {@code radius} of the line from {@code a} to {@code b}. */
    private record Piece(Region region, Vec3 a, Vec3 b, double radius) {
        boolean has(Vec3 p) {
            return GodzillaEntity.distanceSqrToSegment(p, this.a, this.b) <= this.radius * this.radius;
        }
    }

    private static final double STEP = 0.4;

    private static List<Piece> pieces(GodzillaEntity g) {
        double s = g.bodyScale();
        Vec3 head = g.headPosition();
        Vec3 mouth = g.mouthPosition();
        Piece skull = new Piece(Region.HEAD, head, head.lerp(mouth, 0.6), 4.0 * s);
        if (g.isSeaBreathing()) {
            // (as his breath at the surface has him, up out of it)
            Vec3 hips = g.seaPoint("hips");
            Vec3 chest = g.seaPoint("chest");
            return List.of(skull, new Piece(Region.BODY, hips, chest, 6.0 * s), new Piece(Region.BODY, chest, head, 3.6 * s),
                    new Piece(Region.BODY, hips, g.seaPoint("tail_2"), 2.6 * s));
        }
        if (g.isSwimmingAtSurface() && !g.isReared()) {
            double up = GodzillaEntity.SWIM_SINK;
            return List.of(skull,
                    new Piece(Region.BODY, g.locator(0.0, up - 5.0, -15.0), g.locator(0.0, up - 4.0, 15.0), 5.0 * s),
                    // (his plates, out of the water along his back)
                    new Piece(Region.BODY, g.locator(0.0, up + 2.0, -8.0), g.locator(0.0, up + 2.5, 8.0), 2.4 * s));
        }
        return List.of(skull,
                new Piece(Region.BODY, g.locator(0.0, 5.0, 0.0), g.locator(0.0, 25.0, 1.0), 6.0 * s),
                new Piece(Region.BODY, g.locator(0.0, 26.0, 3.0), head, 3.6 * s),
                new Piece(Region.BODY, g.locator(0.0, 9.0, -6.0), g.locator(0.0, 3.0, -30.0), 2.6 * s));
    }

    /** Where something going from {@code from} to {@code to} first meets him (starting inside him: there and then); null, it doesn't. */
    @Nullable
    public static Hit clip(GodzillaEntity g, Vec3 from, Vec3 to) {
        double reach = 60.0 * g.bodyScale();
        if (GodzillaEntity.distanceSqrToSegment(g.position().add(0.0, 20.0 * g.bodyScale(), 0.0), from, to) > reach * reach) {
            return null;
        }
        List<Piece> pieces = pieces(g);
        Vec3 way = to.subtract(from);
        double length = way.length();
        Vec3 dir = length > 1.0E-6 ? way.scale(1.0 / length) : Vec3.ZERO;
        for (double d = 0.0; ; d = Math.min(length, d + STEP)) {
            Vec3 p = from.add(dir.scale(d));
            for (Piece piece : pieces) {
                if (piece.has(p)) {
                    // (into his open mouth, if that's where it's going: a shell isn't stopped by the air in front of his snout)
                    Vec3 mouth = g.mouthPosition();
                    double in = 2.6 * g.bodyScale();
                    if (g.isMouthOpen() && GodzillaEntity.distanceSqrToSegment(mouth, p, p.add(dir.scale(4.0 * g.bodyScale()))) <= in * in) {
                        return new Hit(Region.MOUTH, p);
                    }
                    return new Hit(piece.region, p);
                }
            }
            if (d >= length) {
                return null;
            }
        }
    }

    /**
     * What's worth aiming at on him, the best first: his open mouth, his head, his chest, the middle of him; only what's
     * out of the water ({@code surface}: its height where he is; NaN: he's not in any).
     */
    public static List<Vec3> aims(GodzillaEntity g, double surface) {
        List<Vec3> out = new java.util.ArrayList<>();
        if (g.isMouthOpen()) {
            out.add(g.mouthPosition());
        }
        out.add(g.headPosition());
        if (g.isSwimmingAtSurface() && !g.isReared()) {
            out.add(g.locator(0.0, GodzillaEntity.SWIM_SINK + 3.0, 0.0));
        } else {
            out.add(g.locator(0.0, 25.0, 4.0));
            out.add(g.locator(0.0, 16.0, 0.0));
        }
        if (!Double.isNaN(surface)) {
            out.replaceAll(p -> p.y < surface + 1.0 && p.y > surface - 2.5 * g.bodyScale() ? new Vec3(p.x, surface + 1.0, p.z) : p);
            out.removeIf(p -> p.y < surface + 0.5);
        }
        return out;
    }

    private KaijuBody() {
    }
}
