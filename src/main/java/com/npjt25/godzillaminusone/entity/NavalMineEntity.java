package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Naval mine (goji:mine_spawn). Floats on water and can be leashed and towed. Hitting it by hand (or with a tool)
 * only rocks it, and a few hits knock it loose into its item. Anything else that hurts it (an arrow, an explosion,
 * Godzilla's footsteps, his radiation...) sets it off, and so does a Remote Detonator pointed at it.
 *
 * <p>Caught in Godzilla Minus One's jaws (his head up out of the water as he swims: GodzillaEntity#catchMine), it's held
 * there, between his teeth: nothing of his sets it off (his radiation, his heat, his blows), anything else does (a round
 * from the Shinsei Maru's gun, an arrow, a Remote Detonator...), and goes off in his mouth (GodzillaEntity#mouthMineBlast).
 */
public class NavalMineEntity extends Mob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.mine.idle");
    /** Hits that knock it loose into its item (one in creative). */
    public static final int HITS_TO_PICK_UP = 4;
    /** Hits further apart than this start the count again. */
    private static final int HIT_MEMORY = 60;

    private static final EntityDataAccessor<Integer> DATA_WOBBLE = SynchedEntityData.defineId(NavalMineEntity.class, EntityDataSerializers.INT);
    /** The Godzilla holding it in his jaws (his entity id), or -1. */
    private static final EntityDataAccessor<Integer> DATA_HOLDER = SynchedEntityData.defineId(NavalMineEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private boolean detonated;
    private boolean shot;
    private int hits;
    private int lastHitTick;

    public NavalMineEntity(EntityType<? extends NavalMineEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 3.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_WOBBLE, 0);
        this.entityData.define(DATA_HOLDER, -1);
    }

    /** Whether it's held in a Godzilla's jaws. */
    public boolean isHeld() {
        return this.entityData.get(DATA_HOLDER) >= 0;
    }

    /** The Godzilla holding it in his jaws, or null. */
    @Nullable
    public GodzillaEntity holder() {
        int id = this.entityData.get(DATA_HOLDER);
        return id >= 0 && level().getEntity(id) instanceof GodzillaEntity godzilla && godzilla.isAlive() ? godzilla : null;
    }

    /** Caught in {@code godzilla}'s jaws (GodzillaEntity#catchMine): it goes where his mouth goes. */
    public void hold(GodzillaEntity godzilla) {
        this.entityData.set(DATA_HOLDER, godzilla.getId());
        setNoGravity(true);
        removeAllEffects();         // (his radiation: whatever it had of it is gone, and no more takes)
        setDeltaMovement(Vec3.ZERO);
        followMouth(godzilla);
    }

    /** Let go of (spat out, or dropped): it floats free again, still live. */
    public void release() {
        this.entityData.set(DATA_HOLDER, -1);
        setNoGravity(false);
    }

    private void followMouth(GodzillaEntity godzilla) {
        Vec3 centre = godzilla.mouthMineCentre();
        setPos(centre.x, centre.y - getBbHeight() / 2.0, centre.z);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    /** Ticks left of the rocking after a hit (for the renderer). */
    public int getWobble() {
        return this.entityData.get(DATA_WOBBLE);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && getWobble() > 0) {
            this.entityData.set(DATA_WOBBLE, getWobble() - 1);
        }
        if (isHeld()) {
            GodzillaEntity godzilla = holder();
            if (godzilla != null && (level().isClientSide || godzilla.heldMine() == this)) {
                followMouth(godzilla);
            } else if (!level().isClientSide) {
                release();      // (he's gone, or has let go)
            }
        }
    }

    /** In his jaws, his radiation takes no hold on it (it's what would set it off: he holds it till it's shot). */
    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return !isHeld() && super.canBeAffected(effect);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || isRemoved()) {
            return false;
        }
        GodzillaEntity holder = holder();
        if (holder != null && (source.getEntity() == holder || source.getDirectEntity() == holder)) {
            return false; // (in his jaws: nothing of his sets it off, only someone else's shot)
        }
        if (source.getDirectEntity() instanceof Player player && source.getEntity() == player) {
            // Mined by hand: it rocks with a clank, and a few hits knock it loose.
            if (level().isClientSide) {
                return true;
            }
            this.hits = this.tickCount - this.lastHitTick > HIT_MEMORY ? 1 : this.hits + 1;
            this.lastHitTick = this.tickCount;
            this.entityData.set(DATA_WOBBLE, 10);
            playSound(SoundEvents.CHAIN_HIT, 1.0F, 0.7F);
            boolean creative = player.getAbilities().instabuild;
            if (creative || this.hits >= HITS_TO_PICK_UP) {
                playSound(SoundEvents.CHAIN_BREAK, 1.0F, 0.7F);
                if (!creative && level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                    spawnAtLocation(new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get()));
                }
                discard();
            }
            return true;
        }
        return super.hurt(source, amount);
    }

    /** Sets it off (with a Remote Detonator, or anything else), blaming {@code by}. */
    public void detonate(@Nullable Entity by) {
        if (level() instanceof ServerLevel level && !this.detonated) {
            this.detonated = true;
            GodzillaEntity holder = holder();
            if (holder != null) {
                holder.mouthMineBlast(this, by);    // (in his jaws: his upper jaw blown off; the blast spares him)
            }
            Blasts.navalMine(level, position(), this, by, holder);
            discard();
        }
    }

    /** Whether it was a player shooting it that set it off (not a Remote Detonator, nor a blast). */
    public boolean wasShot() {
        return this.shot;
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel && !this.detonated) {
            this.shot = source.getEntity() instanceof Player && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION);
            detonate(source.getEntity());
            return;
        }
        super.die(source);
    }

    // It's a lump of steel: it doesn't cry out when it's hit.
    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get());
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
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
    public boolean isPushedByFluid() {
        return !isHeld() && super.isPushedByFluid();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
