<h1 align="center"><img src="docs/iron-reprisal.png" width="744" alt="Iron Reprisal"></h1>

<p align="center">
  <a href="https://github.com/lexo07"><picture><source media="(max-width: 560px)" srcset="docs/buttons/github-compact.png"><img src="docs/buttons/github.png" alt="GitHub · lexo07"></picture></a>
  <a href="https://discord.gg/CzkPEhrVDC"><picture><source media="(max-width: 560px)" srcset="docs/buttons/discord-compact.png"><img src="docs/buttons/discord.png" alt="Join the Discord server"></picture></a>
  <a href="https://x.com/Iexo07"><picture><source media="(max-width: 560px)" srcset="docs/buttons/twitter-compact.png"><img src="docs/buttons/twitter.png" alt="Twitter / X · @Iexo07"></picture></a>
</p>

<p align="center">
  <strong>Minecraft Java 1.21.1 &nbsp;·&nbsp; NeoForge &nbsp;·&nbsp; Singleplayer and multiplayer</strong><br>
  <a href="https://github.com/lexo07/Iron-Reprisal/releases/latest"><strong>Download Iron Reprisal</strong></a> &nbsp;·&nbsp;
  <a href="DEVELOPMENT.md">Settings and setup</a> &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a> &nbsp;·&nbsp;
  <a href="#playing-with-other-mods">Optional mods</a>
</p>

**Right-click just before a hit lands** to parry it. If you see stars above the attacker, you have time to strike back.

<p align="center"><img src="docs/perfect-parry-side.gif" width="576" alt="A vindicator swings an axe. The player catches it on a shield and the vindicator staggers back under three gold stars."></p>

<p align="center"><a href="https://github.com/lexo07/Iron-Reprisal/releases/download/v1.0.3/iron-reprisal-1.0.3.mp4"><strong>Watch the 30-second combat demo</strong></a> · Silent MP4 · 16.5 MB</p>

## Block or parry

Face the attacker and hold **right-click**. You’ll raise your shield if you have one in your offhand. Leave that hand free to guard with your weapon.

| When the hit lands | Result |
| --- | --- |
| **0–199 ms** after raising your guard | **Perfect parry.** Stun the attacker and return half the melee damage, up to 25 damage. |
| **200–349 ms** | **Parry.** Stop the hit and push the attacker back. |
| **350 ms or later** | **Block.** A weapon stops 60% of the damage. A shield stops the full hit. |

A perfect parry stuns for **750 ms** with a weapon or **1,500 ms** with a shield. The shield can also stun enemies up to five blocks in front of you. Some mobs resist stuns.

| Sword parry | Shield parry |
| :---: | :---: |
| ![A sword catches an axe just before it hits.](docs/parry.gif) | ![A shield knocks the attacker back and stuns it.](docs/perfect-parry.gif) |

<details>
<summary><strong>See the sword parry from the side</strong></summary>

![The weapon hand drops as the vindicator staggers.](docs/parry-side.gif)

</details>

<details>
<summary><strong>Arrows, falls and missed parries</strong></summary>

- **Arrows** fly back where you aim. Keep the skeleton in your sights as you parry.
- To **parry a fall**, look down at least 45° and time a perfect parry just before landing.
- **Follow-up hits** are covered for 250 ms after a parry. Extra hits don’t extend that window.
- **If nothing hits you** during the parry window, you spend 10 stamina. You can still block. Wait 500 ms after the window closes before trying another parry.

</details>

### Guard breaks

Your guard breaks after **three blocks**. The third still protects you. Parries don’t count. With a shield equipped, the icons above your crosshair show how many blocks you have left.

<details>
<summary><strong>Stamina and recovery</strong></summary>

- Each block costs **20%** of your stamina. Holding your guard past the parry window costs another **5% per second**. Running out breaks your guard early.
- Lower your guard to recover one block every **2 seconds**. A break adds a **750 ms** delay before recovery starts. Press guard again when a block returns.

</details>

### Two-handed weapons

With **Hackers & Slashers**, brace your greatsword in both hands to block. Watch the hilt move back as the axe hits.

| First person | Third person |
| :---: | :---: |
| ![Bracing a greatsword across the body to block an axe.](docs/weapon.gif) | ![Both arms take the impact of a hit on the greatsword.](docs/weapon-side.gif) |

[Set up the Spartan Weaponry greatsword shown here](DEVELOPMENT.md#two-handed-weapons)

## Shield bash

**Left-click while blocking with a shield** to step forward and knock an enemy back. Light shields hit sooner. Tower shields hit harder and push enemies farther.

| First person | Third person |
| :---: | :---: |
| ![Lunging forward from behind a raised shield.](docs/bash.gif) | ![The shield pushes a vindicator out of reach.](docs/bash-side.gif) |

<details>
<summary><strong>Damage and cooldown by shield type</strong></summary>

| Shield | Time to hit | Base damage | Cooldown |
| --- | ---: | ---: | ---: |
| Light | 200 ms | 2 | 1,800 ms |
| Standard, including Minecraft’s shield | 300 ms | 3 | 2,500 ms |
| Tower | 350 ms | 4 | 3,500 ms |

Cooldowns start when you begin the bash.

</details>

*All timings use the default settings at 20 server ticks per second.*

## Aiming

The lines beside the crosshair show your swing width and fill as your weapon recovers. Four marks appear when a target is in reach. The crosshair flashes red on a hit and stays red longer on a kill.

**Draw a bow or load a crossbow** to see where the arrow should land. Allow for arrow spread and moving targets.

<p align="center"><img src="docs/shot-guide.gif" width="512" alt="The end of the arrow path rises to meet the target as the bow reaches full draw."></p>

[Adjust the crosshair, shot guide, camera movement or stun effects](DEVELOPMENT.md#client-settings)

## Installation and controls

Install the [NeoForge 1.21.1 JAR](https://github.com/lexo07/Iron-Reprisal/releases/latest) in your `mods` folder. In multiplayer, the server and every player need the same version. **All the mods below are optional.**

If your weapon already uses right-click for an ability, press **Mouse 5** to guard. Change the controls under **Options → Controls → Key Binds → Iron Reprisal**.

## Playing with other mods

### Recommended

- **[Punchy](https://www.curseforge.com/minecraft/mc-mods/punchy)** - animates your hands as you block, parry and bash. Without Punchy, swords use the classic Minecraft blocking pose.
- **Hackers & Slashers** - adds two-handed weapon styles. The crosshair follows your combo and charge in beta 3 and the HnScript version of beta 4.
- **ParCool** - lets movement, guarding and bashes share a stamina bar.

### Compatibility

- **Spartan Shields Unofficial** - uses the same bash controls as a Minecraft shield. Payback and Firebrand work with bashes.
- **Spartan Weaponry Unofficial** - weapons assigned a two-handed style in Hackers & Slashers use the matching grip.
- **EMF Compat Core** - keeps guard poses in sync with custom player models.
- **Fresh Animations and Entity Model Features** - supported mobs keep their custom models when they stagger.
- **HnS Integration** - a glint on the attacker’s hand warns you about an incoming swing.
- **[Gilded Fate](https://github.com/lexo07/Gilded-Fate)** - shield rarity and Ruby gems can increase bash damage. Moonstone can extend a stun. The shot guide accounts for projectile speed bonuses.

[Settings and modpack setup](DEVELOPMENT.md) · [Sound credits](src/main/resources/IRON-REPRISAL-SOUNDS.txt) · [License](LICENSE)
