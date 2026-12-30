package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * What goes on round a Godzilla breathing his atomic breath, from what this client sees of him. As he charges: motes of
 * light drawn in to him, the day going dim, the ground round him lit by his plates, steam off his mouth, and, just before
 * it comes, a hush. As he fires: the shock of it, off him and out along the ground, and for an instant too much light.
 * Afterwards: smoke out of his mouth, his plates steaming as they cool, ash coming down round him. (His recoil's in his
 * animations; how hard he breathes after it, in LivingMotion. When it all is, is his charge's own clock.)
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, value = Dist.CLIENT)
public final class BreathPresence {
    private static final double SEEN_WITHIN = 260.0;
    /** The hush: this long before he fires (ticks). */
    private static final int HUSH = 24;
    /** How long the light of his firing is too much for the eye (ticks). */
    private static final float EXPOSED = 11.0F;

    private static float dark;
    private static float darkO;
    private static float exposed;
    private static int exposedAt = -1000;
    private static int ticks;

    private BreathPresence() {
    }

    /** How dim the day's gone for him (0 to 1, as much as breathDarkness lets it). */
    public static float dark(float partialTick) {
        return Mth.lerp(partialTick, darkO, dark);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        ticks++;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        float dims = 0.0F;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof GodzillaEntity him && him.isCharging()) {
                double away = him.position().distanceTo(eye);
                if (away < SEEN_WITHIN) {
                    dims = Math.max(dims, breath(mc.level, him, eye, (float) Mth.clamp(1.3 - away / SEEN_WITHIN, 0.0, 1.0)));
                }
            }
        }
        darkO = dark;
        dims *= ClientConfig.BREATH_DARKNESS.get().floatValue();
        dark += Mth.clamp(dims - dark, -1.0F / 40.0F, 1.0F / 60.0F);
    }

    /** All of it, this tick; and how dim it makes the day (0 to 1). */
    private static float breath(ClientLevel level, GodzillaEntity him, Vec3 eye, float near) {
        int t = Math.round(him.getChargeSeconds(0.0F) * 20.0F);
        int fires = Math.round(GodzillaEntity.BEAM_SECONDS * 20.0F);
        RandomSource r = level.random;
        double s = him.bodyScale();
        if (him.getChargeState() == GodzillaEntity.CHARGE_COOLING) {
            cooling(level, him, r, s);
            return 0.0F;
        }
        if (him.getChargeState() != GodzillaEntity.CHARGE_GLOWING) {
            return 0.0F;
        }
        Vec3 mouth = him.beamLine(him.getAimPitch(1.0F))[0];
        if (t < fires) {
            float k = Mth.clamp(t / (float) fires, 0.0F, 1.0F);
            if (t == fires - HUSH && near > 0.2F && ClientConfig.BREATH_HUSH.get()) {
                ClientMuffle.hush(HUSH + 4);
            }
            Vec3 chest = him.locator(0.0, 24.0, 2.0);
            for (int i = Fx.envCount(1 + Math.round(5.0F * k)); i > 0; i--) {
                Vec3 out = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.6, r.nextGaussian()).normalize().scale((16.0 + 14.0 * r.nextDouble()) * s);
                Fx.of(ModParticles.GLOW).at(chest.add(out)).velocity(-out.x / 30.0, -out.y / 30.0, -out.z / 30.0).life(26).size(0.7F, 0.15F)
                        .friction(1.0F).additive().colors(0.0F, 0x0060B8FF, 0.3F, 0xB0A8E0FF, 1.0F, 0x003F90FF).spawn();
            }
            if (k > 0.45F && r.nextFloat() < k) {
                steam(mouth, r, s, 0x70DCE8F0);
            }
            if (ticks % 3 == 0) {
                lights(level, him, k * k, s);
            }
            return k;
        }
        if (t == fires || him.surges() && t == fires + GodzillaEntity.SURGE_TICK - GodzillaEntity.BEAM_START_TICK) {
            discharge(him, mouth, eye, s, near, t != fires);
        } else if (t % 12 == 0) {
            Fx.groundRing(him.position(), (float) (34.0 * s), 12, 0x50C8E8FF);
        }
        if (ticks % 3 == 0) {
            lights(level, him, 1.0F, s);
        }
        return 0.6F;
    }

    /** It comes out of him: rings of the air driven off his mouth and out along the ground, and a glare. */
    private static void discharge(GodzillaEntity him, Vec3 mouth, Vec3 eye, double s, float near, boolean second) {
        for (int i = 0; i < 3; i++) {
            Fx.of(ModParticles.SHOCKWAVE).at(mouth).life(9 + 4 * i).size(2.0F, (float) ((second ? 34.0 : 24.0) * s * (1.0 + 0.4 * i))).additive()
                    .colors(0.0F, 0x90E0F4FF, 0.3F, 0x50A0D8FF, 1.0F, 0x0060B0FF).spawn();
        }
        Fx.groundRing(him.position(), (float) ((second ? 90.0 : 66.0) * s), second ? 20 : 16, 0x90E8F4FF);
        Fx.dust(him.position(), Fx.envCount(second ? 40 : 24), (float) (1.6 * s));
        Vec3 look = Vec3.directionFromRotation(Minecraft.getInstance().gameRenderer.getMainCamera().getXRot(),
                Minecraft.getInstance().gameRenderer.getMainCamera().getYRot());
        double faces = look.dot(mouth.subtract(eye).normalize());
        if (faces > 0.4 && !ClientConfig.NO_FLASHING.get()) {
            exposed = near * (float) faces * ClientConfig.BREATH_FLASH.get() / 100.0F * (second ? 1.0F : 0.8F);
            exposedAt = ticks;
        }
    }

    /** The ground round him, and behind him most, lit by his plates: light laid on it, there being no moving lights in the game. */
    private static void lights(ClientLevel level, GodzillaEntity him, float k, double s) {
        for (int i = 0; i < 3; i++) {
            Vec3 at = him.locator((i - 1) * 9.0, 0.0, -8.0 - 9.0 * (i & 1));
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
            if (Math.abs(y - him.getY()) < 12.0) {
                Fx.of(ModParticles.GLOW).at(at.x, y + 0.35, at.z).life(6).size((float) (26.0 * s), (float) (26.0 * s)).flat().additive()
                        .colors(0.0F, 0x003F9CFF, 0.5F, Math.round(70.0F * k) << 24 | 0x3F9CFF, 1.0F, 0x003F9CFF).spawn();
            }
        }
    }

    private static void steam(Vec3 mouth, RandomSource r, double s, int colour) {
        Fx.of(ModParticles.SMOKE).at(mouth.add(r.nextGaussian() * s, r.nextGaussian() * 0.6 * s, r.nextGaussian() * s))
                .velocity(r.nextGaussian() * 0.03, 0.08 + r.nextDouble() * 0.08, r.nextGaussian() * 0.03).life(40 + r.nextInt(30))
                .size((float) (1.2 * s), (float) (4.2 * s)).friction(0.97F).soft()
                .colors(0.0F, colour & 0xFFFFFF, 0.2F, colour, 1.0F, colour & 0xFFFFFF).spawn();
    }

    /** Spent: smoke rolling out of his jaws, steam off each of his plates, and ash. */
    private static void cooling(ClientLevel level, GodzillaEntity him, RandomSource r, double s) {
        Vec3 mouth = him.beamLine(him.getAimPitch(1.0F))[0];
        for (int i = Fx.envCount(2); i > 0; i--) {
            steam(mouth, r, s, 0x90484440);
        }
        if (level.getFluidState(him.blockPosition()).is(FluidTags.WATER)) {
            return;
        }
        for (int i = Fx.envCount(2); i > 0; i--) {
            steam(him.locator(r.nextGaussian() * 1.5, 22.0 + r.nextDouble() * 14.0, -6.0 - r.nextDouble() * 12.0), r, s, 0x60D8E4EC);
        }
        for (int i = Fx.envCount(8); i > 0; i--) {
            Vec3 at = him.locator(r.nextGaussian() * 22.0, 6.0 + r.nextDouble() * 30.0, r.nextGaussian() * 22.0 + 10.0);
            level.addParticle(r.nextInt(5) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        float age = ticks - exposedAt + event.getPartialTick();
        if (exposed <= 0.0F || age < 0.0F || age > EXPOSED) {
            return;
        }
        float left = 1.0F - age / EXPOSED;
        int alpha = Math.round(255.0F * exposed * 0.7F * left * left);
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), alpha << 24 | 0xDCF2FF);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        dark = darkO = exposed = 0.0F;
    }
}
