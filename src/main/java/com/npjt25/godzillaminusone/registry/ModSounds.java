package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, GodzillaMinusOne.MODID);

    /** Lookup by event name, used by animation sound keyframes (e.g. "godzilla.step"). */
    public static final Map<String, RegistryObject<SoundEvent>> BY_NAME = new HashMap<>();

    // (his idle growls, by turns: GodzillaEntity.nextIdle. These, and all of those below that say so, are from the owner's second
    // sound pack, each for the moment it's named for: tools/import_moment_sounds.py)
    public static final RegistryObject<SoundEvent> GODZILLA_IDLE_1 = register("godzilla.idle_1");
    public static final RegistryObject<SoundEvent> GODZILLA_IDLE_2 = register("godzilla.idle_2");
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR = register("godzilla.roar");
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR2 = register("godzilla.roar2");
    public static final RegistryObject<SoundEvent> GODZILLA_EMERGE = register("godzilla.emerge");
    public static final RegistryObject<SoundEvent> GODZILLA_DEATH = register("godzilla.death");
    public static final RegistryObject<SoundEvent> GODZILLA_STEP = register("godzilla.step");
    public static final RegistryObject<SoundEvent> GODZILLA_STOMP = register("godzilla.stomp");
    public static final RegistryObject<SoundEvent> GODZILLA_ATTACK = register("godzilla.attack");
    public static final RegistryObject<SoundEvent> GODZILLA_HURT = register("godzilla.hurt");
    public static final RegistryObject<SoundEvent> GODZILLA_RADIATION = register("godzilla.radiation");
    public static final RegistryObject<SoundEvent> GODZILLA_CHARGE = register("godzilla.charge");
    public static final RegistryObject<SoundEvent> GODZILLA_FULL_CHARGE = register("godzilla.full_charge");
    public static final RegistryObject<SoundEvent> GODZILLA_INHALE = register("godzilla.inhale");
    public static final RegistryObject<SoundEvent> GODZILLA_ATOMIC_BLAST = register("godzilla.atomic_blast");
    public static final RegistryObject<SoundEvent> GODZILLA_BITE = register("godzilla.bite");
    /**
     * Godzilla Minus Zero's own (the mod author's), all played by his animations' sound keyframes
     * (tools/make_minus_zero_animations.py): charged again as his plates light up the second time, his second beam
     * firing, and the plate at the tip of his tail punching up for his tail strike.
     */
    public static final RegistryObject<SoundEvent> MINUS_ZERO_CHARGED_2ND_TIME = register("godzilla_minus_zero.charged_2nd_time");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_2ND_FIRE_BEAM = register("godzilla_minus_zero.2nd_fire_beam");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_DORSAL_FIN_PUNCH_UP = register("godzilla_minus_zero.dorsal_fin_punch_up");
    /**
     * Godzilla's tail whip (the mod author's: godzilla_tail_whip.ogg), Minus One's and Minus Zero's, his tail strike's
     * and his old spin's too: the rush of it coming round, then its crack 1.05 s in ({@link #TAIL_WHIP_CRACK}).
     */
    public static final RegistryObject<SoundEvent> GODZILLA_TAIL_WHIP = register("godzilla.tail_whip");
    /**
     * Godzilla Minus Zero's underwater intimidation display: the owner's recording (mono), the same in parts cut at its
     * quiet stretches (for a player who comes along after it's begun: entity.IntimidationAudio), and his closing one.
     */
    public static final RegistryObject<SoundEvent> MINUS_ZERO_INTIMIDATION = register("godzilla_minus_zero_intimidation");
    public static final java.util.List<RegistryObject<SoundEvent>> MINUS_ZERO_INTIMIDATION_PARTS = java.util.List.of(
            register("godzilla_minus_zero_intimidation_part_1"), register("godzilla_minus_zero_intimidation_part_2"),
            register("godzilla_minus_zero_intimidation_part_3"), register("godzilla_minus_zero_intimidation_part_4"),
            register("godzilla_minus_zero_intimidation_part_5"), register("godzilla_minus_zero_intimidation_part_6"));
    public static final RegistryObject<SoundEvent> MINUS_ZERO_INTIMIDATION_END = register("godzilla_minus_zero_intimidation_end");
    /** Seconds into godzilla.tail_whip that its crack comes (its loudest). */
    public static final double TAIL_WHIP_CRACK = 1.05;
    /** Roars for listeners 200+ blocks away (GodzillaEntity.broadcastRoar picks one per listener, alternating). */
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR_FAR = register("godzilla.roar_far");
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR_FAR2 = register("godzilla.roar_far2");
    public static final RegistryObject<SoundEvent> SHINDEN_ENGINE = register("shinden.engine");
    public static final RegistryObject<SoundEvent> SHINDEN_GUN = register("shinden.gun");
    public static final RegistryObject<SoundEvent> NAVAL_MINE_EXPLODE = register("naval_mine.explode");
    public static final RegistryObject<SoundEvent> NUKE_ALARM = register("nuke.alarm");
    /** The air-raid siren's wail (the alarm recording, heard far off). */
    public static final RegistryObject<SoundEvent> AIR_RAID_SIREN = register("siren.air_raid");
    public static final RegistryObject<SoundEvent> ODO_AMBIENT = register("odo.ambient");
    public static final RegistryObject<SoundEvent> ODO_ROAR = register("odo.roar");
    public static final RegistryObject<SoundEvent> ODO_BITE = register("odo.bite");
    public static final RegistryObject<SoundEvent> ODO_STOMP = register("odo.stomp");
    public static final RegistryObject<SoundEvent> ODO_STEP = register("odo.step");
    public static final RegistryObject<SoundEvent> ODO_HURT = register("odo.hurt");
    public static final RegistryObject<SoundEvent> ODO_DEATH = register("odo.death");
    public static final RegistryObject<SoundEvent> ODO_ROAR_FAR = register("odo.roar_far");
    public static final RegistryObject<SoundEvent> ODO_SPOTTED = register("odo.spotted");
    public static final RegistryObject<SoundEvent> ODO_SPAWN = register("odo.spawn");
    public static final RegistryObject<SoundEvent> ODO_NUKED = register("odo.nuked");
    // King Ghidorah (his sound pack; named for when each plays)
    // (the second pack's)
    public static final RegistryObject<SoundEvent> GODZILLA_EAT_MINE = register("godzilla.eat_mine");
    public static final RegistryObject<SoundEvent> GODZILLA_MINE_SNARL = register("godzilla.mine_snarl");
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR_BEFORE_TAKAO = register("godzilla.roar_before_takao");
    public static final RegistryObject<SoundEvent> GODZILLA_ROAR_AFTER_TAKAO = register("godzilla.roar_after_takao");
    /** The atomic breath's blast, the other one: by turns with GODZILLA_ATOMIC_BLAST (Blasts.nuclear). */
    public static final RegistryObject<SoundEvent> GODZILLA_ATOMIC_BLAST_2 = register("godzilla.atomic_blast_2");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_BITE = register("godzilla_minus_zero.bite");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_SCRATCH = register("godzilla_minus_zero.scratch");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_ROAR_2 = register("godzilla_minus_zero.roar_2");
    public static final RegistryObject<SoundEvent> MINUS_ZERO_ROAR_3 = register("godzilla_minus_zero.roar_3");
    public static final RegistryObject<SoundEvent> NUKE_EXPLODE = register("nuke.explode");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_ROAR_2 = register("king_ghidorah.roar_2");
    /** His roars, to whoever's 250 blocks off or more (KingGhidorahEntity.roarOut). */
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_ROAR_FAR = register("king_ghidorah.roar_far");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_ANTI_GRAVITY_BEAM = register("king_ghidorah.anti_gravity_beam");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_FLY_LIFT = register("king_ghidorah.fly_lift");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_KNOCKBACK_HURT = register("king_ghidorah.knockback_hurt");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_STAND_UP = register("king_ghidorah.stand_up");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_HEAD_REGROWS = register("king_ghidorah.head_regrows");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_TRANSFORM_G = register("king_ghidorah.transform_g");
    public static final RegistryObject<SoundEvent> G_GHIDORAH_HEADS_TRANSFORM = register("g_ghidorah.heads_transform");
    public static final RegistryObject<SoundEvent> G_GHIDORAH_ROAR = register("g_ghidorah.roar");
    public static final RegistryObject<SoundEvent> G_GHIDORAH_DEATH = register("g_ghidorah.death");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_WING_SPAN_ROAR = register("king_ghidorah.wing_span_roar");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_ENTRANCE_ROAR = register("king_ghidorah.entrance_roar");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_IDLE = register("king_ghidorah.idle");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_HURT = register("king_ghidorah.hurt");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_DEATH = register("king_ghidorah.death");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_BITE = register("king_ghidorah.bite");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_GRAVITY_BEAM = register("king_ghidorah.gravity_beam");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_FLYING = register("king_ghidorah.flying");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_FOOTSTEP_1 = register("king_ghidorah.footstep_1");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_FOOTSTEP_2 = register("king_ghidorah.footstep_2");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_FOOTSTEP_3 = register("king_ghidorah.footstep_3");
    // (and the mod's own, for his entrance)
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_RUMBLE = register("king_ghidorah.rumble");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_EARTH_CRACK = register("king_ghidorah.earth_crack");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_WING_SPREAD = register("king_ghidorah.wing_spread");
    // (his storm's, and what he does with it. None of them has a sound of its own yet: sounds.json has others of the mod's and
    // the game's standing in for each; docs/v0.2.0/storm/README.md)
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_CLOUD_BURST = register("king_ghidorah.cloud_burst");
    public static final RegistryObject<SoundEvent> KING_GHIDORAH_HEAVY_LANDING = register("king_ghidorah.heavy_landing");
    public static final RegistryObject<SoundEvent> STORM_THUNDER = register("king_ghidorah.storm_thunder");
    public static final RegistryObject<SoundEvent> STORM_STRIKE = register("king_ghidorah.storm_strike");
    public static final RegistryObject<SoundEvent> STORM_WIND = register("king_ghidorah.storm_wind");
    public static final RegistryObject<SoundEvent> STORM_AMBIENCE = register("king_ghidorah.storm_ambience");
    public static final RegistryObject<SoundEvent> SHINSEI_MARU_GUN = register("shinsei_maru.gun");
    public static final RegistryObject<SoundEvent> SHINSEI_MARU_MOTOR = register("shinsei_maru.motor");

    // The Kawanishi H8K2 "Emily" (made by tools/make_emily_assets.py)
    public static final RegistryObject<SoundEvent> EMILY_ENGINE_START = register("emily_engine_start");
    public static final RegistryObject<SoundEvent> EMILY_IDLE = register("emily_idle");
    public static final RegistryObject<SoundEvent> EMILY_ACCELERATION = register("emily_acceleration");
    public static final RegistryObject<SoundEvent> EMILY_TAKEOFF = register("emily_takeoff");
    public static final RegistryObject<SoundEvent> EMILY_FLIGHT = register("emily_flight");
    public static final RegistryObject<SoundEvent> EMILY_SHUTDOWN = register("emily_shutdown");
    public static final RegistryObject<SoundEvent> EMILY_WATER_SPLASH = register("emily_water_splash");
    public static final RegistryObject<SoundEvent> EMILY_WATER_LANDING = register("emily_water_landing");
    public static final RegistryObject<SoundEvent> EMILY_WIND = register("emily_wind");
    // Godzilla Minus Zero after her (made by tools/make_emily_chase_sounds.py; entity.EmilyChaseController says when)
    public static final RegistryObject<SoundEvent> EMILY_CHASE_RUMBLE = register("emily_chase_rumble");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_SURFACE = register("emily_chase_surface");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_BREACH = register("emily_chase_breach");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_CASCADE = register("emily_chase_cascade");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_CHEST = register("emily_chase_chest");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_SWIM = register("emily_chase_swim");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_LUNGE = register("emily_chase_lunge");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_SNAP = register("emily_chase_snap");
    public static final RegistryObject<SoundEvent> EMILY_CHASE_RECOVERY = register("emily_chase_recovery");

    // The IJN Takao (her own sounds still to come: sounds.json has the game's own standing in for each: docs/v0.2.0/takao)
    public static final RegistryObject<SoundEvent> TAKAO_ENGINE_START = register("takao_engine_start");
    public static final RegistryObject<SoundEvent> TAKAO_ENGINE_IDLE = register("takao_engine_idle");
    public static final RegistryObject<SoundEvent> TAKAO_ENGINE_CRUISE = register("takao_engine_cruise");
    public static final RegistryObject<SoundEvent> TAKAO_ENGINE_FULL = register("takao_engine_full");
    public static final RegistryObject<SoundEvent> TAKAO_ENGINE_SHUTDOWN = register("takao_engine_shutdown");
    public static final RegistryObject<SoundEvent> TAKAO_WATER_WAKE = register("takao_water_wake");
    public static final RegistryObject<SoundEvent> TAKAO_SHIP_HORN = register("takao_ship_horn");
    public static final RegistryObject<SoundEvent> TAKAO_TURRET_ROTATION = register("takao_turret_rotation");
    public static final RegistryObject<SoundEvent> TAKAO_CANNON_ELEVATION = register("takao_cannon_elevation");
    public static final RegistryObject<SoundEvent> TAKAO_CANNON_FIRE = register("takao_cannon_fire");
    public static final RegistryObject<SoundEvent> TAKAO_CANNON_RELOAD = register("takao_cannon_reload");
    public static final RegistryObject<SoundEvent> TAKAO_SHELL_IMPACT = register("takao_shell_impact");
    public static final RegistryObject<SoundEvent> TAKAO_WATER_IMPACT = register("takao_water_impact");
    public static final RegistryObject<SoundEvent> TAKAO_METAL_DAMAGE = register("takao_metal_damage");
    public static final RegistryObject<SoundEvent> TAKAO_ALARM = register("takao_alarm");
    public static final RegistryObject<SoundEvent> TAKAO_SINKING = register("takao_sinking");
    public static final RegistryObject<SoundEvent> TAKAO_AMMO_EXPLOSION = register("takao_ammo_explosion");
    public static final RegistryObject<SoundEvent> TAKAO_ATOMIC_DESTRUCTION = register("takao_atomic_destruction");

    // Ghidorah's (the one-headed wyvern's) own sound pack: a set is taken in turn (GhidorahEntity.inTurn)
    public static final RegistryObject<SoundEvent> GHIDORAH_BITE = register("ghidorah.bite");
    public static final RegistryObject<SoundEvent> GHIDORAH_ENTRANCE_ROAR = register("ghidorah.entrance_roar");
    public static final List<RegistryObject<SoundEvent>> GHIDORAH_FLIGHT_IDLE = set("ghidorah.flight_idle", 2);
    public static final List<RegistryObject<SoundEvent>> GHIDORAH_IDLE = set("ghidorah.idle", 2);
    public static final RegistryObject<SoundEvent> GHIDORAH_LIGHTNING_FIRE = register("ghidorah.lightning_fire");
    public static final RegistryObject<SoundEvent> GHIDORAH_ROAR_TAKE_OFF = register("ghidorah.roar_take_off");
    public static final RegistryObject<SoundEvent> GHIDORAH_ROAR = register("ghidorah.roar");
    public static final List<RegistryObject<SoundEvent>> GHIDORAH_STEP = set("ghidorah.step", 4);
    public static final List<RegistryObject<SoundEvent>> GHIDORAH_STRUGGLE = set("ghidorah.struggle", 2);
    /** The tank's main gun. */
    public static final RegistryObject<SoundEvent> TANK_FIRE = register("tank.fire");

    /** A set of sounds, {@code name}_1 to {@code name}_{@code n}. */
    private static List<RegistryObject<SoundEvent>> set(String name, int n) {
        List<RegistryObject<SoundEvent>> sounds = new java.util.ArrayList<>();
        for (int i = 1; i <= n; i++) {
            sounds.add(register(name + "_" + i));
        }
        return List.copyOf(sounds);
    }

    private static RegistryObject<SoundEvent> register(String name) {
        RegistryObject<SoundEvent> sound = SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(GodzillaMinusOne.id(name)));
        BY_NAME.put(name, sound);
        return sound;
    }

    private ModSounds() {
    }
}
