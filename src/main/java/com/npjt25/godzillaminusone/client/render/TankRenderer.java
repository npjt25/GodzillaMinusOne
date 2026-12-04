package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The tank: MCSP's T-90A (tools/make_tank.py: its model as it is, its texture repainted greyish white), drawn at its
 * real size. The turret turns to where it's aiming, the gun tilts (and kicks back when it fires), the wheels turn as it
 * goes and the tracks run round them, each side as far as it has gone (turning, one side forwards and the other back).
 * The model's track links all sit in one place in the file; here they're laid round the wheels ({@link #belt}, the
 * same as tools/make_tank.py's belt()).
 */
public class TankRenderer extends GeoEntityRenderer<TankEntity> {
    /** Links a side (trackMovL0.., trackMovR0..). */
    private static final int LINKS = 60;
    /** (z, y) of every link's pivot in the model: on top of the rear sprocket. */
    private static final double LINK_REST_Z = 47.0;
    private static final double LINK_REST_Y = 19.5;
    /**
     * The wheels the tracks run round (z, y, radius to the middle of a link), front to back over the top: the idler,
     * the drive sprocket, the last road wheel, the first.
     */
    private static final double[][] WHEELS = {{-53.5, 15.5, 5.0}, {47.0, 13.5, 6.1}, {36.5, 7.5, 7.0}, {-38.5, 7.5, 7.0}};
    /** Each wheel's radius (wheelL0.., wheelR0..: 0 the idler at the front, 1 to 6 the road wheels, 7 the sprocket). */
    private static final double[] WHEEL_RADIUS = {4.5, 6.5, 6.5, 6.5, 6.5, 6.5, 6.5, 5.6};
    /** How far the gun kicks back when it fires (model units), and how long it takes to run out again (ticks). */
    private static final float RECOIL = 9.0F;
    private static final float RECOIL_TICKS = 8.0F;

    private static final Belt BELT = new Belt(WHEELS);

    public TankRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<TankEntity>(GodzillaMinusOne.id("tank")) {
            @Override
            public void setCustomAnimations(TankEntity tank, long instanceId, AnimationState<TankEntity> state) {
                super.setCustomAnimations(tank, instanceId, state);
                float partialTick = state.getPartialTick();
                float body = Mth.rotLerp(partialTick, tank.yBodyRotO, tank.yBodyRot);
                float turn = Mth.wrapDegrees(tank.getTurretYaw(partialTick) - body);
                getBone("turret").ifPresent(b -> b.setRotY(-turn * Mth.DEG_TO_RAD));
                getBone("barrel").ifPresent(b -> {
                    b.setRotX(tank.getGunPitch(partialTick) * Mth.DEG_TO_RAD);
                    float since = tank.sinceShot(partialTick);
                    b.setPosZ(since >= 0.0F && since < RECOIL_TICKS ? RECOIL * (1.0F - since / RECOIL_TICKS) : 0.0F);
                });
                for (int side = 0; side < 2; side++) {
                    boolean left = side == 0;
                    double run = tank.getTrackRun(left, partialTick);
                    String s = left ? "L" : "R";
                    for (int i = 0; i < LINKS; i++) {
                        double[] at = BELT.at(i * BELT.length / LINKS - run);
                        getBone("trackMov" + s + i).ifPresent(b -> {
                            b.setPosY((float) (at[1] - LINK_REST_Y));
                            b.setPosZ((float) (at[0] - LINK_REST_Z));
                            b.setRotX((float) -at[2]);
                        });
                    }
                }
                for (String name : new String[] {"wheelL", "wheelR"}) {
                    for (int i = 0; i < WHEEL_RADIUS.length; i++) {
                        double r = WHEEL_RADIUS[i];
                        getBone(name + i).ifPresent(b -> {
                            // (the model's x to its left is the render's -x: a pivot on the render's -x is its left side)
                            double run = tank.getTrackRun(b.getPivotX() < 0.0F, partialTick);
                            b.setRotX((float) (-run / r));
                        });
                    }
                }
            }
        });
        this.shadowRadius = 2.2F;
    }

    @Override
    protected float getDeathMaxRotation(TankEntity tank) {
        return 0.0F;    // (wrecked, it doesn't keel over like a mob)
    }

    /** Red as it's hurt; a wreck not (it's charred instead: see render). */
    @Override
    public int getPackedOverlay(TankEntity tank, float u, float partialTick) {
        boolean red = tank.hurtTime > 0 && !tank.isDeadOrDying();
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(red));
    }

    /** A wreck is drawn dark, burnt out. */
    @Override
    public void render(TankEntity tank, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        if (tank.isDeadOrDying()) {
            light = LightTexture.pack(Math.min(2, LightTexture.block(light)), Math.min(3, LightTexture.sky(light)));
        }
        super.render(tank, yaw, partialTick, poseStack, buffers, light);
    }

    /**
     * A belt round wheels (z, y, radius) taken in turn, round clockwise as seen from the tank's left (over the top
     * towards the back): straight runs where it leaves one wheel for the next, arcs round each wheel between.
     */
    static final class Belt {
        private final double[][] wheels;
        /** Per wheel: the angle of the belt's outward normal along the run from it to the next wheel. */
        private final double[] normals;
        private final double[] runLengths;
        private final double[] arcSweeps;
        final double length;

        Belt(double[][] wheels) {
            this.wheels = wheels;
            int n = wheels.length;
            this.normals = new double[n];
            for (int i = 0; i < n; i++) {
                double[] a = wheels[i];
                double[] b = wheels[(i + 1) % n];
                double dz = b[0] - a[0];
                double dy = b[1] - a[1];
                this.normals[i] = Math.atan2(dy, dz) + Math.acos((a[2] - b[2]) / Math.sqrt(dz * dz + dy * dy));
            }
            this.runLengths = new double[n];
            this.arcSweeps = new double[n];
            double total = 0.0;
            for (int i = 0; i < n; i++) {
                double[] a = wheels[i];
                double[] b = wheels[(i + 1) % n];
                double t = this.normals[i];
                double z0 = a[0] + a[2] * Math.cos(t);
                double y0 = a[1] + a[2] * Math.sin(t);
                double z1 = b[0] + b[2] * Math.cos(t);
                double y1 = b[1] + b[2] * Math.sin(t);
                this.runLengths[i] = Math.hypot(z1 - z0, y1 - y0);
                double sweep = (t - this.normals[(i + 1) % n]) % (2.0 * Math.PI);
                this.arcSweeps[i] = sweep < 0.0 ? sweep + 2.0 * Math.PI : sweep;
                total += this.runLengths[i] + b[2] * this.arcSweeps[i];
            }
            this.length = total;
        }

        /** {z, y, heading} at {@code d} along it (model units); heading: atan2(dy, dz) of the way it runs there. */
        double[] at(double d) {
            d %= this.length;
            if (d < 0.0) {
                d += this.length;
            }
            int n = this.wheels.length;
            for (int i = 0; i < n; i++) {
                double[] a = this.wheels[i];
                double[] b = this.wheels[(i + 1) % n];
                double t = this.normals[i];
                if (d <= this.runLengths[i]) {
                    double z0 = a[0] + a[2] * Math.cos(t);
                    double y0 = a[1] + a[2] * Math.sin(t);
                    double z1 = b[0] + b[2] * Math.cos(t);
                    double y1 = b[1] + b[2] * Math.sin(t);
                    double k = d / this.runLengths[i];
                    return new double[] {z0 + (z1 - z0) * k, y0 + (y1 - y0) * k, Math.atan2(y1 - y0, z1 - z0)};
                }
                d -= this.runLengths[i];
                double arc = b[2] * this.arcSweeps[i];
                if (d <= arc) {
                    double angle = t - d / b[2];
                    return new double[] {b[0] + b[2] * Math.cos(angle), b[1] + b[2] * Math.sin(angle), angle - Math.PI / 2.0};
                }
                d -= arc;
            }
            double[] a = this.wheels[0];
            double t = this.normals[0];
            return new double[] {a[0] + a[2] * Math.cos(t), a[1] + a[2] * Math.sin(t), t - Math.PI / 2.0};
        }
    }

    /** For checking against tools/make_tank.py: the belt's length (model units). */
    public static double beltLength() {
        return BELT.length;
    }
}
