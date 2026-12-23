package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The tank (a T-90A in greyish white: the model is MCSP's, see client.render.TankRenderer): a vehicle to drive and,
 * with nobody in it, a mob of its own on the side of people and villagers.
 *
 * <p>Driving it (right-click it to climb in, sneak to get out): W and S drive it forwards and back, A and D turn it on
 * its tracks, the turret and the gun follow where you look, and right-click fires the main gun (one shell every
 * {@link #PLAYER_RELOAD} ticks). Left alone, it hunts Godzilla (Minus One and Minus Zero), King Ghidorah and Ghidorah:
 * further off than {@link #FIRE_RANGE} blocks it drives in, to {@link #HOLD_RANGE}; from there it fires; and one
 * coming closer than {@link #BACK_OFF_RANGE} it backs away from, still firing, until it's {@link #BACKED_OFF} off
 * (how far is measured to the near side of the monster, they being as big as they are). With none of them about it
 * guards people and villagers: it fires on hostile mobs, and on anything going for a person or a villager, near it. It
 * never turns on a player or a villager, whatever they do to it.
 *
 * <p>A shell (TankShellEntity) takes {@link #MONSTER_SHARE} of a monster's health (through its armour; Ghidorah, once
 * down to half, shrugs off shells as it does all shots). One of the monsters' blows (anything they do, a stomp, the
 * ground shaking under Godzilla as he walks near it, one of them walking into it) wrecks a tank at once; anyone else's
 * take a few: {@link #MAX_HEALTH} health, no armour (a diamond sword takes six blows, a netherite one five). Broken up
 * by a player it drops its egg back (in creative it's just gone); wrecked by a monster it's lost.
 */
public class TankEntity extends PathfinderMob implements GeoEntity {
    public static final float MAX_HEALTH = 40.0F;
    /** What a shell takes off a monster: a 500th of its health. */
    public static final float MONSTER_SHARE = 1.0F / 500.0F;
    /** What a shell does to anything else it hits. */
    public static final float SHELL_DAMAGE = 30.0F;

    /** Monsters further off than this (blocks, to the near side of them) it drives in on... */
    public static final double FIRE_RANGE = 50.0;
    /** ...until it's this close; and from {@link #FIRE_RANGE} in, it fires. */
    public static final double HOLD_RANGE = 45.0;
    /** A monster closer than this, it backs away from... */
    public static final double BACK_OFF_RANGE = 15.0;
    /** ...until it's this far off again. */
    public static final double BACKED_OFF = 20.0;
    /** It sees the monsters from this far off. */
    public static final double MONSTER_SIGHT = 128.0;
    /** It sees hostile mobs, and what's after people and villagers, this close. */
    public static final double GUARD_RANGE = 32.0;
    /** Hostile mobs: it closes to within this... */
    public static final double GUARD_HOLD = 24.0;

    /** Ticks between shells: its own crew's... */
    public static final int AI_RELOAD = 60;
    /** ...and a player's. */
    public static final int PLAYER_RELOAD = 40;
    /** Shells leave the gun at this speed (blocks a tick). */
    public static final double SHELL_SPEED = 5.0;

    /** Top speeds (blocks a tick): driven forwards and back, then on its own. */
    public static final double DRIVE_SPEED = 0.32;
    public static final double DRIVE_REVERSE = 0.16;
    public static final double AI_SPEED = 0.22;
    public static final double AI_REVERSE = 0.14;
    private static final double ACCELERATION = 0.02;
    /** How fast the hull turns (degrees a tick), the turret, and the gun. */
    public static final float HULL_TURN = 3.0F;
    public static final float TURRET_TURN = 5.0F;
    public static final float GUN_TURN = 3.0F;
    /** How far the gun goes up and down (degrees). */
    public static final float GUN_UP = 35.0F;
    public static final float GUN_DOWN = -9.0F;
    /** It fires once the gun is this close to on target (degrees). */
    private static final float ON_TARGET = 0.4F;

    // Where things are on the model (MCSP's T-90A: 16 units to a block, x to its left, y up, z to the back).
    /** The turret turns about this point. */
    public static final Vec3 TURRET_PIVOT = new Vec3(0.0, 34.0, 2.0);
    /** The gun tilts about this point (on the turret); its muzzle is {@link #GUN_LENGTH} in front of it. */
    public static final Vec3 GUN_PIVOT = new Vec3(0.0, 30.05, -17.5);
    public static final double GUN_LENGTH = 91.5;
    /** The commander's hatch (on the turret, to the right of the gun), where its driver sits. */
    private static final Vec3 HATCH = new Vec3(-10.5, 32.0, 6.0);   // (sat low: head and shoulders out of it)
    private static final double UNIT = 1.0 / 16.0;

    private static final EntityDataAccessor<Float> DATA_TURRET_YAW = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GUN_PITCH = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SHOTS = SynchedEntityData.defineId(TankEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    /** The turret's heading (degrees, the world's: it holds its aim while the hull turns under it) and the gun's tilt. */
    private float turretYaw;
    private float turretYawO;
    private float gunPitch;
    private float gunPitchO;
    /** Where it's aiming (world yaw, gun tilt), or NaN: hold the gun where it is. */
    private float aimYaw = Float.NaN;
    private float aimPitch;
    private int reload;
    /** Forwards (+1) or back (-1) as hard as it can, for travel(); and how fast it's going now (blocks a tick). */
    private double speed;
    private boolean backingOff;
    private boolean closingIn;
    @Nullable
    private Vec3 backFrom;
    private int repath;
    private boolean wrecked;
    @Nullable
    private String wreckedBy;

    // (client) tracks and wheels: how far each side has run (model units), for the renderer
    private double runLeft;
    private double runLeftO;
    private double runRight;
    private double runRightO;
    private float lastYaw;
    private int shotsSeen;
    private int shotAt = -100;

    public TankEntity(EntityType<? extends TankEntity> type, Level level) {
        super(type, level);
        setMaxUpStep(1.1F);
        this.moveControl = new Drive(this);
        this.xpReward = 0;
        this.turretYaw = this.turretYawO = getYRot();
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, AI_SPEED)
                .add(Attributes.FOLLOW_RANGE, 80.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_TURRET_YAW, 0.0F);
        this.entityData.define(DATA_GUN_PITCH, 0.0F);
        this.entityData.define(DATA_SHOTS, 0);
    }

    @Override
    public void moveTo(double x, double y, double z, float yaw, float pitch) {
        super.moveTo(x, y, z, yaw, pitch);
        this.turretYaw = this.turretYawO = yaw;   // (placed: the gun points the way it faces)
        this.lastYaw = yaw;
        if (!level().isClientSide) {
            this.entityData.set(DATA_TURRET_YAW, yaw);
        }
    }

    // ------------------------------------------------------------------ the monsters

    /** Whether {@code entity} is one of the monsters it fights (and whose blows wreck it): Godzilla, the Ghidorahs. */
    public static boolean isMonster(@Nullable Entity entity) {
        return entity instanceof GodzillaEntity || entity instanceof KingGhidorahEntity || entity instanceof GhidorahEntity;
    }

    /** One of them about now (up, not on its way in, not lying dead): worth firing at. */
    public static boolean isLiveMonster(Entity entity) {
        if (!isMonster(entity) || !entity.isAlive() || ((LivingEntity) entity).isDeadOrDying()) {
            return false;
        }
        if (entity instanceof GodzillaEntity godzilla) {
            return godzilla.isActive() && !godzilla.isLyingInWait();
        }
        if (entity instanceof KingGhidorahEntity king) {
            return !king.inEntrance();
        }
        return !((GhidorahEntity) entity).inEntrance();
    }

    /** Whether a blow is one of the monsters' (or a player's playing one): theirs wreck it at once. */
    public static boolean isMonsterBlow(DamageSource source) {
        return isMonsterLike(source.getEntity()) || isMonsterLike(source.getDirectEntity())
                || source.is(ModDamageTypes.STOMP) || source.is(ModDamageTypes.ATOMIC_BREATH) || source.is(ModDamageTypes.KAIJU)
                || source.is(ModDamageTypes.NUCLEAR_BOMB);
    }

    private static boolean isMonsterLike(@Nullable Entity entity) {
        return isMonster(entity) || entity instanceof Player player && (PlayerGodzilla.isGodzilla(player) || PlayerGhidorah.isGhidorah(player));
    }

    /** How far {@code to} is from it across the ground, to its near side (blocks). */
    public double distanceAcross(Entity to) {
        AABB box = to.getBoundingBox();
        double dx = Math.max(Math.max(box.minX - getX(), getX() - box.maxX), 0.0);
        double dz = Math.max(Math.max(box.minZ - getZ(), getZ() - box.maxZ), 0.0);
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        this.turretYawO = this.turretYaw;
        this.gunPitchO = this.gunPitch;
        if (this.reload > 0) {
            this.reload--;
        }
        if (getControllingPassenger() instanceof Player driver) {
            // the turret and the gun follow where its driver looks (both sides: the driver's own screen at once)
            aim(driver.getYRot(), Mth.clamp(-driver.getXRot(), GUN_DOWN, GUN_UP));
        } else if (level().isClientSide) {
            this.aimYaw = this.entityData.get(DATA_TURRET_YAW);
            this.aimPitch = this.entityData.get(DATA_GUN_PITCH);
            if (this.tickCount <= 1) {
                // (just in sight: where its turret is already, not swung round to it)
                this.turretYaw = this.turretYawO = this.aimYaw;
                this.gunPitch = this.gunPitchO = this.aimPitch;
            }
        }
        turnTurret();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        this.entityData.set(DATA_TURRET_YAW, this.turretYaw);
        this.entityData.set(DATA_GUN_PITCH, this.gunPitch);
        if (isAlive() && this.tickCount % 2 == 0) {
            crushedByMonsters();
        }
    }

    /** Points the turret and the gun at (world yaw, tilt: positive up), as fast as they turn. */
    public void aim(float yaw, float pitch) {
        this.aimYaw = yaw;
        this.aimPitch = Mth.clamp(pitch, GUN_DOWN, GUN_UP);
    }

    private void turnTurret() {
        if (Float.isNaN(this.aimYaw)) {
            return;
        }
        float turn = Mth.clamp(Mth.wrapDegrees(this.aimYaw - this.turretYaw), -TURRET_TURN, TURRET_TURN);
        this.turretYaw += turn;
        this.gunPitch += Mth.clamp(this.aimPitch - this.gunPitch, -GUN_TURN, GUN_TURN);
    }

    /** Whether the turret and the gun are on (yaw, pitch). */
    private boolean onTarget() {
        return !Float.isNaN(this.aimYaw) && Math.abs(Mth.wrapDegrees(this.aimYaw - this.turretYaw)) <= ON_TARGET
                && Math.abs(this.aimPitch - this.gunPitch) <= ON_TARGET;
    }

    private void clientTick() {
        // how far each track has run since last tick: forwards, plus (turning) one side on, the other back
        this.runLeftO = this.runLeft;
        this.runRightO = this.runRight;
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        double ahead = (getX() - this.xo) * forward.x + (getZ() - this.zo) * forward.z;
        double turned = Mth.wrapDegrees(getYRot() - this.lastYaw) * Mth.DEG_TO_RAD * TRACK_HALF_WIDTH;
        this.lastYaw = getYRot();
        this.runLeft += (ahead + turned) / UNIT;
        this.runRight += (ahead - turned) / UNIT;
        int shots = this.entityData.get(DATA_SHOTS);
        if (shots != this.shotsSeen) {
            this.shotsSeen = shots;
            this.shotAt = this.tickCount;
        }
        if (isAlive() && (Math.abs(ahead) > 0.02 || Math.abs(turned) > 0.02) && this.random.nextInt(3) == 0) {
            // exhaust, out of the back on its left
            Vec3 pipe = position().add(local(new Vec3(24.0, 30.0, 40.0), getYRot()));
            level().addParticle(ParticleTypes.SMOKE, pipe.x, pipe.y, pipe.z, 0.0, 0.04, 0.0);
        }
    }

    /** Half the track's width (blocks): the tracks are this far either side of its middle. */
    private static final double TRACK_HALF_WIDTH = 25.5 * UNIT;

    /** Server side: one of the monsters has walked into it, or stands on it. */
    private void crushedByMonsters() {
        // (looked for well round it: the game finds entities by where they stand, and a monster's middle can be well
        // off from the side of it that's up against the tank)
        AABB touching = getBoundingBox().inflate(0.5);
        List<LivingEntity> on = level().getEntitiesOfClass(LivingEntity.class, touching.inflate(TankShellEntity.MONSTER_REACH, 16.0, TankShellEntity.MONSTER_REACH),
                e -> isMonster(e) && e.isAlive() && !e.isDeadOrDying() && e.getBoundingBox().intersects(touching));
        if (!on.isEmpty()) {
            wreck(ModDamageTypes.source(level(), ModDamageTypes.STOMP, on.get(0)));
        }
    }

    // ------------------------------------------------------------------ on its own

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getControllingPassenger() != null) {
            getNavigation().stop();
            setTarget(null);
            return;
        }
        if (this.tickCount % 10 == 0 || getTarget() != null && !stillAfter(getTarget())) {
            setTarget(findTarget());
        }
        LivingEntity target = getTarget();
        if (target == null) {
            this.backingOff = this.closingIn = false;
            getNavigation().stop();
            return;
        }
        boolean monster = isMonster(target);
        double across = distanceAcross(target);
        Vec3 at = aimPoint(target);
        Vec3 pivot = gunPivot();
        Vec3 to = at.subtract(pivot);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) (Mth.atan2(to.y, flat) * Mth.RAD_TO_DEG);
        aim(yaw, pitch);
        boolean clear = clearShot(target, at);

        if (monster) {
            this.backingOff = across < BACK_OFF_RANGE || this.backingOff && across < BACKED_OFF;
            this.closingIn = !this.backingOff && (across > FIRE_RANGE || this.closingIn && across > HOLD_RANGE || !clear && across > BACKED_OFF);
        } else {
            this.backingOff = false;
            this.closingIn = across > GUARD_RANGE || this.closingIn && across > GUARD_HOLD || !clear && across > 6.0;
        }
        if (this.backingOff) {
            getNavigation().stop();
            this.backFrom = target.position();
        } else if (this.closingIn) {
            closeIn(target);
        } else {
            getNavigation().stop();
        }
        double range = monster ? FIRE_RANGE : GUARD_RANGE + 8.0;
        if (across <= range && clear && onTarget() && pitch >= GUN_DOWN - 1.0F && pitch <= GUN_UP + 1.0F) {
            fire(null);
        }
    }

    /** Whether it's still worth going after {@code target} (or should look again). */
    private boolean stillAfter(LivingEntity target) {
        if (!target.isAlive() || target.isRemoved()) {
            return false;
        }
        return isMonster(target) ? isLiveMonster(target) && distanceAcross(target) <= MONSTER_SIGHT * 1.25
                : isThreat(target) && distanceTo(target) <= GUARD_RANGE * 1.5;
    }

    /** The nearest monster in sight, else the nearest threat to people and villagers, else something that hurt it. */
    @Nullable
    private LivingEntity findTarget() {
        AABB around = getBoundingBox().inflate(MONSTER_SIGHT, 96.0, MONSTER_SIGHT);
        Optional<LivingEntity> monster = level().getEntitiesOfClass(LivingEntity.class, around, TankEntity::isLiveMonster).stream()
                .filter(m -> distanceAcross(m) <= MONSTER_SIGHT)
                .min(Comparator.comparingDouble(this::distanceAcross));
        if (monster.isPresent()) {
            return monster.get();
        }
        LivingEntity current = getTarget();
        if (current != null && !isMonster(current) && stillAfter(current)) {
            return current;
        }
        LivingEntity hurtBy = getLastHurtByMob();
        if (hurtBy != null && isThreat(hurtBy) && distanceTo(hurtBy) <= GUARD_RANGE) {
            return hurtBy;
        }
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GUARD_RANGE, 16.0, GUARD_RANGE), this::isThreat).stream()
                .filter(e -> distanceTo(e) <= GUARD_RANGE)
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    /**
     * Whether it should fire on {@code entity} to keep people and villagers safe: a hostile mob (a neutral one only
     * once it's angry), or anything going for a player, a villager or an iron golem. Never a player, a villager, an
     * iron golem, someone's pet, another tank, or one of the monsters (they're found first, from further off).
     */
    public boolean isThreat(LivingEntity entity) {
        if (entity == this || !entity.isAlive() || entity instanceof Player || entity instanceof AbstractVillager
                || entity instanceof IronGolem || entity instanceof TankEntity || entity instanceof ArmorStand || isMonster(entity)
                || entity instanceof TamableAnimal pet && pet.isTame() || hasPassenger(entity)) {
            return false;
        }
        if (entity instanceof Mob mob) {
            LivingEntity after = mob.getTarget();
            if (after instanceof Player player && !player.isCreative() && !player.isSpectator() || after instanceof AbstractVillager
                    || after instanceof IronGolem || after instanceof TankEntity) {
                return true;
            }
        }
        if (entity instanceof NeutralMob neutral) {
            return entity instanceof Enemy && neutral.isAngry();
        }
        return entity instanceof Enemy;
    }

    /**
     * Where on {@code target} it aims: its middle, or (for one of the monsters, too tall to shoot the middle of from
     * close in) as high up it as the gun goes; never below its feet.
     */
    private Vec3 aimPoint(LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 pivot = gunPivot();
        double cx = (box.minX + box.maxX) / 2.0;
        double cz = (box.minZ + box.maxZ) / 2.0;
        double flat = Math.max(1.0, Math.sqrt((cx - pivot.x) * (cx - pivot.x) + (cz - pivot.z) * (cz - pivot.z)));
        double reach = pivot.y + flat * Math.tan((GUN_UP - 2.0F) * Mth.DEG_TO_RAD);
        double y = Math.min(box.minY + box.getYsize() * 0.5, reach);
        return new Vec3(cx, Math.max(y, box.minY + Math.min(1.0, box.getYsize() * 0.5)), cz);
    }

    /** Whether a shell from the gun would get to {@code target} (at {@code at}) without hitting the ground first. */
    private boolean clearShot(LivingEntity target, Vec3 at) {
        Vec3 from = gunPivot().add(gunDirection(this.turretYaw, this.gunPitch).scale(GUN_LENGTH * UNIT));
        BlockHitResult wall = level().clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() == HitResult.Type.MISS) {
            return true;
        }
        Optional<Vec3> enter = target.getBoundingBox().inflate(0.5).clip(from, at);
        double into = enter.map(from::distanceTo).orElse(from.distanceTo(at));
        return target.getBoundingBox().inflate(0.5).contains(from) || from.distanceTo(wall.getLocation()) >= into - 0.5;
    }

    /** Drives in on {@code target}: by a path where there is one (round what's in the way), straight at it if not. */
    private void closeIn(LivingEntity target) {
        if (--this.repath > 0 && !getNavigation().isDone()) {
            return;
        }
        this.repath = 20;
        Vec3 here = position();
        Vec3 there = target.position();
        Vec3 off = here.subtract(there);
        double flat = Math.sqrt(off.x * off.x + off.z * off.z);
        // (a monster: to a spot short of it on this side; anything else: at it)
        double keep = isMonster(target) ? HOLD_RANGE * 0.8 + target.getBbWidth() / 2.0 : 0.0;
        Vec3 goal = flat > 1.0e-3 ? there.add(off.x / flat * keep, 0.0, off.z / flat * keep) : there;
        if (!getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0)) {
            getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, 1.0);
        }
    }

    /**
     * Steering on its own: turns the hull (no faster than it turns) towards where the path goes next, and drives on
     * once it's facing about that way; or, backing off, turns its front to what it's backing away from and reverses.
     */
    static final class Drive extends MoveControl {
        private final TankEntity tank;

        Drive(TankEntity tank) {
            super(tank);
            this.tank = tank;
        }

        @Override
        public void tick() {
            Vec3 from = this.tank.backFrom;
            this.tank.backFrom = null;
            if (from != null) {
                this.operation = Operation.WAIT;
                float face = (float) (Mth.atan2(from.z - this.tank.getZ(), from.x - this.tank.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                this.tank.setYRot(rotlerp(this.tank.getYRot(), face, HULL_TURN));
                this.tank.setZza(-1.0F);
                return;
            }
            if (this.operation != Operation.MOVE_TO) {
                this.tank.setZza(0.0F);
                return;
            }
            this.operation = Operation.WAIT;
            double dx = this.wantedX - this.tank.getX();
            double dz = this.wantedZ - this.tank.getZ();
            if (dx * dx + dz * dz < 0.25) {
                this.tank.setZza(0.0F);
                return;
            }
            float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float yaw = rotlerp(this.tank.getYRot(), want, HULL_TURN);
            this.tank.setYRot(yaw);
            float off = Math.abs(Mth.wrapDegrees(want - yaw));
            // (way off: turn on the spot first; nearly there: straight on)
            this.tank.setZza(off > 50.0F ? 0.0F : (float) Math.cos(off * Mth.DEG_TO_RAD));
        }
    }

    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        this.yBodyRot = getYRot();
        this.yHeadRot = getYRot();
        return animStep;
    }

    // ------------------------------------------------------------------ the gun

    /** The world direction of a gun turned to (world yaw, tilt: positive up). */
    public static Vec3 gunDirection(float yaw, float pitch) {
        return Vec3.directionFromRotation(-pitch, yaw);
    }

    /** Where the gun tilts about (the world's, now). */
    public Vec3 gunPivot() {
        Vec3 turret = position().add(local(TURRET_PIVOT, getYRot()));
        return turret.add(local(GUN_PIVOT.subtract(TURRET_PIVOT), this.turretYaw));
    }

    /** The end of the gun (the world's, now). */
    public Vec3 muzzle() {
        return gunPivot().add(gunDirection(this.turretYaw, this.gunPitch).scale(GUN_LENGTH * UNIT));
    }

    /** A point on the model ({@code p}, model units: x to its left, y up, z back) turned to {@code yaw}, in blocks. */
    public static Vec3 local(Vec3 p, float yaw) {
        double a = (180.0F - yaw) * Mth.DEG_TO_RAD;
        double x = -p.x * UNIT;
        double z = p.z * UNIT;
        return new Vec3(x * Math.cos(a) + z * Math.sin(a), p.y * UNIT, -x * Math.sin(a) + z * Math.cos(a));
    }

    /**
     * Fires the main gun if it's loaded (server side): a shell from the muzzle the way the gun points, with a bang, a
     * flash and smoke. {@code gunner}: the player who fired it, or null for its own crew.
     */
    public boolean fire(@Nullable Player gunner) {
        if (!(level() instanceof ServerLevel level) || this.reload > 0 || !isAlive()) {
            return false;
        }
        this.reload = gunner != null ? PLAYER_RELOAD : AI_RELOAD;
        Vec3 dir = gunDirection(this.turretYaw, this.gunPitch);
        Vec3 from = muzzle();
        TankShellEntity shell = new TankShellEntity(level, this, gunner, from, dir.scale(SHELL_SPEED));
        level.addFreshEntity(shell);
        this.entityData.set(DATA_SHOTS, this.entityData.get(DATA_SHOTS) + 1);
        Vec3 flash = from.add(dir.scale(0.6));
        level.sendParticles(ParticleTypes.EXPLOSION, flash.x, flash.y, flash.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.FLAME, flash.x, flash.y, flash.z, 12, 0.3, 0.3, 0.3, 0.08);
        for (int i = 0; i < 10; i++) {
            Vec3 puff = dir.scale(0.05 + this.random.nextDouble() * 0.25);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, flash.x, flash.y, flash.z, 0, puff.x, puff.y + 0.02, puff.z, 1.0);
        }
        level.playSound(null, from.x, from.y, from.z, ModSounds.TANK_FIRE.get(), SoundSource.NEUTRAL, 8.0F, 0.95F + this.random.nextFloat() * 0.1F);
        return true;
    }

    /** How many shells it has fired. */
    public int shotsFired() {
        return this.entityData.get(DATA_SHOTS);
    }

    /** Ticks till it can fire again. */
    public int getReload() {
        return this.reload;
    }

    /** For the game tests: loaded at once. */
    public void reloadNow() {
        this.reload = 0;
    }

    /** The turret's heading (world degrees) and the gun's tilt (degrees up), {@code partialTick} of the way on. */
    public float getTurretYaw(float partialTick) {
        return this.turretYawO + Mth.wrapDegrees(this.turretYaw - this.turretYawO) * partialTick;
    }

    public float getGunPitch(float partialTick) {
        return Mth.lerp(partialTick, this.gunPitchO, this.gunPitch);
    }

    /** (client) How far the left and the right track have run (model units), {@code partialTick} of the way on. */
    public double getTrackRun(boolean left, float partialTick) {
        return left ? Mth.lerp(partialTick, this.runLeftO, this.runLeft) : Mth.lerp(partialTick, this.runRightO, this.runRight);
    }

    /** (client) Ticks since it last fired (for the gun's recoil). */
    public float sinceShot(float partialTick) {
        return this.tickCount - this.shotAt + partialTick;
    }

    // ------------------------------------------------------------------ driving

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || isVehicle() || !isAlive()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            getNavigation().stop();
            if (player.startRiding(this)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.godzillaminusone.tank.controls"), true);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        if (isControlledByLocalInstance()) {
            // A and D turn it on its tracks (the way they're pressed, backing up too)
            setYRot(getYRot() - player.xxa * HULL_TURN);
        }
        this.yBodyRot = this.yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        return new Vec3(0.0, 0.0, Mth.clamp(player.zza, -1.0F, 1.0F));
    }

    @Override
    public void travel(Vec3 input) {
        if (!isControlledByLocalInstance() || !isAlive()) {
            calculateEntityAnimation(false);
            return;
        }
        boolean driven = getControllingPassenger() instanceof Player;
        double throttle = Mth.clamp(input.z, -1.0, 1.0);
        double wanted = throttle * (throttle >= 0.0 ? driven ? DRIVE_SPEED : AI_SPEED : driven ? DRIVE_REVERSE : AI_REVERSE);
        if (isInWater() || isInLava()) {
            wanted *= 0.4;
        }
        this.speed += Mth.clamp(wanted - this.speed, -ACCELERATION * 2.0, ACCELERATION);
        if (Math.abs(this.speed) < 1.0e-3 && wanted == 0.0) {
            this.speed = 0.0;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        double vy = getDeltaMovement().y;
        if (isInWater()) {
            vy = vy * 0.8 - 0.02;   // (it sinks, and drives along the bottom)
        } else if (!isNoGravity()) {
            vy -= 0.08;
        }
        Vec3 motion = new Vec3(forward.x * this.speed, vy, forward.z * this.speed);
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        if (this.horizontalCollision) {
            this.speed *= 0.5;
        }
        Vec3 after = getDeltaMovement();
        setDeltaMovement(after.x, onGround() ? 0.0 : after.y * 0.98, after.z);
        calculateEntityAnimation(false);
    }

    /** How fast it's going (blocks a tick, negative backing up). */
    public double getSpeed2D() {
        return this.speed;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) {
            return;
        }
        // up in the commander's hatch, turning with the turret
        Vec3 turret = position().add(local(TURRET_PIVOT, getYRot()));
        Vec3 seat = turret.add(local(HATCH.subtract(TURRET_PIVOT), this.turretYaw));
        move.accept(passenger, seat.x, seat.y + passenger.getMyRidingOffset(), seat.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // down beside it, on its right (or its left), clear of the tracks
        for (float side : new float[] {-1.0F, 1.0F}) {
            Vec3 beside = position().add(local(new Vec3(side * 52.0, 0.0, 0.0), getYRot()));
            AABB box = passenger.getBoundingBox().move(beside.subtract(passenger.position()));
            for (int up = 0; up <= 2; up++) {
                if (level().noCollision(passenger, box.move(0.0, up, 0.0))) {
                    return beside.add(0.0, up, 0.0);
                }
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    // ------------------------------------------------------------------ damage

    /**
     * The monsters' blows wreck it at once; its driver can't hurt it, nor can other tanks' shells; fire, falls,
     * drowning, suffocating, cactus, frost and Godzilla's radiation don't touch it; anyone else's blows hurt it as a
     * mob's would (a few will do it).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (level().isClientSide || isRemoved() || isDeadOrDying()) {
            return false;
        }
        if (source.is(ModDamageTypes.RADIATION)) {
            return false;   // (Godzilla's radiation, round him and as he charges his breath: not a blow, and it's a tank)
        }
        if (isMonsterBlow(source)) {
            wreck(source);
            return true;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FREEZING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.MAGIC)
                || source.is(DamageTypes.WITHER)) {
            return false;
        }
        Entity by = source.getEntity();
        if (by != null && (hasPassenger(by) || by instanceof TankEntity || source.getDirectEntity() instanceof TankShellEntity)) {
            return false;
        }
        if (by instanceof Player player && player.getAbilities().instabuild) {
            breakUp(player);
            return true;
        }
        return super.hurt(source, amount);
    }

    /** Wrecked by one of the monsters (server side): blown up at once. */
    public void wreck(DamageSource source) {
        if (level().isClientSide || isRemoved() || isDeadOrDying()) {
            return;
        }
        this.wrecked = true;
        this.wreckedBy = source.getMsgId();
        this.invulnerableTime = 0;
        setHealth(0.0F);
        die(source);
    }

    /** What wrecked it (the damage's message id: "godzillaminusone.atomic_breath", say), or null. */
    @Nullable
    public String wreckedBy() {
        return this.wreckedBy;
    }

    /** Whether it was wrecked by a monster (rather than broken up by someone). */
    public boolean wasWrecked() {
        return this.wrecked;
    }

    /** A creative player's blow: just gone. */
    private void breakUp(Player player) {
        ejectPassengers();
        playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.0F, 0.6F);
        discard();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isRemoved() && !this.dead) {
            ejectPassengers();
            if (level() instanceof ServerLevel level) {
                // blown up: an explosion (a ball of fire, then little puffs of smoke), and a bang
                Vec3 c = getBoundingBox().getCenter();
                ModNetwork.sendNear(level, c, 256.0, new FxPacket(FxPacket.Type.TANK_BLAST, c, WRECK_BLAST, 0.0F));
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 6.0F, 0.7F);
            }
        }
        super.die(source);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        // broken up by a player (not wrecked by a monster): its egg back, as a boat comes back as a boat
        if (!this.wrecked && source.getEntity() instanceof Player player && !player.getAbilities().instabuild
                && level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            spawnAtLocation(ModItems.TANK_SPAWN_EGG.get());
        }
    }

    /** How big it blows up (Fx.tankBlast), and how long its burnt-out wreck stands smoking before it's gone (ticks). */
    public static final float WRECK_BLAST = 2.6F;
    public static final int WRECK_TICKS = 60;

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (level().isClientSide) {
            // the wreck smoulders: smoke from it, now and then a lick of flame
            Vec3 c = getBoundingBox().getCenter();
            if (this.deathTime % 2 == 0) {
                level().addParticle(ParticleTypes.SMOKE, c.x + (this.random.nextDouble() - 0.5) * 3.0, c.y + 0.4,
                        c.z + (this.random.nextDouble() - 0.5) * 3.0, 0.0, 0.05, 0.0);
            }
            if (this.random.nextInt(6) == 0) {
                level().addParticle(ParticleTypes.FLAME, c.x + (this.random.nextDouble() - 0.5) * 2.5, c.y,
                        c.z + (this.random.nextDouble() - 0.5) * 2.5, 0.0, 0.02, 0.0);
            }
        } else if (this.deathTime >= WRECK_TICKS) {
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 1.5, 4.0);   // (its gun reaches well past its middle)
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ZOMBIE_ATTACK_IRON_DOOR;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("TurretYaw", this.turretYaw);
        tag.putFloat("GunPitch", this.gunPitch);
        tag.putInt("Reload", this.reload);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TurretYaw")) {
            this.turretYaw = this.turretYawO = tag.getFloat("TurretYaw");
            this.gunPitch = this.gunPitchO = tag.getFloat("GunPitch");
            this.reload = tag.getInt("Reload");
        }
    }

    // ------------------------------------------------------------------ GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // (nothing animated: the renderer turns the turret, the gun and the wheels, and runs the tracks)
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    /** For the egg and /summon: a fresh tank, facing {@code yaw}. */
    public static TankEntity create(ServerLevel level, Vec3 at, float yaw) {
        TankEntity tank = ModEntities.TANK.get().create(level);
        if (tank == null) {
            throw new IllegalStateException("tank");
        }
        tank.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        return tank;
    }
}
