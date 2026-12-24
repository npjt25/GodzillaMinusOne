package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoFate;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The Takao: the owner's V2.1 model exactly as supplied (geo/entity/takao.geo.json), with what moves on her moved here by
 * what she's doing: five gun houses turning about their own middles, ten barrels rising and falling about their
 * trunnions and thrown back along themselves as they fire. She lies as {@link TakaoPose} has her, pitching, rolling,
 * listing and going down, as everything placed on her does.
 */
public class TakaoRenderer extends GeoEntityRenderer<TakaoEntity> {
    /** How far her barrels are thrown back (blocks). */
    private static final float RECOIL = 0.95F;
    /** Her smallest fittings aren't drawn from further off than this (blocks): there's nothing of them to see. */
    private static final double FITTINGS_WITHIN = 280.0;
    /** What's blown off her as an atomic breath tears her apart: from when (a share of it all). */
    private static final Map<String, Float> BLOWN_OFF = Map.of("standing_rigging", 0.312F, "boats", 0.225F, "bridge_outfit", 0.312F,
            "deck_fittings", 0.33F, "foremast_foundation", 0.33F, "tower", 0.37F, "mount1", 0.312F, "mount4", 0.33F, "funnels", 0.49F);

    // ------------------------------------------------------------------ her battle with Godzilla Minus One (entity.TakaoEncounterController)

    /** Her tower's top smashed off as he comes down on her, and the rest of it driven down into her by his fist: from when (script ticks), from how high up (blocks), and how long that takes. */
    static final double TOP_GOES = 790.0;
    static final double BRIDGE_GOES = 1031.0;
    private static final float TOP_CUT = 26.5F;
    private static final float BRIDGE_CUT = 13.0F;
    private static final double TOP_TICKS = 26.0;
    private static final double BRIDGE_TICKS = 30.0;
    /** About where along her his fist comes down (blocks forward of her middle). */
    private static final float BRIDGE_FORWARD = 13.0F;
    private static final Set<String> TOWER = Set.of("tower", "bridge_outfit", "foremast_foundation");
    /** Broken up by his breath: from when; and where along her she breaks (blocks forward of her middle, from her stern). */
    static final double BLOWN_UP = 1450.0;
    private static final float[] BREAKS = {-103.0F, -72.0F, -44.0F, -20.0F, 2.0F, 24.0F, 50.0F, 76.0F, 103.0F};
    /** How deep a piece of her has gone when there's no more of it to see. */
    private static final double SUNK = -46.0;

    /** This frame: her battle's script tick (NaN: she's in none), and which side of her he's on; and which piece of her is being drawn (-1: all of her). */
    private double battle = Double.NaN;
    private int side = 1;
    private int piece = -1;
    /** Each of her cubes' middle: how high up, and how far forward (blocks). */
    private final Map<GeoCube, float[]> middles = new IdentityHashMap<>();

    /** A piece of her {@code seconds} after she's blown up: {up, forward (blocks), pitch (bow up), roll (degrees)}; null: gone. */
    private static double @org.jetbrains.annotations.Nullable [] flung(int piece, double seconds) {
        double middle = (BREAKS[piece] + BREAKS[piece + 1]) * 0.5;
        double off = middle - BRIDGE_FORWARD;
        double far = Math.abs(off);
        double way = Math.signum(off);
        double t = Math.max(0.0, seconds - far / 160.0);
        // (thrown up, the nearer the harder; falling back; and then sinking)
        boolean end = far > 70.0;
        double up = far < 14.0 ? 27.0 : far < 40.0 ? 18.0 : far < 70.0 ? 9.0 : 3.5;
        double falls = end ? 3.4 : 17.0;
        double back = 2.0 * up / falls;
        double y = t < back ? up * t - falls * t * t * 0.5 : -(t - back) * (end ? 7.5 : 11.0) - up * (1.0 - Math.exp(-(t - back)));
        if (y < SUNK || far < 14.0 && t > 1.5) {
            return null;
        }
        double turn = 1.0 - Math.exp(-t * (end ? 0.35 : 0.8));
        // (her bow and her stern rear up out of the water and slide under; what's between is tumbled, its inner end uppermost)
        double pitch = end ? way * 74.0 * turn : -way * (far < 40.0 ? 110.0 : 62.0) * turn;
        double roll = (piece * 37 % 5 - 2) * (end ? 9.0 : 26.0) * turn;
        return new double[] {y, way * (far < 14.0 ? 0.0 : 9.0) * (1.0 - Math.exp(-t * 0.7)), pitch, roll};
    }

    /** How far through falling what's over {@code cut} is, 0 (standing) to 1 (gone). */
    private double fallen(double from, double ticks) {
        return Mth.clamp((this.battle - from) / ticks, 0.0, 1.0);
    }

    private static float[] middle(GeoCube cube) {
        double y = 0.0;
        double z = 0.0;
        int n = 0;
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            for (GeoVertex vertex : quad.vertices()) {
                y += vertex.position().y();
                z += vertex.position().z();
                n++;
            }
        }
        return n == 0 ? new float[] {0.0F, 0.0F} : new float[] {(float) (y / n), (float) (-z / n)};
    }

    /** One of her bones' cubes as her battle's left them: those of the piece being drawn, her tower's falling or gone. */
    private void renderBattered(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                float red, float green, float blue, float alpha) {
        String name = bone.getName();
        if (bone.isHidden() || "standing_rigging".equals(name) && this.battle >= TOP_GOES) {
            return;             // (it hung from the top of her tower)
        }
        int turret = turretOf(name);
        double top = fallen(TOP_GOES, TOP_TICKS);
        double bridge = fallen(BRIDGE_GOES, BRIDGE_TICKS);
        boolean tower = TOWER.contains(name);
        for (GeoCube cube : bone.getCubes()) {
            float[] at = this.middles.computeIfAbsent(cube, TakaoRenderer::middle);
            if (this.piece >= 0) {
                float forward = turret >= 0 ? (float) TakaoShape.TURRET_FORWARD[turret] : at[1];
                if (forward < BREAKS[this.piece] || forward >= BREAKS[this.piece + 1]) {
                    continue;
                }
            }
            boolean topmost = tower && at[0] > TOP_CUT;
            boolean falling = topmost && top > 0.0 || tower && at[0] > BRIDGE_CUT && bridge > 0.0;
            if (topmost && top >= 1.0 || falling && bridge >= 1.0) {
                continue;
            }
            poseStack.pushPose();       // (a turned cube leaves its turn behind it otherwise, and all after it are turned as well)
            if (!falling) {
                renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                poseStack.popPose();
                continue;
            }
            if (topmost) {
                // (toppling away from him, over her far side)
                double k = top * top;
                poseStack.translate(this.side * -14.0 * k, -7.0 * k, 0.0);
                turnAbout(poseStack, TOP_CUT, (float) (this.side * 82.0 * k), (float) (18.0 * k));
            } else {
                // (driven down into her, leaning towards where his fist went in)
                double k = bridge * (2.0 - bridge);
                poseStack.translate(0.0, -14.5 * k, 0.0);
                turnAbout(poseStack, BRIDGE_CUT, (float) (this.side * -24.0 * k), (float) (-14.0 * k));
            }
            renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            poseStack.popPose();
        }
    }

    private static void turnAbout(PoseStack poseStack, float up, float roll, float pitch) {
        poseStack.translate(0.0F, up, -BRIDGE_FORWARD);
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.translate(0.0F, -up, BRIDGE_FORWARD);
    }

    private static int turretOf(String name) {
        int turret = name.startsWith("mount") || name.startsWith("guns") || name.startsWith("base") ? name.charAt(name.length() - 1) - '0' : -1;
        return turret < TakaoShape.TURRETS ? turret : -1;
    }

    /** This frame: how bright each turret's own flash is on it, and on the rest of her (0 to 1), and which turrets are burnt out. */
    private final float[] flash = new float[TakaoShape.TURRETS];
    private final boolean[] dead = new boolean[TakaoShape.TURRETS];
    private float glare;
    private float scorched;

    public TakaoRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<TakaoEntity>(GodzillaMinusOne.id("takao")) {
            @Override
            public void setCustomAnimations(TakaoEntity ship, long instanceId, AnimationState<TakaoEntity> state) {
                super.setCustomAnimations(ship, instanceId, state);
                pose(ship, state.getPartialTick(), (name, to) -> getBone(name).ifPresent(b -> to.accept((GeoBone) b)));
            }
        });
        this.shadowRadius = 0.0F;
    }

    private interface Bones {
        void with(String name, Consumer<GeoBone> to);
    }

    private static void pose(TakaoEntity ship, float partialTick, Bones bones) {
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            float yaw = ship.getTurretYaw(i, partialTick) * Mth.DEG_TO_RAD;
            float pitch = ship.getTurretPitch(i, partialTick) * Mth.DEG_TO_RAD;
            float back = recoil(ship.getShotAge(i, partialTick)) * RECOIL * 16.0F;
            boolean dead = ship.getTurretHealth(i) <= 0.0;
            float lean = dead ? (i % 2 == 0 ? 2.2F : -2.2F) * Mth.DEG_TO_RAD : 0.0F;       // (knocked off its ring)
            bones.with("mount" + i, b -> {
                b.setRotY(-yaw);
                b.setRotZ(lean);
            });
            bones.with("guns" + i, b -> {
                b.setRotX(pitch);
                b.setPosY(-back * Mth.sin(pitch));
                b.setPosZ(back * Mth.cos(pitch));
            });
        }
        boolean torn = ship.getFate() == TakaoFate.ATOMIC;
        float share = ship.getFateShare(partialTick);
        BLOWN_OFF.forEach((name, from) -> bones.with(name, b -> b.setHidden(torn && share >= from)));
        Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (!torn && ship.pose().pos().distanceToSqr(eye) > FITTINGS_WITHIN * FITTINGS_WITHIN) {
            bones.with("deck_fittings", b -> b.setHidden(true));
        }
    }

    /** How far back its barrels are, {@code age} ticks after firing (0 to 1): thrown back in a tenth of a second, held, and run out again by a second and a half. */
    public static float recoil(float age) {
        if (age < 0.0F || age >= 30.0F) {
            return 0.0F;
        }
        if (age < 2.0F) {
            return Mth.sin(age / 2.0F * Mth.HALF_PI);
        }
        if (age < 5.0F) {
            return 1.0F;
        }
        float t = (age - 5.0F) / 25.0F;
        return 1.0F - t * t * (3.0F - 2.0F * t);
    }

    @Override
    public void render(TakaoEntity ship, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        ship.drawn = true;
        this.glare = 0.0F;
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            this.flash[i] = Mth.clamp(1.0F - ship.getShotAge(i, partialTick) / 6.0F, 0.0F, 1.0F);
            this.glare = Math.max(this.glare, this.flash[i]);
            this.dead[i] = ship.getTurretHealth(i) <= 0.0;
        }
        this.scorched = 1.0F - 0.38F * Mth.clamp((0.75F - ship.getHullIntegrity()) / 0.75F, 0.0F, 1.0F);
        if (ship.getFate() == TakaoFate.ATOMIC) {
            this.scorched = Mth.clamp(this.scorched - ship.getFateShare(partialTick) * 2.0F, 0.3F, 1.0F);
        }
        TakaoBattle battle = ship.battle();
        this.battle = battle == null ? Double.NaN : battle.n(ship.level(), partialTick);
        this.side = battle == null ? 1 : battle.plan().side;
        if (battle != null && this.battle >= BLOWN_UP) {
            // in pieces, each going its own way
            double seconds = (battle.plan().actual(this.battle) - battle.plan().actual(BLOWN_UP)) / 20.0;
            this.scorched = 0.3F;
            for (int i = 0; i < BREAKS.length - 1; i++) {
                this.flung = flung(i, seconds);
                if (this.flung != null) {
                    this.piece = i;
                    super.render(ship, entityYaw, partialTick, poseStack, bufferSource, packedLight);
                }
            }
            this.piece = -1;
            this.flung = null;
        } else {
            super.render(ship, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
        this.battle = Double.NaN;
    }

    private double @org.jetbrains.annotations.Nullable [] flung;

    @Override
    protected void applyRotations(TakaoEntity ship, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        TakaoPose pose = ship.pose(partialTick);
        Vec3 off = pose.pos().subtract(ship.getPosition(partialTick));
        poseStack.translate(off.x, off.y, off.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - pose.yaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) pose.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) -pose.roll()));
        if (this.piece >= 0 && this.flung != null) {
            float middle = (BREAKS[this.piece] + BREAKS[this.piece + 1]) * 0.5F;
            poseStack.translate(0.0, this.flung[0], -this.flung[1] - middle);
            poseStack.mulPose(Axis.XP.rotationDegrees((float) this.flung[2]));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) this.flung[3]));
            poseStack.translate(0.0, 0.0, middle);
        }
    }

    /** Lit up by her own guns, and blackened where she's burnt. */
    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        String name = bone.getName();
        int turret = turretOf(name);
        boolean ours = turret >= 0;
        float lit = ours ? Math.max(this.flash[turret], this.glare * 0.55F) : this.glare * 0.7F;
        if (lit > 0.0F) {
            packedLight = LightTexture.pack(Math.max(LightTexture.block(packedLight), Math.round(15.0F * lit)), LightTexture.sky(packedLight));
        }
        float shade = ours && this.dead[turret] ? this.scorched * 0.3F : this.scorched;
        if (this.battle >= TOP_GOES) {
            renderBattered(poseStack, bone, buffer, packedLight, packedOverlay, red * shade, green * shade, blue * shade, alpha);
            return;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red * shade, green * shade, blue * shade, alpha);
    }
}
