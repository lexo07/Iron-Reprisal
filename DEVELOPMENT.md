# Working on Iron Reprisal

Iron Reprisal runs on Minecraft Java Edition 1.21.1 with NeoForge 21.1. Its mod ID is `iron_reprisal`. The stagger effect is `iron_reprisal:stagger`.

## Server settings

Open `serverconfig/iron_reprisal-server.toml` in your world folder. Durations are in ticks. At 20 ticks per second, one tick lasts 50 ms.

| Setting | Default | What it changes |
| --- | ---: | --- |
| `perfectTicks` | 4 | How long a perfect parry is possible after raising your guard |
| `parryTicks` | 7 | Total parry window, including the perfect parry |
| `followThroughTicks` | 5 | Protection against a flurry of hits after a parry |
| `missRecovery` | 10 | Time before you can parry again after a miss |
| `weaponReduction` | 0.6 | Fraction of a hit that a weapon blocks |
| `weaponStagger` | 15 | Stagger from a perfect weapon parry |
| `shieldStagger` | 30 | Stagger from a perfect shield parry |
| `shieldPulseRadius` | 5 | Reach of a perfect shield parry in blocks |
| `perfectFalls` | true | Whether you can parry a landing |

See [Rules.java](src/main/java/io/github/lexlavelock/ironreprisal/Rules.java) for the full list and allowed values.

## Camera and sound

To turn off camera movement, set `enabled` to `false` in `config/iron_reprisal/impact.json` on your client.

The default sounds use Minecraft’s sound events. To use your own recordings, set `archive` to the full path of a ZIP and `folder` to the sound directory inside it in `config/iron_reprisal/local-audio.json`. Missing Ogg files fall back to the default sounds.

## Modpack support

- Copy a [shield profile](src/main/resources/data/iron_reprisal/iron_reprisal/shields) into `data/<namespace>/iron_reprisal/shields/` in a data pack. Choose either an item or a tag. You can override the bash damage, reach, cooldown, knockback and stamina cost.
- Use the [item tags](src/main/resources/data/iron_reprisal/tags/item) to add weapons, exclude items or give a right-click ability priority over guarding.
- Add enemies that should resist stagger to [stagger_immune](src/main/resources/data/iron_reprisal/tags/entity_type/stagger_immune.json).
- A client mod can register an impact renderer with `Contact.setEffect`. Return `false` to use the default particles for a hit.

## Build a JAR

Use JDK 21. The included Gradle wrapper uses Gradle 8.14.3 and the build targets NeoForge 21.1.268.

To compile the integrations, put the Minecraft 1.21.1 NeoForge JARs for **EMF Compat Core**, **Hackers & Slashers**, **ParCool**, **Punchy**, **Spartan Shields Unofficial** and **Spartan Weaponry Unofficial** in `libs/`. These files stay out of the finished JAR. Players can use Iron Reprisal on its own.

| Platform | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux or macOS | `./gradlew build` |

If you already have the mods installed, pass the folder to Gradle with `-PmodsDir="/path/to/mods"` instead. The first build needs an internet connection to download Gradle and the development dependencies.

The JAR appears in `build/libs/`. The build runs `testGuard` to check parry timing and recovery, and `checkMod` to verify the mod ID, version, resources and left- and right-handed Punchy tracks.
