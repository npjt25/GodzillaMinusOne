# The IJN Takao

How to get her, her keys and how she behaves are in the [README](../../../README.md#ijn-takao--heavy-cruiser).

## Trying her out

1. `/give @s godzillaminusone:takao`, find deep, open sea, and right-click the water. (Or `/summon godzillaminusone:takao`.)
2. Right-click her side. You're her captain, seen from behind her.
3. **R** for her engines, then hold **W** until the telegraph says FULL.
4. `/summon godzillaminusone:godzilla ~ ~ ~150` over the sea, off one side of her.
5. By hand: **G** once (manual), hold the **right mouse button** on him till the turrets read READY, then **Space**.
   By themselves: **G** again (automatic).

## In the game

Pictures from the automated in-game checks: on the left without shaders, on the right with Complementary Reimagined. The test
machine has no graphics card and draws the sea late, so parts of it are missing.

- **[Afloat](01_in_game_afloat.webp):** the V2.1 model as it is in the zip, at her waterline.
- **[Under way](02_in_game_under_way.webp):** full speed, her wake, her smoke, and walking her deck.
- **[Her guns](03_in_game_guns.webp):** the sights, a full broadside, a hit, and firing at night.
- **[Sinking](04_in_game_sinking.webp):** damaged, then going down over 30 seconds.
- **[Atomic breath](05_in_game_atomic_breath.webp):** Minus Zero's beam on her, and what follows.

## Sounds to supply

Each of these plays a sound of Minecraft's own for now. Send the recordings, or put them in
`src/main/resources/assets/godzillaminusone/sounds/` under these names and, in `sounds.json`, change that sound's
`{"name": "minecraft:…", "type": "event", …}` to `"godzillaminusone:takao_…"`. Mono, or the game can't place them in the world.

| File | What | Stand-in |
|---|---|---|
| `takao_engine_start.ogg` | Boilers and turbines starting | Beacon activating, slowed |
| `takao_engine_idle.ogg` | **Loop:** engines idling | Minecart, slowed |
| `takao_engine_cruise.ogg` | **Loop:** under way | Minecart |
| `takao_engine_full.ogg` | **Loop:** full speed | Minecart |
| `takao_engine_shutdown.ogg` | Engines running down | Beacon deactivating, slowed |
| `takao_water_wake.ogg` | **Loop:** water along the hull | Water |
| `takao_ship_horn.ogg` | Her horn | Raid horn, slowed |
| `takao_turret_rotation.ogg` | **Loop:** turrets training | Minecart from inside, slowed |
| `takao_cannon_elevation.ogg` | **Loop:** barrels rising | Minecart from inside |
| `takao_cannon_fire.ogg` | Two barrels firing | Explosion, slowed |
| `takao_cannon_reload.ogg` | Loaded: the breech closing | Iron door, slowed |
| `takao_shell_impact.ogg` | A shell hitting Godzilla or land | Explosion |
| `takao_water_impact.ogg` | A shell hitting the sea | Splash, slowed |
| `takao_metal_damage.ogg` | Her hull struck | Anvil, slowed |
| `takao_alarm.ogg` | Alarm bell | Bell |
| `takao_sinking.ogg` | Steel groaning as she goes down | Elder guardian, slowed |
| `takao_ammo_explosion.ogg` | Her magazines going up | Explosion, slowed |
| `takao_atomic_destruction.ogg` | Struck by atomic breath | Thunder, slowed |
