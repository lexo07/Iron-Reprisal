# Iron Reprisal settings and setup

Iron Reprisal runs on Minecraft Java Edition 1.21.1 with NeoForge 21.1. Its mod ID is `iron_reprisal`. The stagger effect is `iron_reprisal:stagger`.

## Client settings

Start Minecraft once, then open `config/iron_reprisal-client.toml`. Each player can choose their own display settings.

| Setting | Default | What it changes |
| --- | ---: | --- |
| `combatCrosshair` | true | Turn off to use the vanilla crosshair. |
| `shotPreview` | true | Show the path and landing point of a bow or crossbow shot. |
| `guardMeter` | true | Show the three shield icons and the built-in stamina bar. |
| `bracketScale` | 1.0 | Adjust the width of the brackets without changing which enemies you can hit. |
| `showReachNumber` | false | Show your reach in blocks. |
| `unarmedCrosshair` | true | Use the melee crosshair when fighting bare-handed. |
| `crosshairShake` | true | Move the crosshair slightly on impact. Camera movement has a separate switch. |
| `stunStars` | true | Show three gold stars above a stunned mob. |
| `dazedPose` | true | Let stunned mobs sway and lower their heads. |
| `mobAttackGlint` | true | Show the warning glint with HnS Integration. |
| `mobWarningVolume` | 0.4 | Change the warning volume. Use 0 to mute it or 1 for full volume. |

### Shot guide

The guide estimates the center shot, including bow draw, arrow drop, water drag and projectile speed bonuses from Gilded Fate. A loaded firework uses its average fuse time. Multishot shows the middle shot. Weapons that replace vanilla launch physics may land elsewhere.

### Attack warnings

With HnS Integration, a four-point glint brightens on a mob’s hand just before it strikes. The server’s `particles` setting must be on.

Warning sounds are at least 700 ms apart at 20 ticks per second. Warnings that repeat within 1.6 seconds play more softly. Your own parries keep their normal volume.

### Camera and sound

To turn off camera movement, set `enabled` to `false` in `config/iron_reprisal/impact.json`.

The [combat sounds](src/main/resources/IRON-REPRISAL-SOUNDS.txt) ship with the mod. To use a local sound pack, set `enabled` to `true` in `config/iron_reprisal/local-audio.json`. Set `archive` to the full path of the ZIP and `folder` to its sound directory. Missing files use the included sounds. Set `enabled` to `false` to switch back.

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

## Build a JAR

Use JDK 21. The included Gradle wrapper uses Gradle 8.14.3 and the build targets NeoForge 21.1.268.

To compile the integrations, put the Minecraft 1.21.1 NeoForge JARs for **EMF Compat Core**, **Hackers & Slashers**, **ParCool**, **Punchy**, **Spartan Shields Unofficial** and **Spartan Weaponry Unofficial** in `libs/`. These files stay out of the finished JAR. Players can use Iron Reprisal on its own.

For a build that supports both Hackers & Slashers versions, put beta 4 and HnScript in the mods folder and pass the beta 3 JAR separately with `-PotherHns="/path/to/hackersandslashers-2.0-beta3.jar"`. Each adapter compiles against its own move definitions. With only one version available, Gradle builds just that adapter. Install only one version of Hackers & Slashers in the game.

| Platform | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux or macOS | `./gradlew build` |

If you already have the mods installed, pass the folder to Gradle with `-PmodsDir="/path/to/mods"` instead. The first build needs an internet connection to download Gradle and the development dependencies.

The standalone build produces `build/libs/iron-reprisal-neoforge-1.21.1-1.0.2.jar`. The build runs `testGuard` to check parry timing, guard recovery, quick releases, overlapping hits, stamina and swing geometry. `checkMod` verifies the mod ID, version, icon, 96 × 96 parry, warning and stun sprites, the bundled sound bank and the timing of left- and right-handed Punchy bashes.

For the Ember & Iron pack, pass `-PcombatPack=true`. HnS Integration uses the 2.x version range. Install just one build. Remove older versions of Ember & Iron Local Effects to see the built-in particles.
