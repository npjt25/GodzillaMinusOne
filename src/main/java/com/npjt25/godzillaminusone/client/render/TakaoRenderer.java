package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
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
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.Map;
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
        super.render(ship, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    protected void applyRotations(TakaoEntity ship, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        TakaoPose pose = ship.pose(partialTick);
        Vec3 off = pose.pos().subtract(ship.getPosition(partialTick));
        poseStack.translate(off.x, off.y, off.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - pose.yaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) pose.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) -pose.roll()));
    }

    /** Lit up by her own guns, and blackened where she's burnt. */
    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        String name = bone.getName();
        int turret = name.startsWith("mount") || name.startsWith("guns") || name.startsWith("base") ? name.charAt(name.length() - 1) - '0' : -1;
        boolean ours = turret >= 0 && turret < TakaoShape.TURRETS;
        float lit = ours ? Math.max(this.flash[turret], this.glare * 0.55F) : this.glare * 0.7F;
        if (lit > 0.0F) {
            packedLight = LightTexture.pack(Math.max(LightTexture.block(packedLight), Math.round(15.0F * lit)), LightTexture.sky(packedLight));
        }
        float shade = ours && this.dead[turret] ? this.scorched * 0.3F : this.scorched;
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red * shade, green * shade, blue * shade, alpha);
    }
}
