# Iron Reprisal settings and setup

Iron Reprisal runs on Minecraft Java Edition 1.21.1 with NeoForge 21.1. Its mod ID is `iron_reprisal`. The stagger effect is `iron_reprisal:stagger`.

## Client settings

Open **Mods → Iron Reprisal → Config → Client settings** or edit `config/iron_reprisal-client.toml` after your first launch. These settings apply to your own view.

| Setting | Default | What it changes |
| --- | ---: | --- |
| `combatCrosshair` | true | Turn off to restore the vanilla crosshair, even during a block. The shot guide has its own switch. |
| `swingBars` | true | Show swing width, cooldown and charge on either side of the center mark. |
| `barEnds` | ARROWS | Pick `ARROWS`, `LINES` or `OFF`. This changes the end markers only. |
| `impactFeedback` | true | Show red hit and damage flashes and white guard pulses. |
| `contactSparks` | true | Show sparks when a weapon or shield stops a hit. Sound stays on. |
| `shotPreview` | true | Show the path and landing point of a bow or crossbow shot. |
| `guardMeter` | true | Show guard points when you carry a shield. Without ParCool, this also shows the built-in stamina bar. |
| `bracketScale` | 1.0 | Adjust the width of the swing bars without changing which enemies you can hit. |
| `showReachNumber` | false | Show your reach in blocks. |
| `unarmedCrosshair` | true | Use the melee crosshair when fighting bare-handed. |
| `crosshairShake` | true | Move the crosshair slightly on impact. Camera movement has a separate switch. |
| `stunStars` | true | Show three gold stars above a stunned mob. |
| `dazedPose` | true | Let stunned mobs lower their arms and head. |
| `mobAttackGlint` | true | Show the warning glint with HnS Integration. |
| `mobWarningVolume` | 0.4 | Change the warning volume. Use 0 to mute it or 1 for full volume. |

### Shot guide

The guide estimates the center shot, including bow draw, arrow drop, water drag and projectile speed bonuses from Gilded Fate. A loaded firework uses its average fuse time. Multishot shows the middle shot. Weapons that replace vanilla launch physics may land elsewhere.

### Attack warnings

With HnS Integration, a four-point glint brightens on a mob’s hand just before it strikes. The server’s `particles` setting must be on.

Warning sounds are at least 700 ms apart at 20 ticks per second. Warnings that repeat within 1.6 seconds play more softly. Your own parries keep their normal volume.

### Camera and sound

To turn off camera movement, set `enabled` to `false` in `config/iron_reprisal/impact.json`.

Iron Reprisal includes its own [combat sounds](src/main/resources/IRON-REPRISAL-SOUNDS.txt). If you used a local sound pack before, check `config/iron_reprisal/local-audio.json`. Set `enabled` to `true` to hear it again. A value of `false` selects the included sounds.

To use a local ZIP or JAR, point `archive` to the file on your computer. Set `folder` to the directory **inside** the archive that contains the Ogg files. Use forward slashes in both paths. Leave the archive outside the mods folder. Restart Minecraft and look for `Iron Reprisal loaded` in `logs/latest.log`.

| Action | Filenames in the local archive |
| --- | --- |
| Block | `block_1.ogg` through `block_5.ogg` |
| Parry | `parry_1.ogg` through `parry_6.ogg` |
| Perfect parry with a weapon | `perfect_tool_1.ogg` through `perfect_tool_6.ogg` |
| Perfect parry with a shield | `perfect_shield_1.ogg` through `perfect_shield_5.ogg` |
| Fall parry | `fall_parry.ogg` |

The game chooses from the available files for each action. Metal shield bashes also use block sounds 2 through 5. Actions with no matching files keep their included sounds. The local archive stays on your computer.

## Server settings

Open `serverconfig/iron_reprisal-server.toml` in your world folder. Durations are in ticks. At 20 ticks per second, one tick lasts 50 ms.

| Setting | Default | What it changes |
| --- | ---: | --- |
| `perfectTicks` | 4 | How long a perfect parry is possible after raising your guard |
| `parryTicks` | 7 | Total parry window, including the perfect parry |
| `followThroughTicks` | 5 | Protection against a flurry of hits after a parry |
| `missRecovery` | 10 | Time before you can parry again after a miss |
| `missStamina` | 10 | Stamina points spent when a parry window expires without a hit |
| `blockStaminaPercent` | 20 | Percent of maximum stamina spent on each normal block |
| `holdStaminaPerSecond` | 5 | Percent of maximum stamina spent per second of sustained blocking |
| `breakTicks` | 15 | Lockout before guard points start recovering after a break |
| `guardPointRecoveryTicks` | 40 | Time with guard lowered to recover one shield |
| `vanillaSwingCone` | true | Let missed swings catch one visible monster when HnS is absent |
| `weaponReduction` | 0.6 | Fraction of a hit that a weapon blocks |
| `weaponStagger` | 15 | Stagger from a perfect weapon parry |
| `shieldStagger` | 30 | Stagger from a perfect shield parry |
| `shieldPulseRadius` | 5 | Reach of a perfect shield parry in blocks |
| `perfectFalls` | true | Whether you can parry a landing |

See [Rules.java](src/main/java/io/github/lexlavelock/ironreprisal/Rules.java) for the full list and allowed values.

## Modpack support

- Copy a [shield profile](src/main/resources/data/iron_reprisal/iron_reprisal/shields) into `data/<namespace>/iron_reprisal/shields/` in a data pack. Choose either an item or a tag. You can override the bash damage, reach, cooldown, knockback and stamina cost.
- Use the [item tags](src/main/resources/data/iron_reprisal/tags/item) to add weapons, exclude items or give a right-click ability priority over guarding.
- Add enemies that should resist stagger to [stagger_immune](src/main/resources/data/iron_reprisal/tags/entity_type/stagger_immune.json).
- A client mod can register an impact renderer with `Contact.setEffect`. Return `false` to use the default particles for a hit.

## Two-handed weapons

The demo uses **Spartan Weaponry Unofficial**, **Punchy** and **Hackers & Slashers beta 4** with custom weapon assignments. Iron Reprisal reads the fighting style and handedness from Hackers & Slashers. Keep your offhand empty.

With Punchy and beta 4, two-handed weapons that use the mace, battleaxe or glaive idle also use a two-handed grip at rest. Their attack animations still come from Hackers & Slashers.

**Beta 4** uses HnScript. Check the item's existing combat definition before adding a new one. The definition needs to match the item or its tag and assign a two-handed style.

**Beta 3** uses item tags. To try the same iron greatsword in an existing 1.21.1 data pack, add this file at `data/hackersandslashers/tags/item/greatsword.json`.

```json
{
  "replace": false,
  "values": ["spartan_weaponry_unofficial:iron_greatsword"]
}
```

Reload the data pack with `/reload`. Equip the greatsword, clear your offhand and hold **Guard Only**. This assigns HnS’s greatsword moves to the item as well as its grip.

If the weapon still uses one hand, check its fighting style in Hackers & Slashers and make sure the offhand is empty. Iron Reprisal follows the position of both hands during a guard. The third-person grip adjustment applies to flat item models. Weapons with custom 3D models keep their own placement.

## Build a JAR

Use JDK 21. The included Gradle wrapper uses Gradle 8.14.3 and the build targets NeoForge 21.1.268.

To compile the integrations, put the Minecraft 1.21.1 NeoForge JARs for **EMF Compat Core**, **Hackers & Slashers**, **ParCool**, **Player Animation Library**, **Punchy**, **Spartan Shields Unofficial** and **Spartan Weaponry Unofficial** in `libs/`. These files stay out of the finished JAR. Players can use Iron Reprisal on its own.

For a build that supports both Hackers & Slashers versions, put beta 4 and HnScript in the mods folder and pass the beta 3 JAR separately with `-PotherHns="/path/to/hackersandslashers-2.0-beta3.jar"`. Each adapter compiles against its own move definitions. With only one version available, Gradle builds just that adapter. Install only one version of Hackers & Slashers in the game.

| Platform | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux or macOS | `./gradlew build` |

If you already have the mods installed, pass the folder to Gradle with `-PmodsDir="/path/to/mods"` instead. The first build needs an internet connection to download Gradle and the development dependencies.

The standalone build produces `build/libs/iron-reprisal-neoforge-1.21.1-1.0.6.jar`. The build runs `testGuard` to check parry timing, guard recovery, quick releases, overlapping hits, stamina, swing geometry crosshair spacing, spark motion, guard recoil and stun recovery. `checkMod` verifies the mod ID, version, icon, mixin classes, particle textures, sound files and the timing of left- and right-handed Punchy bashes.

For the Ember & Iron pack, pass `-PcombatPack=true`. HnS Integration uses the 2.x version range. Install just one build. Remove older versions of Ember & Iron Local Effects to see the built-in particles.
