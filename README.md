# Emberlord Soul Reaper

OrangeMC custom weapon plugin for Paper 1.21.5+, built with Java 21.

## Weapon and abilities
Damage values are health points (20 HP = 10 hearts).

- Normal hit: 28 HP
- Soul Slash: adds 16 HP when its 3.5-second cooldown is ready
- Soul Pull: pulls nearby living entities within 8 blocks and deals 16 HP; 12-second cooldown
- Reaper's Mark: sneak + right-click while aiming at the actual entity under the crosshair within 20 blocks. Marks it for 10 seconds; hits against that target add 20 HP. 18-second cooldown
- Infernal Awakening: press F / swap hands with the weapon in the main hand. Grants Strength II, Speed II and Fire Resistance for 12 seconds, plus 12 HP per weapon hit. 45-second cooldown
- Soul Harvest: a kill with the weapon in the main hand restores 8 HP and 4 hunger points; 5-second cooldown

All hit bonuses together can produce 76 HP against a marked target before armor, protection, absorption, or other server damage modifiers.

## Command
`/ocw give <player> emberlord_soul_reaper 1`

The target must be online. The command requires operator permission.

## Controls
- Attack: base damage and Soul Slash passive
- Right-click: Soul Pull
- Sneak + right-click: Reaper's Mark
- F / swap hands: Infernal Awakening
- Kill with the weapon in main hand: Soul Harvest

## GitHub build
1. Upload all files and folders in this ZIP to the root of your repository.
2. Keep `.github/workflows/build.yml` at that exact path.
3. Open Actions and wait for **Build Emberlord Soul Reaper** to finish.
4. Download the `EmberlordSoulReaper` artifact from a successful run and extract it to get `EmberlordSoulReaper.jar`.

## Install
Upload the JAR to the server's `plugins` folder and restart Paper.

## SKCrates
Configure a console reward command:
`ocw give %player% emberlord_soul_reaper 1`

Confirm the correct player placeholder for your installed SKCrates version; replace `%player%` if necessary. Do not include a leading slash in a console command.

## Notes
- The item uses the vanilla Netherite Hoe model; it does not include a custom scythe model or resource pack.
- Teammate exclusion checks Bukkit scoreboard teams. A separate factions/team plugin may need custom integration.
- Cooldowns and marks are kept in memory and reset on server restart.
