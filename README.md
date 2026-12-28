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

**Parry a blow, send an arrow back or knock an enemy away with your shield.** Watch the attacker’s weapon. Raise your guard just before it hits and you’ll have time to swing back.

<p align="center"><img src="docs/perfect-parry-side.gif" width="576" alt="A tower shield catches an axe. The vindicator stumbles back with stars circling its head."></p>

<p align="center">
  <a href="https://github.com/lexo07/Iron-Reprisal/releases/download/v1.0.6/iron-reprisal-1.0.6.mp4"><strong>Watch the full combat demo</strong></a> &nbsp;·&nbsp; 1 min 28 sec &nbsp;·&nbsp; 60 fps &nbsp;·&nbsp; Silent MP4 &nbsp;·&nbsp; 18.7 MB
</p>

## Block or parry

Face the attacker and hold **right-click**. Your shield takes priority. Leave your offhand empty to guard with your weapon.

| How long you’ve held your guard when the hit lands | What happens |
| --- | --- |
| **0–199 ms** | **Perfect parry.** Stun the attacker and return half the melee damage, up to 25 damage. |
| **200–349 ms** | **Parry.** Stop the hit and push the attacker back. |
| **350 ms or longer** | **Block.** A shield stops the whole hit. A weapon stops 60% of the damage. |

**Stars mean the enemy is stunned.** A perfect shield parry can also stun nearby enemies up to five blocks in front of you. Some mobs resist stuns.

| Sword · 750 ms stun | Shield · 1,500 ms stun |
| :---: | :---: |
| ![A sword catches a vindicator’s axe and pushes it away.](docs/parry.gif) | ![A perfect shield parry stuns a vindicator.](docs/perfect-parry.gif) |

**Your guard breaks after three blocks.** The third hit is still covered. Lower your guard to recover one block every two seconds. Parries keep your remaining blocks intact. With a shield equipped, the icons above the crosshair show how many you have left.

<details>
<summary><strong>Stamina, misses and recovery</strong></summary>

- Each block costs 20% of your maximum stamina. Holding your guard past the parry window costs another 5% per second. Running out breaks your guard early.
- If your guard breaks, recovery starts after an extra 750 ms. Press guard again once a block returns.
- If you miss a parry, you spend 10 stamina and have to wait 500 ms to try again. You can still block.
- A successful parry protects you from follow-up hits for 250 ms. Extra hits don’t extend that window.

</details>

## Return an arrow

Aim at the skeleton and parry just as the arrow reaches you. The arrow flies where you’re looking. A sword works just as well as a shield.

<p align="center"><img src="docs/arrow-parry.gif" width="480" alt="The player parries an arrow with a sword. The arrow flies back and hits the skeleton."></p>

<details>
<summary><strong>Can you parry a fall?</strong></summary>

Yes. Look down at least 45° and time a perfect parry for the moment you land.

</details>

## Two-handed guards

A block pushes your weapon back. On a perfect parry, you catch the blow and shove it away. With **Hackers & Slashers** and **Punchy**, both hands brace the greatsword as the hit lands.

| Greatsword · first person | Greatsword · third person |
| :---: | :---: |
| ![A greatsword gives way and pushes back on a perfect parry.](docs/weapon.gif) | ![Both hands follow the grip through a greatsword parry.](docs/weapon-side.gif) |

<details>
<summary><strong>Compare an iron sword and a battle hammer</strong></summary>

| Iron sword | Battle hammer |
| :---: | :---: |
| ![A one-handed sword parry from the side.](docs/parry-side.gif) | ![A player braces a battle hammer with both hands.](docs/hammer.gif) |

[Set up two-handed weapons in your modpack](DEVELOPMENT.md#two-handed-weapons)

</details>

## Shield bash

**Left-click while guarding with a shield** to step in and knock an enemy back. A light shield hits sooner. A tower shield hits harder and sends enemies farther.

| Iron Plated Shield | Minecraft shield | Iron Tower Shield |
| :---: | :---: | :---: |
| ![A quick bash with a light shield.](docs/light.gif) | ![A standard shield bash against a vindicator.](docs/bash-side.gif) | ![A tower shield sends the vindicator flying back.](docs/tower.gif) |
| 200 ms to hit | 300 ms to hit | 350 ms to hit |
| 2 damage | 3 damage | 4 damage |
| 1,800 ms cooldown | 2,500 ms cooldown | 3,500 ms cooldown |

Cooldowns start when you begin the bash. All times here use the default settings at 20 server ticks per second.

<details>
<summary><strong>See a shield bash in first person</strong></summary>

![The player raises a shield, steps in and knocks the vindicator away.](docs/bash.gif)

</details>

## Read the crosshair

The arrows mark the width of your swing. The bars fill as your attack recovers or charges. When the center closes into a diamond, the target is in reach. A hit flashes red. A kill holds the flash a little longer.

<p align="center"><img src="docs/reach.gif" width="576" alt="The swing widens as the player switches from a dagger to a sword and a greatsword."></p>

Draw a bow or load a crossbow to see where the shot should land. The guide follows your aim. Leave room for arrow spread and moving targets.

| Bow | Crossbow |
| :---: | :---: |
| ![The guide rises as the bow reaches full draw.](docs/shot-guide.gif) | ![A loaded crossbow lines up a shot.](docs/crossbow.gif) |

Prefer the vanilla crosshair? Open **Mods → Iron Reprisal → Config → Client settings**. You can keep the shot guide on its own, swap the arrows for straight lines or hide the ends of the bars.

[Adjust the crosshair, sparks, camera movement and stun effects](DEVELOPMENT.md#client-settings)

## Installation and controls

Put the [Iron Reprisal JAR for NeoForge 1.21.1](https://github.com/lexo07/Iron-Reprisal/releases/latest) in your `mods` folder. In multiplayer, the server and every player need the same version. All the mods below are optional.

If your weapon already uses right-click for an ability, hold **Mouse 5** to guard. To change the key, open **Options → Controls → Key Binds → Iron Reprisal → Guard Only**.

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
