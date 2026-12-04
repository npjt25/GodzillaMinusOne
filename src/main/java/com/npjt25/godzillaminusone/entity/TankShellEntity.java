package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * A tank's shell (TankEntity.fire): flies straight and fast from the gun and bursts on whatever it hits. One of the
 * monsters loses {@link TankEntity#MONSTER_SHARE} of its health to it (through its armour); anything else takes
 * {@link TankEntity#SHELL_DAMAGE}, and hostile mobs close by take some of the blast too. A tank's own crew's shells go
 * through people, villagers, iron golems and pets as if they weren't there (it's on their side); no shell hurts a
 * tank. The blast breaks nothing.
 */
public class TankShellEntity extends Projectile {
    /** It's gone after this many ticks if it hasn't hit anything (about 200 blocks). */
    private static final int LIFE = 40;
    /** Hostile mobs this close to where it bursts take {@link #SPLASH} (less, further off). */
    private static final double SPLASH_RADIUS = 3.0;
    private static final float SPLASH = 12.0F;

    /** The tank it came from (not to be hit by it), and whether a player fired it (theirs hit anyone). */
    private int tankId = -1;
    private boolean playerFired;

    public TankShellEntity(EntityType<? extends TankShellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public TankShellEntity(Level level, TankEntity tank, @Nullable Player gunner, Vec3 from, Vec3 velocity) {
        this(ModEntities.TANK_SHELL.get(), level);
        this.tankId = tank.getId();
        this.playerFired = gunner != null;
        setOwner(gunner != null ? gunner : tank);
        setPos(from.x, from.y, from.z);
        setDeltaMovement(velocity);
        double flat = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        setYRot((float) (Math.atan2(velocity.x, velocity.z) * (180.0 / Math.PI)));
        setXRot((float) (Math.atan2(velocity.y, flat) * (180.0 / Math.PI)));
        this.yRotO = getYRot();
        this.xRotO = getXRot();
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        HitResult hit = hitAlong(position(), position().add(v));
        if (hit.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hit)) {
            onHit(hit);
            if (isRemoved()) {
                return;
            }
        }
        Vec3 from = position();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        ProjectileUtil.rotateTowardsMovement(this, 1.0F);
        if (level().isClientSide) {
            // its tracer: a short bright streak with smoke behind it
            for (int i = 0; i < 5; i++) {
                double k = i / 5.0;
                level().addParticle(i < 2 ? ParticleTypes.FLAME : ParticleTypes.SMOKE,
                        from.x + v.x * k, from.y + v.y * k, from.z + v.z * k, 0.0, 0.0, 0.0);
            }
        }
        if (!level().isClientSide && (this.tickCount > LIFE || getY() < level().getMinBuildHeight() - 16)) {
            discard();
        }
    }

    /**
     * What it hits going from {@code from} to {@code to}: the first entity whose hitbox it goes into, before any block.
     * (The game finds entities by where they stand, give or take a few blocks; the monsters stand tens of blocks from
     * where a shell meets their hitbox (high up them, or a long way out from their middle), so they're looked for much
     * further round than that, then tested against their hitboxes.)
     */
    private HitResult hitAlong(Vec3 from, Vec3 to) {
        HitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() != HitResult.Type.MISS ? block.getLocation() : to;
        AABB search = new AABB(from, end).inflate(MONSTER_REACH, MONSTER_HEIGHT, MONSTER_REACH);
        Entity best = null;
        Vec3 bestAt = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, search, this::canHitEntity)) {
            AABB box = e.getBoundingBox().inflate(0.3);
            Optional<Vec3> at = box.contains(from) ? Optional.of(from) : box.clip(from, end);
            if (at.isPresent()) {
                double d = from.distanceToSqr(at.get());
                if (d < bestD) {
                    bestD = d;
                    best = e;
                    bestAt = at.get();
                }
            }
        }
        return best != null ? new EntityHitResult(best, bestAt) : block;
    }

    /** How big its burst is (Fx.tankBlast): on one of the monsters, and on anything else. */
    static final float HIT_MONSTER_BLAST = 1.6F;
    static final float HIT_BLAST = 1.0F;

    /** How far round (blocks) and how far down (from where it is) to look for what it might hit. */
    static final double MONSTER_REACH = 16.0;
    static final double MONSTER_HEIGHT = 72.0;

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity.getId() == this.tankId || entity instanceof TankEntity || entity instanceof TankShellEntity
                || entity.getVehicle() instanceof TankEntity tank && tank.getId() == this.tankId) {
            return false;
        }
        if (!this.playerFired && (entity instanceof Player || entity instanceof AbstractVillager || entity instanceof IronGolem
                || entity instanceof TamableAnimal pet && pet.isTame())) {
            return false;   // (its crew's on their side)
        }
        return super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Entity target = result.getEntity();
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, this, getOwner());
        target.hurt(source, damageTo(target));
    }

    /** What it does to {@code target}: a 500th of a monster's health, or a shell's worth. */
    public static float damageTo(Entity target) {
        if (TankEntity.isMonster(target) && target instanceof LivingEntity monster) {
            return monster.getMaxHealth() * TankEntity.MONSTER_SHARE;
        }
        return TankEntity.SHELL_DAMAGE;
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel level) {
            burst(level, result.getLocation(), result instanceof EntityHitResult e ? e.getEntity() : null);
            discard();
        }
    }

    /**
     * Where it bursts: an explosion (a ball of fire, then little puffs of smoke for a few seconds: bigger on one of the
     * monsters, to be seen against them) and a bang; hostile mobs close by (but what it hit) take some of it.
     */
    private void burst(ServerLevel level, Vec3 at, @Nullable Entity hit) {
        float size = TankEntity.isMonster(hit) ? HIT_MONSTER_BLAST : HIT_BLAST;
        ModNetwork.sendNear(level, at, 256.0, new FxPacket(FxPacket.Type.TANK_BLAST, at, size, 0.0F));
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 3.0F, 1.0F + this.random.nextFloat() * 0.2F);
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, this, getOwner());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPLASH_RADIUS),
                e -> e != hit && e.isAlive() && e instanceof Enemy && !TankEntity.isMonster(e))) {
            double d = e.getBoundingBox().getCenter().distanceTo(at);
            if (d <= SPLASH_RADIUS + e.getBbWidth() / 2.0) {
                e.hurt(source, SPLASH * (float) Math.max(0.3, 1.0 - d / (SPLASH_RADIUS + 1.0)));
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PlayerFired", this.playerFired);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.playerFired = tag.getBoolean("PlayerFired");
    }
}
