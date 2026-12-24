package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Optional;

/**
 * A Takao Naval Shell: one from each barrel of the Takao's main battery, 5 blocks a tick, dropping a little on its way
 * ({@link TakaoGuns#GRAVITY}), and bursting on the first thing in that way: every bit of it's looked along, however fast
 * it goes. On a Godzilla it's his own body it meets, not the box round him ({@link KaijuBody}), and where decides how much
 * it hurts. The ship that fired it, and whoever's on her, it goes past as if they weren't there.
 */
public class TakaoShellEntity extends Projectile {
    /** Gone by then if it hasn't met anything (ticks: 600 blocks and more). */
    private static final int LIFE = 130;
    /** What living things near where it bursts take, and how near (less, further off). */
    private static final float SPLASH = 30.0F;
    private static final double SPLASH_RADIUS = 5.0;
    /** What it does to whatever it hits that's none of the monsters; and to another Takao. */
    private static final float DAMAGE = 60.0F;
    static final float SHIP_DAMAGE = 90.0F;
    /** How big the hole it makes is, with takaoBlockDestruction on. */
    private static final float CRATER = 3.0F;

    /** How it left the barrel (blocks a tick: faster than the game's own packet for it can say). */
    private static final EntityDataAccessor<Vector3f> DATA_VELOCITY = SynchedEntityData.defineId(TakaoShellEntity.class, EntityDataSerializers.VECTOR3);

    private int shipId = -1;
    private boolean flying;
    /** (One of those fired in her battle with Godzilla Minus One) how long it has to go: it's at what it's meant for then, and meets nothing on the way. */
    private int fuse = -1;

    public TakaoShellEntity(EntityType<? extends TakaoShellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        this.noPhysics = true;
    }

    public TakaoShellEntity(Level level, TakaoEntity ship, @Nullable Player by, Vec3 from, Vec3 velocity) {
        this(ModEntities.TAKAO_SHELL.get(), level);
        this.shipId = ship.getId();
        setOwner(by != null ? by : ship);
        setPos(from.x, from.y, from.z);
        launch(velocity);
        this.entityData.set(DATA_VELOCITY, velocity.toVector3f());
    }

    /** One that's where it's going in {@code ticks} ticks (what it does there is the battle's own: TakaoEncounterController). */
    TakaoShellEntity(Level level, TakaoEntity ship, Vec3 from, Vec3 velocity, int ticks) {
        this(level, ship, null, from, velocity);
        this.fuse = ticks;
    }

    private void launch(Vec3 velocity) {
        this.flying = true;
        setDeltaMovement(velocity);
        face(velocity);
        this.yRotO = getYRot();
        this.xRotO = getXRot();
    }

    private void face(Vec3 v) {
        setYRot((float) (Math.atan2(v.x, v.z) * (180.0 / Math.PI)));
        setXRot((float) (Math.atan2(v.y, v.horizontalDistance()) * (180.0 / Math.PI)));
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_VELOCITY, new Vector3f());
    }

    /** How it's going (blocks a tick). */
    public Vec3 velocity() {
        return this.flying ? getDeltaMovement() : new Vec3(this.entityData.get(DATA_VELOCITY));
    }

    /** (Everyone's client flies it as the server does, from how it left the barrel: the game's own word for it is far too slow.) */
    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
    }

    /** The Takao it came from, if she's still there. */
    @Nullable
    public TakaoEntity ship() {
        return level().getEntity(this.shipId) instanceof TakaoEntity ship ? ship : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.flying) {
            launch(new Vec3(this.entityData.get(DATA_VELOCITY)));
        }
        Vec3 v = getDeltaMovement();
        Vec3 from = position();
        Vec3 to = from.add(v);
        if (this.fuse >= 0) {
            if (--this.fuse < 0) {
                discard();
                return;
            }
        } else if (level() instanceof ServerLevel level) {
            if (this.tickCount > LIFE || to.y < level.getMinBuildHeight() - 16 || !level.hasChunkAt(BlockPos.containing(to)) || meet(level, from, to)) {
                discard();
                return;
            }
        }
        setPos(to.x, to.y, to.z);
        Vec3 next = v.add(0.0, -TakaoGuns.GRAVITY, 0.0);
        setDeltaMovement(next);
        face(next);
    }

    /** What's first in its way between {@code from} and {@code to}, met: true, and that's the end of it. */
    private boolean meet(ServerLevel level, Vec3 from, Vec3 to) {
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
        double near = Double.MAX_VALUE;
        Entity what = null;
        Vec3 at = null;
        KaijuBody.Region region = KaijuBody.Region.BODY;
        AABB way = new AABB(from, end);
        for (GodzillaEntity g : level.getEntitiesOfClass(GodzillaEntity.class, way.inflate(70.0, 90.0, 70.0), g -> g.isAlive() && !g.isHarmless() && !g.isLyingInWait())) {
            KaijuBody.Hit hit = KaijuBody.clip(g, from, end);
            if (hit != null && hit.at().distanceToSqr(from) < near) {
                near = hit.at().distanceToSqr(from);
                what = g;
                at = hit.at();
                region = hit.region();
            }
        }
        for (Entity e : level.getEntities(this, way.inflate(16.0, 72.0, 16.0), this::canHitEntity)) {
            AABB box = e.getBoundingBox().inflate(0.3);
            Optional<Vec3> there = box.contains(from) ? Optional.of(from) : box.clip(from, end);
            if (there.isPresent() && there.get().distanceToSqr(from) < near) {
                near = there.get().distanceToSqr(from);
                what = e;
                at = there.get();
            }
        }
        TakaoEntity own = ship();
        TakaoDecks.ShipHit other = TakaoDecks.clip(level, from, end, own);
        if (other != null && other.at().distanceToSqr(from) < near) {
            what = other.ship();
            at = other.at();
        }
        if (what != null) {
            if (ForgeEventFactory.onProjectileImpact(this, new EntityHitResult(what, at))) {
                return false;
            }
            strike(level, what, region, at);
            return true;
        }
        if (block.getType() == HitResult.Type.MISS || ForgeEventFactory.onProjectileImpact(this, block)) {
            return false;
        }
        if (!level.getFluidState(block.getBlockPos()).isEmpty() && level.getBlockState(block.getBlockPos()).getCollisionShape(level, block.getBlockPos()).isEmpty()) {
            splash(level, end);
        } else {
            ground(level, end);
        }
        return true;
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e instanceof GodzillaEntity || e instanceof TakaoEntity || e instanceof TakaoTile || e instanceof TakaoShellEntity || !super.canHitEntity(e)) {
            return false;
        }
        TakaoEntity own = ship();
        return own == null || e.getRootVehicle() != own && !own.over(e.position());
    }

    /** What one takes off a Godzilla: a share of his health, by where it hits him and which of them he is. */
    public static float damageTo(GodzillaEntity g, KaijuBody.Region region) {
        boolean zero = g instanceof GodzillaMinusZeroEntity;
        double percent = switch (region) {
            case BODY -> zero ? Config.TAKAO_ZERO_BODY.get() : Config.TAKAO_ONE_BODY.get();
            case HEAD -> zero ? Config.TAKAO_ZERO_HEAD.get() : Config.TAKAO_ONE_HEAD.get();
            case MOUTH -> zero ? Config.TAKAO_ZERO_MOUTH.get() : Config.TAKAO_ONE_MOUTH.get();
        };
        return (float) (g.getMaxHealth() * percent / 100.0);
    }

    private void strike(ServerLevel level, Entity what, KaijuBody.Region region, Vec3 at) {
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TAKAO_SHELL, this, getOwner());
        if (what instanceof TakaoEntity ship) {
            ship.struck(level, at, SHIP_DAMAGE, getOwner());
        } else if (what instanceof GodzillaEntity g) {
            g.hurt(source, damageTo(g, region));
        } else if (what instanceof LivingEntity living && TankEntity.isMonster(living)) {
            living.invulnerableTime = 0;
            living.hurt(source, (float) (living.getMaxHealth() * Config.TAKAO_ZERO_BODY.get() / 100.0));
        } else {
            what.hurt(source, DAMAGE);
        }
        burst(level, at, what, region == KaijuBody.Region.BODY ? 1.0F : 1.3F, what instanceof GodzillaEntity || TankEntity.isMonster(what));
    }

    private void ground(ServerLevel level, Vec3 at) {
        if (Config.TAKAO_BLOCK_DESTRUCTION.get() && ForgeEventFactory.getMobGriefingEvent(level, getOwner())) {
            level.explode(this, at.x, at.y, at.z, CRATER, Level.ExplosionInteraction.TNT);
        }
        burst(level, at, null, 1.0F, false);
    }

    /** Its burst: seen, heard, felt, and hard on whatever else is close by. */
    private void burst(ServerLevel level, Vec3 at, @Nullable Entity hit, float size, boolean monster) {
        ModNetwork.sendNear(level, at, 384.0, new FxPacket(FxPacket.Type.TAKAO_SHELL_HIT, at, size, monster ? 1.0F : 0.0F));
        level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_SHELL_IMPACT.get(), SoundSource.NEUTRAL, 11.0F, 0.9F + this.random.nextFloat() * 0.15F);
        ModNetwork.shakeFromTakao(level, at, 48.0, 0.5F, 0.5F);
        nearby(level, at, hit);
    }

    private void splash(ServerLevel level, Vec3 at) {
        ModNetwork.sendNear(level, at, 384.0, new FxPacket(FxPacket.Type.TAKAO_SPLASH, at, 1.0F, 0.0F));
        level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_WATER_IMPACT.get(), SoundSource.NEUTRAL, 9.0F, 0.9F + this.random.nextFloat() * 0.2F);
        nearby(level, at, null);
    }

    private void nearby(ServerLevel level, Vec3 at, @Nullable Entity hit) {
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TAKAO_SHELL, this, getOwner());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPLASH_RADIUS),
                e -> e != hit && e.isAlive() && !TankEntity.isMonster(e) && canHitEntity(e))) {
            double d = e.getBoundingBox().getCenter().distanceTo(at);
            if (d < SPLASH_RADIUS) {
                e.hurt(source, SPLASH * (float) (1.0 - 0.8 * d / SPLASH_RADIUS));
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 400.0 * 400.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;               // (it's gone in a few seconds)
    }
}
