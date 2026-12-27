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

**Raise your guard just before a hit lands.** Get the timing right and you’ll send the attacker stumbling back. When you see stars, it’s your turn to swing.

<p align="center"><img src="docs/perfect-parry-side.gif" width="608" alt="A tower shield catches an axe swing. The vindicator staggers back with stars circling its head."></p>

<p align="center"><a href="https://github.com/lexo07/Iron-Reprisal/releases/download/v1.0.4/iron-reprisal-1.0.4.mp4"><strong>Watch the combat demo</strong></a> &nbsp;·&nbsp; 1 min 16 sec &nbsp;·&nbsp; Silent MP4 &nbsp;·&nbsp; 17.4 MB</p>

## Block or parry

Face the attacker and hold **right-click**. If you have a shield in your offhand, it takes the hit. Leave your offhand empty to guard with your weapon.

| Time from raising your guard to impact | What happens |
| --- | --- |
| **0–199 ms** | **Perfect parry.** Stun the attacker and return half the melee damage, up to 25 damage. |
| **200–349 ms** | **Parry.** Stop the hit and push the attacker back. |
| **350 ms or more** | **Block.** A shield stops the whole hit. A weapon stops 60% of the damage. |

| Sword · 750 ms stun | Shield · 1,500 ms stun |
| :---: | :---: |
| ![A sword pushes an axe away on a perfect parry.](docs/parry.gif) | ![A tower shield sends the attacker backward.](docs/perfect-parry.gif) |

A perfect shield parry can also stun enemies up to five blocks in front of you. Some mobs resist stuns.

**Three blocks break your guard.** The third still protects you. Parries leave all your remaining blocks intact. With a shield equipped, the little shields above the crosshair show how many blocks you have left.

<details>
<summary><strong>Stamina, missed parries and recovery</strong></summary>

- Blocking a hit costs **20%** of your stamina. Holding your guard past the parry window costs another **5% per second**. If your stamina runs out, your guard breaks early.
- Lower your guard to recover one block every **2 seconds**. A break adds a **750 ms** delay before recovery starts. Press guard again once a block returns.
- If the parry window closes without a hit, you spend 10 stamina. You can keep blocking. Wait 500 ms before trying another parry.
- A parry protects you from follow-up hits for 250 ms. Extra hits don’t extend that window.

</details>

<details>
<summary><strong>Parrying arrows and falls</strong></summary>

- Aim at the skeleton and parry as the arrow arrives. It flies back where you’re looking.
- To parry a fall, look down at least 45° and land a perfect parry just before you touch the ground.

</details>

## Two-handed weapons

With **Hackers & Slashers**, keep your offhand empty and raise your greatsword. Watch both hands give a little as the axe hits, then settle back on the grip.

| Greatsword · first person | Greatsword · third person |
| :---: | :---: |
| ![Both hands brace the greatsword to block.](docs/weapon.gif) | ![The greatsword moves back on impact and returns to the ready position.](docs/weapon-side.gif) |

<details>
<summary><strong>Compare a one-handed parry with a two-handed parry</strong></summary>

| Iron sword | Battle hammer |
| :---: | :---: |
| ![A sword parries an incoming axe.](docs/parry-side.gif) | ![A battle hammer pushes an attacker back.](docs/hammer.gif) |

[Set up two-handed weapons in your modpack](DEVELOPMENT.md#two-handed-weapons)

</details>

## Shield bash

**Left-click while holding up a shield** to step forward and knock an enemy back. A light shield hits sooner. A tower shield hits harder and sends enemies farther.

| Iron Plated Shield | Minecraft shield | Iron Tower Shield |
| :---: | :---: | :---: |
| ![A quick bash with a light shield.](docs/light.gif) | ![A standard shield bash against a vindicator.](docs/bash-side.gif) | ![A heavy bash with a tower shield.](docs/tower.gif) |
| 200 ms to hit | 300 ms to hit | 350 ms to hit |
| 2 damage | 3 damage | 4 damage |
| 1,800 ms cooldown | 2,500 ms cooldown | 3,500 ms cooldown |

Cooldowns start as you begin the bash. All timings on this page use the default settings at 20 server ticks per second.

<details>
<summary><strong>See a first-person shield bash</strong></summary>

![The player raises a shield, steps in and knocks the vindicator away.](docs/bash.gif)

</details>

## Read the crosshair

The side lines show how wide your swing is. They fill back in as your weapon recovers. Four marks appear when an enemy is close enough to hit. The crosshair flashes red on a hit and stays red longer on a kill.

<p align="center"><img src="docs/reach.gif" width="544" alt="The same target seen through the crosshair while switching from a dagger to a sword and a greatsword."></p>

Draw a bow or load a crossbow to see where the arrow should land. The guide follows your aim. Allow for arrow spread and moving targets.

| Bow | Crossbow |
| :---: | :---: |
| ![The guide rises as the bow reaches full draw.](docs/shot-guide.gif) | ![A loaded crossbow lines up a shot.](docs/crossbow.gif) |

[Change the crosshair, shot guide, camera movement or stun effects](DEVELOPMENT.md#client-settings)

## Installation and controls

Install the [NeoForge 1.21.1 JAR](https://github.com/lexo07/Iron-Reprisal/releases/latest) in your `mods` folder. In multiplayer, the server and every player need the same version. All the mods below are optional.

If your weapon already uses right-click for an ability, hold **Mouse 5** to guard. To change it, open **Options → Controls → Key Binds → Iron Reprisal → Guard Only**.

## Playing with other mods

### Recommended

- **[Punchy](https://www.curseforge.com/minecraft/mc-mods/punchy)** - animates your hands as you block, parry and bash. Without Punchy, swords use the classic Minecraft blocking pose.
- **Hackers & Slashers** - gives weapons their fighting styles. The crosshair follows your combo and charge in beta 3 and beta 4.
- **ParCool** - lets movement, guarding and bashes share a stamina bar.

### Compatibility

- **Spartan Shields Unofficial** - adds the light and tower shields in the demo. Payback and Firebrand work with bashes.
- **Spartan Weaponry Unofficial** - adds the greatsword and battle hammer in the demo. [Set up their two-handed grips](DEVELOPMENT.md#two-handed-weapons) with Hackers & Slashers.
- **EMF Compat Core** - keeps guard poses in sync with custom player models.
- **Fresh Animations and Entity Model Features** - supported mobs keep their custom models when they stagger.
- **HnS Integration** - a glint on the attacker’s hand warns you about an incoming swing.
- **[Gilded Fate](https://github.com/lexo07/Gilded-Fate)** - shield rarity and Ruby gems can increase bash damage. Moonstone can extend a stun. The shot guide accounts for projectile speed bonuses.

[Settings and modpack setup](DEVELOPMENT.md) · [Sound credits](src/main/resources/IRON-REPRISAL-SOUNDS.txt) · [License](LICENSE)
