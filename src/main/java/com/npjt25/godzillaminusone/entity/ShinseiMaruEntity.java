package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.menu.ShinseiMaruMenu;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * The Shinsei Maru: the small, run-down wooden minesweeper (a converted fishing boat) from the film, built to clear
 * the sea of the war's magnetic mines (model: tools/make_props.py): 15.4 blocks long and 3.2 across, a high raked bow,
 * an open foredeck, a narrow wheelhouse and cabin with side passages either side of it and a railed roof platform, a
 * thin mast, a low aft working area with the machine gun on a raised platform, and a low open stern.
 *
 * <ul>
 *   <li>Two places to man: right-click her after part (the gun platform and the stern, or her from astern) to take
 *       the machine gun; anywhere else to take the wheel, inside the wheelhouse behind its forward windows (W/S
 *       throttle, A/D steer; flat out she makes {@link #MAX_SPEED} blocks a tick, as fast as Godzilla swims after
 *       her) and drop the naval mines.</li>
 *   <li>The Type 93 13 mm machine gun points aft and swings {@link #GUN_ARC} degrees either way: its gunner aims it by
 *       looking (going round its pedestal behind it as it turns) and fires by holding right-click
 *       (client.ShinseiMaruControls). A round sets off a naval mine it hits.</li>
 *   <li>Sneak and right-click to open her mine hold ({@link #MINE_SLOTS} slots, naval mines only; right-clicking her
 *       with a naval mine in hand loads it too). The helmsman drops one over the stern with the "Vehicle Action" key
 *       (R): it floats there, and goes off when Godzilla comes near.</li>
 *   <li>Her decks are solid ({@link ShinseiMaruPart}s tiling her whole length and beam at each deck's height: the
 *       foredeck, the side passages, the wheelhouse and cabin up to its roof, the aft working deck, the gun platform,
 *       the low stern), and whoever stands on them is carried along as she moves and turns. Her own box covers all of
 *       her (Minecraft only looks at a multipart entity's parts where its own box is), so she does her own collisions
 *       with blocks, along her hull; anything she moves into (or that finds itself inside her) is pushed out, onto her
 *       deck if it's nearly up there.</li>
 *   <li>Boarding ladders on both sides, just aft of the cabin, and one up the back of the cabin to its roof: walk (or
 *       swim) into one to climb it, sneak to hold on.</li>
 *   <li>Her crew stand at their stations: the helmsman at the wheel, the gunner behind the gun. Getting off, the
 *       helmsman steps out of the wheelhouse door onto her starboard side deck; the gunner stays where he stood.</li>
 *   <li>Full ahead: once she's been flat out for a second with the helm holding W, the helmsman letting go of the wheel
 *       (sneaking) goes straight to the gun (if it's free) and she holds her course, full ahead, with nobody at the
 *       wheel ({@link #isCruising}), so he can man the gun as she runs. Taking the wheel again ends it; so does her
 *       running aground or into something, or nobody being aboard her for {@link #CRUISE_ALONE} ticks.</li>
 *   <li>Afloat she sits steady at the surface: no bobbing of her own. (Physics Mod moves every entity it draws on its
 *       own waves, client side: its EntityOcean, mixed into all entities, applied as they're drawn. So where its ocean
 *       runs she's carried on them as a vanilla boat is, on screen, and nothing here fights it; her decks stay level.)</li>
 *   <li>Under way her motor runs (client.ShinseiMaruSounds): quiet, a little louder and higher as she picks up
 *       speed, fading out as she stops; her exhaust smokes, and she throws up a bow wave and a wake.</li>
 *   <li>Hit her like a boat to knock her back into her item (with her mines); explosions and Godzilla wreck her.</li>
 * </ul>
 */
public class ShinseiMaruEntity extends Entity implements GeoEntity {
    public static final int MINE_SLOTS = 9;
    /** Flat out she's as fast as Godzilla swimming after something. */
    public static final double MAX_SPEED = GodzillaEntity.SWIM_TOP_SPEED;
    private static final double REVERSE_SPEED = MAX_SPEED * 0.3;
    private static final double ACCELERATION = 0.01;
    /** The most she turns in a tick (degrees: flat out, the wheel hard over); more is her being put somewhere else. */
    private static final float MAX_TURN = 10.0F;
    /** Her keel sits this far below the waterline. */
    public static final double DRAFT = 0.7;

    // Where things are on her (blocks: to starboard, up, forward of her middle), as tools/make_props.py builds her
    // (it measures from her bow: forward of her middle is 7.7 less that).
    /** The helmsman stands at the wheel, inside the wheelhouse, close behind its forward windows. */
    public static final Vec3 HELM = new Vec3(0.0, 1.15, 3.2);
    /** Where the gun turns and tilts (on its barrel's axis), and pivot to muzzle. */
    public static final Vec3 GUN_PIVOT = new Vec3(0.0, 2.7, -4.05);
    public static final double BARREL = 1.56;
    /**
     * Where the gunner stands with the gun pointing dead astern: on its platform, behind it, at its grips. As it turns
     * he goes round its pedestal with it, always behind it ({@link #gunnerStation}).
     */
    public static final Vec3 GUNNER = new Vec3(0.0, 1.5, -3.05);
    /** Where a dropped mine goes in: this far forward of her middle (astern of her transom). */
    public static final double STERN = -8.6;
    /** Half her beam where she's widest, her bow and her transom (blocks from her middle). */
    public static final double BEAM = 1.6;
    public static final double BOW = 7.7;
    public static final double TRANSOM = -7.7;
    /** Her decks' heights above her keel: the main deck (her side passages), the open foredeck, the aft working deck, the gun platform, the low stern, the wheelhouse roof. */
    public static final double DECK = 1.15;
    public static final double FOREDECK = 1.3;
    public static final double AFT_DECK = 1.1;
    public static final double GUN_DECK = 1.5;
    public static final double STERN_DECK = 0.95;
    public static final double ROOF = 3.15;
    /** The wheelhouse and cabin: its fore and aft ends (forward of her middle). */
    public static final double WHEELHOUSE_FORE = 3.9;
    public static final double WHEELHOUSE_AFT = -1.1;
    /**
     * Half the cabin's width as it's solid: narrower than it's drawn (1.125), leaving her side passages room enough for
     * whoever walks them (they brush its sides).
     */
    public static final double CABIN_HALF = 0.7;
    /** Her gun platform, fore and aft (forward of her middle), and half its width. */
    public static final double PLATFORM_FORE = -2.7;
    public static final double PLATFORM_AFT = -4.9;
    public static final double PLATFORM_HALF = 1.0;
    /** The boarding ladders, port and starboard: how far forward of her middle. */
    public static final double LADDER = -1.75;
    /** The ladder up the back of the cabin to its roof: how far to starboard (it's port of the middle). */
    public static final double ROOF_LADDER = -0.45;
    /** Where the helmsman gets off: out of the wheelhouse door, onto her starboard side deck. */
    public static final Vec3 DOOR = new Vec3(1.35, 1.15, -0.25);
    /** The mouth of her exhaust pipe, beside the back of the cabin: where its smoke comes from. */
    public static final Vec3 EXHAUST = new Vec3(0.75, 4.5, -1.45);

    /** How far the gun swings either side of dead astern, and up and down (degrees). */
    public static final float GUN_ARC = 135.0F;
    private static final float GUN_UP = 45.0F;
    private static final float GUN_DOWN = 15.0F;
    private static final float GUN_DAMAGE = 10.0F;
    private static final double GUN_RANGE = 96.0;
    private static final int GUN_COOLDOWN = 4;

    private static final EntityDataAccessor<Float> DATA_GUN_YAW = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GUN_PITCH = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_MINES = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WOBBLE = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DAMAGE = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.FLOAT);
    /** The entity id of whoever took the gun (-1: nobody chose it). */
    private static final EntityDataAccessor<Integer> DATA_GUNNER = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.INT);
    /**
     * Her heading, exactly (the game's own packets send it to 1.4 degrees, which would shift her decks a little on
     * everyone's screen), and how far she turned and moved in her last tick (to keep her where the server has her).
     */
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TURN = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> DATA_MOTION = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.VECTOR3);
    /** Whether her engine is running: the helm (or the autopilot) asking for way, ahead or astern. */
    private static final EntityDataAccessor<Boolean> DATA_ENGINE = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.BOOLEAN);
    /** Holding her course full ahead with nobody at the wheel. */
    private static final EntityDataAccessor<Boolean> DATA_CRUISE = SynchedEntityData.defineId(ShinseiMaruEntity.class, EntityDataSerializers.BOOLEAN);
    /** A click this far astern of her middle (or from there: the gun platform and the stern) takes the gun. */
    public static final double GUN_STATION = -2.6;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Her hull and decks, bow to stern (to starboard, forward of her middle, width, deck height above the keel). */
    private final ShinseiMaruPart[] parts = makeParts();
    private final SimpleContainer mines = new SimpleContainer(MINE_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return isMine(stack);
        }
    };
    private double speed;
    private float deltaRotation;
    // with nobody at the wheel: a throttle and wheel set by the game tests and the in-game checks (0, 0: none)
    private float autoThrottle;
    private float autoTurn;
    /** (Server) how long she's been flat out with the helm holding her so (more than {@link #FULL_AHEAD}: full ahead). */
    private int fullAheadTicks;
    /** (Server) cruising: how long nobody's been aboard her, and how long she's been stopped by something. */
    private int cruiseAlone;
    private int cruiseStuck;
    /** (Server) the helmsman who let go of the wheel full ahead, to go to the gun next tick. */
    @Nullable
    private java.util.UUID toGun;
    /** (Client) whether this side was steering her last tick (taking the wheel of her cruising: flat out at once). */
    private boolean steeredLast;
    /** Ticks flat out before she'll hold her course without a helmsman. */
    private static final int FULL_AHEAD = 20;
    /** Cruising, nobody aboard her this long: she slows to a stop. */
    public static final int CRUISE_ALONE = 200;
    private int lastShot = -GUN_COOLDOWN;

    // where the server last said she was (everyone but the helmsman: see tickLerp)
    private boolean lerpPending;
    private boolean yawPending;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    // where she was at the end of her last tick
    @Nullable
    private Vec3 lastTickPos;
    private float lastTickYaw;

    /**
     * Her decks as tiles, bow to stern: the foredeck (narrowing into her bow), the side passages beside the cabin, the
     * wheelhouse and cabin (up to its roof), the aft working deck, the gun platform and the low stern. Each is a square
     * box (Minecraft's boxes never turn), small enough, and overlapping its neighbours enough, that whichever way she
     * heads the decks have no gap anyone could fall through, and stick out past her sides by little. (The last of them
     * is right astern: a click there takes the gun.)
     */
    private ShinseiMaruPart[] makeParts() {
        List<ShinseiMaruPart> list = new ArrayList<>();
        tiles(list, 5.9, 7.0, 0.55, FOREDECK, 0.8);                                  // her foredeck, into her bow
        tiles(list, WHEELHOUSE_FORE, 5.9, 1.15, FOREDECK, 1.0);                      // the foredeck
        tiles(list, WHEELHOUSE_AFT, WHEELHOUSE_FORE, 1.5, DECK, 1.0);                // her side passages
        tiles(list, WHEELHOUSE_AFT, WHEELHOUSE_FORE, CABIN_HALF, ROOF, 0.6);         // the wheelhouse and cabin
        tiles(list, PLATFORM_FORE, WHEELHOUSE_AFT, 1.5, AFT_DECK, 1.0);              // the aft working deck
        tiles(list, PLATFORM_AFT, PLATFORM_FORE, 1.5, AFT_DECK, 1.0);                // (beside the gun platform)
        tiles(list, PLATFORM_AFT, PLATFORM_FORE, PLATFORM_HALF, GUN_DECK, 0.75);     // the gun platform
        tiles(list, TRANSOM, PLATFORM_AFT, 1.3, STERN_DECK, 1.0);                    // her low stern
        return list.toArray(new ShinseiMaruPart[0]);
    }

    /**
     * Her half-width at the top of her hull, {@code forward} of her middle (tools/make_props.py's half_beam): a narrow
     * pointed nose, rounded shoulders, most of her width through her middle, drawn in a little to her square stern.
     */
    public static double halfBeam(double forward) {
        double d = BOW - forward;   // (from her bow)
        if (d < 1.8) {
            return 0.06 + 1.04 * Math.max(0.0, d) / 1.8;
        } else if (d < 4.8) {
            return 1.1 + 0.48 * (d - 1.8) / 3.0;
        } else if (d < 11.0) {
            return BEAM;
        }
        return BEAM - 0.32 * Math.min(1.0, (d - 11.0) / 4.4);
    }

    /** Covers forward {@code aft} to {@code fore}, {@code half} each side, up to {@code top}, in tiles of about {@code size}. */
    private void tiles(List<ShinseiMaruPart> list, double aft, double fore, double half, double top, double size) {
        int along = Math.max(1, (int) Math.ceil((fore - aft) / size));
        int across = Math.max(1, (int) Math.ceil(2.0 * half / size));
        double df = (fore - aft) / along;
        double ds = 2.0 * half / across;
        float width = (float) (Math.max(df, ds) * 1.12);
        for (int i = along - 1; i >= 0; i--) {
            for (int j = 0; j < across; j++) {
                list.add(new ShinseiMaruPart(this, -half + ds * (j + 0.5), aft + df * (i + 0.5), width, top));
            }
        }
    }

    public ShinseiMaruEntity(EntityType<? extends ShinseiMaruEntity> type, Level level) {
        super(type, level);
        // (her parts take the ids after hers, here and on every client: see setId)
        setId(getId());
        this.noCulling = true; // her mast and gun reach outside her box
        this.mines.addListener(container -> {
            if (!level().isClientSide) {
                this.entityData.set(DATA_MINES, countMines());
            }
        });
    }

    /** How badly she's been knocked about just now (0: not at all; over 40, she's broken up). */
    public float damage() {
        return this.entityData.get(DATA_DAMAGE);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_GUN_YAW, 0.0F);
        this.entityData.define(DATA_GUN_PITCH, 0.0F);
        this.entityData.define(DATA_MINES, 0);
        this.entityData.define(DATA_WOBBLE, 0);
        this.entityData.define(DATA_DAMAGE, 0.0F);
        this.entityData.define(DATA_GUNNER, -1);
        this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_TURN, 0.0F);
        this.entityData.define(DATA_MOTION, new Vector3f());
        this.entityData.define(DATA_ENGINE, false);
        this.entityData.define(DATA_CRUISE, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_YAW.equals(key)) {
            this.yawPending = true;
        }
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(id + i + 1);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public ShinseiMaruPart[] getParts() {
        return this.parts;
    }

    /**
     * For the game tests and the in-game checks (server side): steers her with nobody at the wheel, as a helmsman's
     * keys would (throttle 1 ahead, -1 astern; turn 1 to port, -1 to starboard); 0, 0 stops her where she is.
     */
    public void autopilot(float throttle, float turn) {
        this.autoThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.autoTurn = Mth.clamp(turn, -1.0F, 1.0F);
        if (throttle == 0.0F && turn == 0.0F) {
            this.speed = 0.0;
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
    }

    /** Puts her deck tiles where they belong on her as she now lies (each tick does this; the game tests too). */
    public void placeParts() {
        for (ShinseiMaruPart part : this.parts) {
            part.follow();
        }
    }

    public static boolean isMine(ItemStack stack) {
        return stack.is(ModItems.NAVAL_MINE_SPAWN_EGG.get());
    }

    // ------------------------------------------------------------------ state for the renderer

    /** Where the gun points: degrees either side of dead astern (positive to starboard... as her yaw goes). */
    public float getGunYaw() {
        return this.entityData.get(DATA_GUN_YAW);
    }

    /** The gun's tilt: negative is up (like a player's pitch). */
    public float getGunPitch() {
        return this.entityData.get(DATA_GUN_PITCH);
    }

    /** Naval mines in her hold (the rack on deck shows up to three). */
    public int getMinesAboard() {
        return this.entityData.get(DATA_MINES);
    }

    public int getWobble() {
        return this.entityData.get(DATA_WOBBLE);
    }

    public SimpleContainer getMines() {
        return this.mines;
    }

    private int countMines() {
        int n = 0;
        for (int i = 0; i < this.mines.getContainerSize(); i++) {
            ItemStack stack = this.mines.getItem(i);
            if (isMine(stack)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    /** A point on her: {@code local} = (to starboard, up, forward) blocks. */
    public Vec3 at(Vec3 local) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        Vec3 starboard = new Vec3(-forward.z, 0.0, forward.x);
        return position().add(starboard.scale(local.x)).add(0.0, local.y, 0.0).add(forward.scale(local.z));
    }

    /** Which way the gun points, in the world. */
    public Vec3 gunDirection() {
        return Vec3.directionFromRotation(getGunPitch(), getYRot() + 180.0F + getGunYaw());
    }

    public Vec3 muzzle() {
        return at(GUN_PIVOT).add(gunDirection().scale(BARREL));
    }

    // ------------------------------------------------------------------ crew

    /** The one at the gun: whoever took it, or (when nobody chose it) the second aboard. */
    @Nullable
    private Entity gunStation() {
        int id = this.entityData.get(DATA_GUNNER);
        for (Entity passenger : getPassengers()) {
            if (passenger.getId() == id) {
                return passenger;
            }
        }
        return getPassengers().size() > 1 ? getPassengers().get(1) : null;
    }

    /** The helmsman: whoever is aboard and not at the gun. */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        Entity gun = gunStation();
        for (Entity passenger : getPassengers()) {
            if (passenger != gun && passenger instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /** Who works the gun: whoever is in the gunner's seat (the helmsman has the wheel and the mines, not the gun). */
    @Nullable
    public Player getGunner() {
        return gunStation() instanceof Player gunner ? gunner : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        boolean helmsman = passenger == getControllingPassenger();
        super.removePassenger(passenger);
        if (passenger.getId() == this.entityData.get(DATA_GUNNER)) {
            this.entityData.set(DATA_GUNNER, -1);
        }
        // the helmsman letting go of the wheel full ahead: she holds her course, and he goes to the gun
        if (helmsman && !level().isClientSide && this.fullAheadTicks >= FULL_AHEAD && isAfloat() && passenger instanceof Player player
                && player.isAlive() && !player.isSpectator() && !isRemoved()) {
            startCruise();
            if (gunStation() == null) {
                this.toGun = player.getUUID();
            }
        }
        if (helmsman) {
            this.fullAheadTicks = 0;
        }
    }

    /** (Server) she holds her course full ahead with nobody at the wheel (see the class notes). */
    public void startCruise() {
        this.speed = MAX_SPEED;
        this.autoThrottle = 1.0F;
        this.autoTurn = 0.0F;
        this.cruiseAlone = 0;
        this.cruiseStuck = 0;
        this.entityData.set(DATA_CRUISE, true);
    }

    /** (Server) her cruise over: the autopilot off, and she slows to a stop. */
    private void endCruise() {
        if (this.entityData.get(DATA_CRUISE)) {
            this.entityData.set(DATA_CRUISE, false);
            this.autoThrottle = 0.0F;
            this.autoTurn = 0.0F;
        }
    }

    /** Whether she's holding her course full ahead with nobody at the wheel. */
    public boolean isCruising() {
        return this.entityData.get(DATA_CRUISE);
    }

    /** For the game tests: how long she's been flat out under the helm (ticks). */
    public int fullAheadTicks() {
        return this.fullAheadTicks;
    }

    /** (Server) a tick of full ahead: whether she's flat out under the helm, her cruise, and the helmsman off to the gun. */
    private void tickCruise(Vec3 moved) {
        LivingEntity helmsman = getControllingPassenger();
        if (helmsman != null) {
            endCruise();
            boolean flatOut = helmsman.zza > 0.0F && moved.horizontalDistance() >= MAX_SPEED * 0.85;
            int was = this.fullAheadTicks;
            this.fullAheadTicks = flatOut ? this.fullAheadTicks + 1 : Math.max(0, this.fullAheadTicks - 2);
            if (was < FULL_AHEAD && this.fullAheadTicks >= FULL_AHEAD && helmsman instanceof Player player) {
                player.displayClientMessage(Component.translatable("message.godzillaminusone.shinsei_maru.full_ahead"), true);
            }
        }
        if (this.toGun != null) {
            Player player = level().getPlayerByUUID(this.toGun);
            this.toGun = null;
            if (player != null && player.isAlive() && !player.isPassenger() && player.distanceToSqr(this) < 16.0 * 16.0
                    && gunStation() == null && player.startRiding(this)) {
                this.entityData.set(DATA_GUNNER, player.getId());
                player.displayClientMessage(Component.translatable("message.godzillaminusone.shinsei_maru.cruising"), true);
            }
        }
        if (!isCruising() || helmsman != null) {
            return;
        }
        boolean aboard = !getPassengers().isEmpty() || !standingOnDeck().isEmpty();
        this.cruiseAlone = aboard ? 0 : this.cruiseAlone + 1;
        this.cruiseStuck = moved.horizontalDistance() < MAX_SPEED * 0.25 ? this.cruiseStuck + 1 : 0;
        if (this.cruiseAlone > CRUISE_ALONE || this.cruiseStuck > 40 || !isAfloat()) {
            endCruise();
        }
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) {
            return;
        }
        // they stand at their stations (shouldRiderSit): feet on the deck
        Vec3 seat = at(passenger == gunStation() ? gunnerStation(aimYaw(passenger)) : HELM);
        move.accept(passenger, seat.x, seat.y, seat.z);
        // the crew turn with her
        passenger.setYRot(passenger.getYRot() + this.deltaRotation);
        passenger.setYHeadRot(passenger.getYHeadRot() + this.deltaRotation);
    }

    /**
     * Where the gunner stands with the gun turned {@code gunYaw} degrees from dead astern: behind it, at its grips, on
     * the far side of its pedestal from where it points (on her, as {@link #at} takes it).
     */
    public static Vec3 gunnerStation(float gunYaw) {
        double reach = GUN_PIVOT.z - GUNNER.z;   // (negative: he's forward of the pivot with it pointing astern)
        double a = gunYaw * Mth.DEG_TO_RAD;
        // (the gun points (to starboard, forward) = (-sin a, -cos a): he's the other way from its pivot)
        return new Vec3(GUN_PIVOT.x - reach * Math.sin(a), GUNNER.y, GUN_PIVOT.z - reach * Math.cos(a));
    }

    @Override
    public double getPassengersRidingOffset() {
        return DECK;
    }

    /**
     * Getting off: the helmsman steps out of the wheelhouse door onto her starboard side deck ({@link #DOOR}); the
     * gunner stays where he stood, behind the gun. (Asked once they're off her: which station they had, by where they
     * stand.)
     */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (forwardOf(passenger.position()) < GUN_STATION) {
            Vec3 at = at(new Vec3(sideOf(passenger.position()), GUN_DECK, forwardOf(passenger.position())));
            return new Vec3(at.x, at.y + 0.01, at.z);
        }
        Vec3 door = at(DOOR);
        return new Vec3(door.x, door.y + 0.01, door.z);
    }

    /** Her helmsman stands at the wheel and her gunner behind the gun (Forge: drawn standing, not sitting). */
    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            if (player instanceof ServerPlayer serverPlayer) {
                openHold(serverPlayer);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (isMine(held) && !hasPassenger(player)) {
            // loading a mine by hand
            if (!level().isClientSide) {
                ItemStack one = held.copyWithCount(1);
                if (this.mines.addItem(one).isEmpty()) {
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    playSound(SoundEvents.CHAIN_PLACE, 1.0F, 0.8F);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return board(player, forwardOf(player.position()) < GUN_STATION);
    }

    /** A click on one of her parts: the stern takes the gun, the rest the wheel. */
    InteractionResult interactFromPart(ShinseiMaruPart part, Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || isMine(player.getItemInHand(hand)) && !hasPassenger(player)) {
            return interact(player, hand);
        }
        return board(player, part.forward < GUN_STATION);
    }

    /** Takes the gun (if it's free) or the wheel (if that's free); otherwise the other station. */
    private InteractionResult board(Player player, boolean wantsGun) {
        if (!canAddPassenger(player) || hasPassenger(player)) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        boolean gunFree = gunStation() == null;
        boolean wheelFree = getControllingPassenger() == null;
        boolean gun = wantsGun ? gunFree : !wheelFree && gunFree;
        if (!player.startRiding(this)) {
            return InteractionResult.PASS;
        }
        if (gun) {
            this.entityData.set(DATA_GUNNER, player.getId());
        }
        return InteractionResult.CONSUME;
    }

    /** How far forward of her middle a point is (negative: astern). */
    public double forwardOf(Vec3 point) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        return (point.x - getX()) * forward.x + (point.z - getZ()) * forward.z;
    }

    /** How far to starboard of her centreline a point is (negative: to port). */
    public double sideOf(Vec3 point) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        return -(point.x - getX()) * forward.z + (point.z - getZ()) * forward.x;
    }

    private void openHold(ServerPlayer player) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, p) -> new ShinseiMaruMenu(id, inventory, this.mines, this),
                Component.translatable("container.godzillaminusone.shinsei_maru")));
    }

    /** For the hold's screen: still close enough to reach her. */
    public boolean canReachHold(Player player) {
        return isAlive() && player.distanceToSqr(this) < 12.0 * 12.0;
    }

    // ------------------------------------------------------------------ weapons

    /** How far round from dead astern the gun turns for {@code shooter} looking where they are, as far as it goes. */
    private float aimYaw(Entity shooter) {
        return Mth.clamp(Mth.wrapDegrees(shooter.getYRot() - (getYRot() + 180.0F)), -GUN_ARC, GUN_ARC);
    }

    /** Points the gun where {@code shooter} is looking, as far as it goes. */
    private void aimGun(Entity shooter) {
        this.entityData.set(DATA_GUN_YAW, aimYaw(shooter));
        this.entityData.set(DATA_GUN_PITCH, Mth.clamp(shooter.getXRot(), -GUN_UP, GUN_DOWN));
    }

    /** For the game tests: points the gun (degrees from dead astern, its tilt: negative up), as a gunner would. */
    public void pointGun(float yaw, float pitch) {
        this.entityData.set(DATA_GUN_YAW, Mth.clamp(yaw, -GUN_ARC, GUN_ARC));
        this.entityData.set(DATA_GUN_PITCH, Mth.clamp(pitch, -GUN_UP, GUN_DOWN));
    }

    /** A click on the gun: one 13 mm round, if it's ready. */
    public void fireGun(Player shooter) {
        if (shooter != getGunner()) {
            return;
        }
        aimGun(shooter);
        fireGun(shooter, false);
    }

    /** One round where the gun points (for the game tests, {@code force} skips the rate of fire). */
    public boolean fireGun(@Nullable Entity shooter, boolean force) {
        if (!(level() instanceof ServerLevel level) || (!force && this.tickCount - this.lastShot < GUN_COOLDOWN && this.tickCount >= this.lastShot)) {
            return false;
        }
        this.lastShot = this.tickCount;
        Vec3 dir = gunDirection();
        Vec3 from = muzzle();
        Vec3 to = from.add(dir.scale(GUN_RANGE));
        BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() != HitResult.Type.MISS) {
            to = wall.getLocation();
        }
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, this, from, to, Blasts.downToFeet(new AABB(from, to).inflate(1.0)),
                e -> !e.is(this) && !hasPassenger(e) && e.isAlive() && e.isPickable() && !e.isSpectator());
        if (hit != null) {
            // (from the boat, not by hand: a naval mine it hits goes off rather than being knocked loose)
            hit.getEntity().hurt(ModDamageTypes.source(level, ModDamageTypes.MACHINE_GUN, this, shooter), GUN_DAMAGE);
        }
        level.playSound(null, from.x, from.y, from.z, ModSounds.SHINSEI_MARU_GUN.get(), SoundSource.NEUTRAL, 3.0F,
                0.95F + this.random.nextFloat() * 0.1F);
        float worldYaw = getYRot() + 180.0F + getGunYaw();
        ModNetwork.sendNear(level, from, 160.0, new FxPacket(FxPacket.Type.BOAT_GUN, from, worldYaw, getGunPitch()));
        return true;
    }

    /** The helmsman's "Drop Naval Mine" key: one mine from the hold over the stern. */
    public boolean dropMine(@Nullable Player helmsman) {
        if (!(level() instanceof ServerLevel level)) {
            return false;
        }
        for (int i = 0; i < this.mines.getContainerSize(); i++) {
            ItemStack stack = this.mines.getItem(i);
            if (!isMine(stack)) {
                continue;
            }
            NavalMineEntity mine = ModEntities.NAVAL_MINE.get().create(level);
            if (mine == null) {
                return false;
            }
            // (astern of her transom, on her centreline as she lies now: turning, the same, behind her stern)
            Vec3 stern = at(new Vec3(0.0, 0.0, STERN));
            // afloat, it goes in just under the surface; aground, onto the ground (put in the ground, it would be
            // crushed, and set off right behind her)
            double surface = waterSurface(stern.x, stern.z);
            stern = new Vec3(stern.x, Double.isNaN(surface) ? getY() + 0.5 : surface - 1.2, stern.z);
            Vec3 aft = Vec3.directionFromRotation(0.0F, getYRot() + 180.0F);
            mine.moveTo(stern.x, stern.y, stern.z, getYRot(), 0.0F);
            mine.setDeltaMovement(getDeltaMovement().scale(0.5).add(aft.scale(0.2)));
            level.addFreshEntity(mine);
            stack.shrink(1);
            this.mines.setChanged();
            level.playSound(null, stern.x, stern.y, stern.z, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 1.5F, 0.8F);
            return true;
        }
        if (helmsman != null) {
            helmsman.displayClientMessage(Component.translatable("message.godzillaminusone.shinsei_maru.no_mines"), true);
        }
        return false;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        // (from where she was at the end of her last tick: a helmsman's moves reach the server between its ticks)
        Vec3 before = this.lastTickPos != null ? this.lastTickPos : position();
        float yawBefore = this.lastTickPos != null ? this.lastTickYaw : getYRot();
        List<Entity> standing = standingOnDeck();
        tickLerp();
        this.deltaRotation = 0.0F;
        if (!isControlledByLocalInstance()) {
            this.steeredLast = false;
        }
        if (isControlledByLocalInstance()) {
            steer();
            stayAfloat();
            sail();
            if (this.horizontalCollision) {
                this.speed *= 0.5;
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        placeParts();
        float turned = Mth.wrapDegrees(getYRot() - yawBefore);
        Vec3 moved = position().subtract(before);
        // put somewhere else altogether (a command, say): that's not her moving, and nobody is carried along
        boolean jumped = moved.lengthSqr() > 16.0 || Math.abs(turned) > MAX_TURN;
        if (jumped) {
            turned = 0.0F;
            moved = Vec3.ZERO;
        }
        carry(standing, before, turned, moved);
        for (Entity entity : around()) {
            pushOut(entity);
            climbLadder(entity);
        }
        this.lastTickPos = position();
        this.lastTickYaw = getYRot();
        if (level().isClientSide) {
            smokeAndWake();
        } else {
            this.entityData.set(DATA_YAW, getYRot());
            this.entityData.set(DATA_TURN, turned);
            this.entityData.set(DATA_MOTION, new Vector3f((float) moved.x, (float) moved.y, (float) moved.z));
            this.entityData.set(DATA_ENGINE, throttle() != 0.0F);
            if (getWobble() > 0) {
                this.entityData.set(DATA_WOBBLE, getWobble() - 1);
            }
            if (this.entityData.get(DATA_DAMAGE) > 0.0F) {
                this.entityData.set(DATA_DAMAGE, Math.max(0.0F, this.entityData.get(DATA_DAMAGE) - 1.0F));
            }
            Player gunner = getGunner();
            if (gunner != null) {
                aimGun(gunner);
            }
            tickCruise(moved);
        }
    }

    /**
     * Who is on or around her (not aboard) that this side moves: the client its player, the server everything else
     * (players move themselves).
     */
    private List<Entity> around() {
        List<Entity> list = new ArrayList<>();
        for (Entity entity : level().getEntities(this, getBoundingBox().inflate(1.0, 1.0, 1.0),
                e -> !e.isPassenger() && !(e instanceof ShinseiMaruPart) && !e.noPhysics && !e.isSpectator())) {
            if (level().isClientSide ? entity instanceof Player player && player.isLocalPlayer() : !(entity instanceof Player)) {
                list.add(entity);
            }
        }
        return list;
    }

    /** Who is standing on her decks, to be carried along with her. */
    private List<Entity> standingOnDeck() {
        List<Entity> standing = new ArrayList<>();
        for (Entity entity : around()) {
            AABB feet = entity.getBoundingBox();
            for (ShinseiMaruPart part : this.parts) {
                AABB deck = part.getBoundingBox();
                if (feet.minY >= deck.maxY - 0.1 && feet.minY <= deck.maxY + 0.35 && feet.maxX > deck.minX && feet.minX < deck.maxX
                        && feet.maxZ > deck.minZ && feet.minZ < deck.maxZ) {
                    standing.add(entity);
                    break;
                }
            }
        }
        return standing;
    }

    /**
     * Moves those standing on her decks along with her: as far as she went, and round her middle ({@code before}) as
     * far as she turned. (A yaw a degrees greater turns (x, z) to (x cos a - z sin a, x sin a + z cos a): Minecraft's
     * yaw goes clockwise seen from above, from +z towards -x.)
     */
    private void carry(List<Entity> standing, Vec3 before, float turned, Vec3 moved) {
        if (standing.isEmpty() || moved.lengthSqr() < 1.0E-8 && Math.abs(turned) < 1.0E-4F) {
            return;
        }
        double cos = Math.cos(turned * Mth.DEG_TO_RAD);
        double sin = Math.sin(turned * Mth.DEG_TO_RAD);
        for (Entity entity : standing) {
            double rx = entity.getX() - before.x;
            double rz = entity.getZ() - before.z;
            double x = before.x + rx * cos - rz * sin + moved.x;
            double z = before.z + rx * sin + rz * cos + moved.z;
            entity.setPos(x, entity.getY() + moved.y, z);
            entity.setYRot(entity.getYRot() + turned);
            entity.setYHeadRot(entity.getYHeadRot() + turned);
        }
    }

    /**
     * Anything she has moved into (or that has got inside her) is pushed out of her decks: up onto the deck if its feet
     * are nearly up there, otherwise out over her side, whichever way is shortest.
     */
    private void pushOut(Entity entity) {
        for (int pass = 0; pass < 2; pass++) {
            for (ShinseiMaruPart part : this.parts) {
                AABB deck = part.getBoundingBox();
                AABB box = entity.getBoundingBox();
                if (!box.intersects(deck.deflate(0.001))) {
                    continue;
                }
                double up = deck.maxY - box.minY;
                if (up <= 0.75) {
                    entity.setPos(entity.getX(), deck.maxY, entity.getZ());
                    Vec3 v = entity.getDeltaMovement();
                    entity.setDeltaMovement(v.x, Math.max(0.0, v.y), v.z);
                    entity.setOnGround(true);
                    entity.resetFallDistance();
                    continue;
                }
                double east = deck.maxX - box.minX;
                double west = box.maxX - deck.minX;
                double south = deck.maxZ - box.minZ;
                double north = box.maxZ - deck.minZ;
                double least = Math.min(Math.min(east, west), Math.min(south, north)) + 0.01;
                if (least - 0.01 == east) {
                    entity.setPos(entity.getX() + least, entity.getY(), entity.getZ());
                } else if (least - 0.01 == west) {
                    entity.setPos(entity.getX() - least, entity.getY(), entity.getZ());
                } else if (least - 0.01 == south) {
                    entity.setPos(entity.getX(), entity.getY(), entity.getZ() + least);
                } else {
                    entity.setPos(entity.getX(), entity.getY(), entity.getZ() - least);
                }
            }
        }
    }

    /**
     * Her boarding ladders: up against one, in the water or on it, you climb it as you would a ladder (walking into it
     * climbs, sneaking holds on), up to her deck.
     */
    private void climbLadder(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        double dx = living.getX() - getX();
        double dz = living.getZ() - getZ();
        double f = dx * forward.x + dz * forward.z;
        double s = -dx * forward.z + dz * forward.x;
        double y = living.getY() - getY();
        double beam = halfBeam(LADDER);
        boolean side = Math.abs(f - LADDER) <= 0.6 && Math.abs(s) >= beam - 0.4 && Math.abs(s) <= beam + 1.0 && y >= -1.5 && y <= DECK + 0.5;
        boolean roof = Math.abs(s - ROOF_LADDER) <= 0.45 && f <= WHEELHOUSE_AFT + 0.1 && f >= WHEELHOUSE_AFT - 0.9
                && y >= AFT_DECK - 0.3 && y <= ROOF + 0.5;
        if (!side && !roof) {
            return;
        }
        living.resetFallDistance();
        Vec3 v = living.getDeltaMovement();
        double vy = living.isShiftKeyDown() ? Math.max(v.y, 0.0) : living.horizontalCollision ? 0.2 : Math.max(v.y, -0.15);
        living.setDeltaMovement(v.x, vy, v.z);
    }

    /**
     * Moves her by her momentum, colliding with blocks along her hull (her own box is much bigger than she is): if her
     * hull would run into something, she stops (and doesn't turn into it); aground, she rests on what's under her keel.
     */
    private void sail() {
        Vec3 v = getDeltaMovement();
        boolean grounded = solid(getX(), getY() - 0.05, getZ());
        if (grounded && v.y < 0.0) {
            v = new Vec3(v.x, 0.0, v.z);
        }
        setOnGround(grounded);
        Vec3 to = position().add(v);
        this.horizontalCollision = false;
        // (already stuck fast, say thrown up on a beach, she can work herself free)
        if ((v.x != 0.0 || v.z != 0.0 || this.deltaRotation != 0.0F) && hullBlocked(to.x, to.y, to.z, getYRot())
                && !hullBlocked(getX(), getY(), getZ(), getYRot() - this.deltaRotation)) {
            this.horizontalCollision = true;
            to = new Vec3(getX(), to.y, getZ());
            if (this.deltaRotation != 0.0F && hullBlocked(to.x, to.y, to.z, getYRot())) {
                setYRot(getYRot() - this.deltaRotation);
                this.deltaRotation = 0.0F;
            }
            setDeltaMovement(0.0, v.y, 0.0);
        }
        setPos(to.x, to.y, to.z);
    }

    /**
     * Whether her hull, set down at (x, y, z) heading {@code yaw}, would be in a solid block anywhere along it (her
     * sides and keel, below the water and above it; her cabin, up to its roof).
     */
    private boolean hullBlocked(double x, double y, double z, float yaw) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
        for (double f = TRANSOM; f <= BOW + 0.01; f += 1.0) {
            double half = halfBeam(f);
            for (double s : new double[] {-half, 0.0, half}) {
                for (double dy : new double[] {DRAFT - 0.4, DRAFT + 0.4, DECK + 0.3}) {
                    if (solid(x + forward.x * f - forward.z * s, y + dy, z + forward.z * f + forward.x * s)) {
                        return true;
                    }
                }
            }
            if (f >= WHEELHOUSE_AFT && f <= WHEELHOUSE_FORE) {
                for (double s : new double[] {-CABIN_HALF, CABIN_HALF}) {
                    if (solid(x + forward.x * f - forward.z * s, y + ROOF - 0.2, z + forward.z * f + forward.x * s)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean solid(double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        net.minecraft.world.level.block.state.BlockState state = level().getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        var shape = state.getCollisionShape(level(), pos);
        return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) > 0.25;  // (lily pads and carpets don't count)
    }

    /**
     * Client side: smoke from her exhaust pipe (a wisp now and then idling, more under way, thicker as she labours up to
     * speed), and under way her bow wave either side and the wash astern of her, as fast as she goes.
     */
    private void smokeAndWake() {
        Vec3 stack = at(EXHAUST);
        boolean running = isEngineRunning();
        if (running ? this.random.nextInt(3) != 0 : this.tickCount % 12 == 0 && getControllingPassenger() != null) {
            boolean thick = running && this.random.nextInt(5) == 0;
            level().addParticle(thick ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    stack.x + (this.random.nextDouble() - 0.5) * 0.15, stack.y, stack.z + (this.random.nextDouble() - 0.5) * 0.15,
                    0.0, running ? 0.09 : 0.04, 0.0);
        }
        double moved = Math.sqrt(Mth.square(getX() - this.xo) + Mth.square(getZ() - this.zo));
        if (moved < 0.06 || !isAfloat()) {
            return;
        }
        double fraction = Math.min(1.0, moved / MAX_SPEED);
        double water = waterSurface();
        Vec3 starboard = Vec3.directionFromRotation(0.0F, getYRot() + 90.0F);
        for (int side : new int[] {-1, 1}) {
            if (this.random.nextFloat() < 0.8F * fraction) {
                double f = 5.6 + this.random.nextDouble() * 0.8;
                Vec3 bow = at(new Vec3(side * (halfBeam(f) + 0.05), 0.0, f));
                Vec3 away = starboard.scale(side * (0.08 + 0.1 * fraction));
                level().addParticle(ParticleTypes.SPLASH, bow.x, water + 0.05, bow.z, away.x, 0.12 * fraction, away.z);
            }
            if (this.random.nextFloat() < 0.6F * fraction) {
                double f = TRANSOM + 1.0 + this.random.nextDouble() * 10.0;
                Vec3 along = at(new Vec3(side * (halfBeam(f) + 0.15), 0.0, f));
                level().addParticle(ParticleTypes.FISHING, along.x, water + 0.02, along.z, 0.0, 0.0, 0.0);
            }
        }
        for (int i = 0; i < 2; i++) {
            if (this.random.nextFloat() < fraction) {
                Vec3 wash = at(new Vec3((this.random.nextDouble() - 0.5) * 2.2, 0.0, TRANSOM - 0.4 - this.random.nextDouble() * 1.5));
                level().addParticle(this.random.nextBoolean() ? ParticleTypes.FISHING : ParticleTypes.SPLASH, wash.x, water + 0.05, wash.z,
                        0.0, 0.05, 0.0);
            }
        }
    }

    /** The helmsman's throttle (W ahead, S astern; the autopilot's with nobody at the wheel), as on the server. */
    private float throttle() {
        LivingEntity helmsman = getControllingPassenger();
        return helmsman != null ? helmsman.zza : this.autoThrottle;
    }

    /**
     * Whether her engine is running (the helm asking for way, ahead or astern), for her motor's sound: at once for the
     * helmsman, as the server has it for everyone else.
     */
    public boolean isEngineRunning() {
        return getControllingPassenger() instanceof Player helmsman && helmsman.isLocalPlayer()
                ? helmsman.zza != 0.0F : this.entityData.get(DATA_ENGINE);
    }

    /** The helmsman's throttle (W/S) and wheel (A/D). */
    private void steer() {
        LivingEntity helmsman = getControllingPassenger();
        if (level().isClientSide) {
            // (taking the wheel of her as she cruises: she's flat out already)
            if (!this.steeredLast && helmsman != null && isCruising()) {
                this.speed = MAX_SPEED;
            }
            this.steeredLast = true;
        }
        float forward = throttle();
        float turn = helmsman != null ? helmsman.xxa : this.autoTurn;
        double wanted = forward > 0.0F ? MAX_SPEED : forward < 0.0F ? -REVERSE_SPEED : 0.0;
        this.speed = forward != 0.0F ? approach(this.speed, wanted, ACCELERATION) : this.speed * 0.985;
        // the faster she goes, the better she answers the helm
        float rate = (float) (0.6 + 2.4 * Math.min(1.0, Math.abs(this.speed) / MAX_SPEED));
        this.deltaRotation = -turn * rate * (this.speed < -0.001 ? -1.0F : 1.0F);
        setYRot(getYRot() + this.deltaRotation);
        Vec3 heading = Vec3.directionFromRotation(0.0F, getYRot()).scale(this.speed);
        Vec3 v = getDeltaMovement();
        setDeltaMovement(Mth.lerp(0.3, v.x, heading.x), v.y, Mth.lerp(0.3, v.z, heading.z));
    }

    private static double approach(double value, double target, double step) {
        return value < target ? Math.min(value + step, target) : Math.max(value - step, target);
    }

    /** Afloat she rides with her keel {@link #DRAFT} below the surface; aground she grinds to a halt. */
    private void stayAfloat() {
        double surface = waterSurface();
        Vec3 v = getDeltaMovement();
        if (!Double.isNaN(surface)) {
            double vy = Mth.clamp((surface - DRAFT - getY()) * 0.25, -0.35, 0.35);
            setDeltaMovement(v.x, vy, v.z);
            resetFallDistance();
        } else {
            this.speed *= 0.6;
            setDeltaMovement(v.x * 0.6, onGround() ? 0.0 : v.y - 0.08, v.z * 0.6);
        }
    }

    /** Whether she's afloat (not aground). */
    public boolean isAfloat() {
        return !Double.isNaN(waterSurface());
    }

    /** The height of the water's surface under her middle, or NaN if she's not in water. */
    public double waterSurface() {
        return waterSurface(getX(), getZ());
    }

    /** The height of the water's surface at (x, z), around her waterline, or NaN if there's none. */
    private double waterSurface(double atX, double atZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x = Mth.floor(atX);
        int z = Mth.floor(atZ);
        for (int y = Mth.floor(getY() + DRAFT + 1.5); y >= Mth.floor(getY() - 1.0); y--) {
            FluidState fluid = level().getFluidState(pos.set(x, y, z));
            if (fluid.is(FluidTags.WATER)) {
                return y + fluid.getHeight(level(), pos);
            }
        }
        return Double.NaN;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpPending = true;
    }

    /**
     * Everyone but the helmsman: she goes where the server has her, not easing towards it as a boat does (which would
     * leave her blocks behind at speed). The server sends where she was at the end of its last tick, every tick, so
     * she's put a tick's worth of her motion on from there (and carries on so between updates): where she is on the
     * server, as near as can be told. Whoever walks her decks here has to be where the server has them on its deck,
     * or it takes them for walking into her and puts them back.
     */
    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            this.lerpPending = false;
            this.yawPending = false;
            syncPacketPositionCodec(getX(), getY(), getZ());
            return;
        }
        if (!level().isClientSide) {
            return; // (the server, her helmsman steering her: his moves put her where she is)
        }
        Vector3f motion = this.entityData.get(DATA_MOTION);
        if (this.lerpPending) {
            setPos(this.lerpX + motion.x(), this.lerpY + motion.y(), this.lerpZ + motion.z());
        } else if (motion.lengthSquared() > 0.0F) {
            setPos(getX() + motion.x(), getY() + motion.y(), getZ() + motion.z());
        }
        // (not turning, she's held to the heading the server has: nothing to drift from)
        float turn = this.entityData.get(DATA_TURN);
        setYRot((this.yawPending || turn == 0.0F ? this.entityData.get(DATA_YAW) : getYRot()) + turn);
        this.lerpPending = false;
        this.yawPending = false;
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean isPickable() {
        return false; // (her box is far bigger than she is: you click and hit her parts)
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false; // (her parts are her solid hull and decks)
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /**
     * Hits work like on a boat: she rocks, and enough of them (one in creative) knock her back into her item, with the
     * mines aboard. Explosions and Godzilla wreck her.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FIRE) || level().isClientSide || isRemoved()) {
            return !isInvulnerableTo(source) && !source.is(DamageTypeTags.IS_FIRE);
        }
        if (source.getEntity() != null && hasPassenger(source.getEntity())) {
            return false; // her own crew
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION) || source.getEntity() instanceof GodzillaEntity) {
            com.npjt25.godzillaminusone.GodzillaMinusOne.LOGGER.debug("Shinsei Maru {} wrecked by {} ({})", getId(), source.getMsgId(), source.getEntity());
            wreck();
            return true;
        }
        this.entityData.set(DATA_WOBBLE, 10);
        this.entityData.set(DATA_DAMAGE, this.entityData.get(DATA_DAMAGE) + amount * 10.0F);
        markHurt();
        boolean creative = source.getEntity() instanceof Player player && player.getAbilities().instabuild;
        if (creative || this.entityData.get(DATA_DAMAGE) > 40.0F) {
            ejectPassengers();
            if (!creative && level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                spawnAtLocation(ModItems.SHINSEI_MARU.get());
            }
            Containers.dropContents(level(), blockPosition(), this.mines);
            discard();
        }
        return true;
    }

    /** Smashed to matchwood: the crew are thrown in the water, the mines she carried float free. */
    private void wreck() {
        ejectPassengers();
        playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 2.0F, 0.6F);
        Containers.dropContents(level(), blockPosition(), this.mines);
        discard();
    }

    // ------------------------------------------------------------------ saving & GeckoLib

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.mines.fromTag(tag.getList("Mines", CompoundTag.TAG_COMPOUND));
        this.entityData.set(DATA_MINES, countMines());
        if (tag.getBoolean("Cruising")) {
            startCruise();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Mines", this.mines.createTag());
        tag.putBoolean("Cruising", isCruising());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // (the gun, the mines on deck and the rocking are posed by client/render/ShinseiMaruRenderer)
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
