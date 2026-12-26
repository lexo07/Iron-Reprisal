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

Raise your guard just before a hit to stagger the attacker. You can also send an arrow back at a skeleton or knock a crowd out of your way with a shield bash.

## Perfect parry

<p align="center"><img src="docs/perfect-parry.gif" width="688" alt="A shield catches a vindicator’s axe. Sparks scatter and the stunned attacker staggers back."></p>

Watch the attacker’s head. **Three gold stars** mean you have time to strike back. A shield gives you **1,500 ms**. A weapon gives you **750 ms**. The stars disappear as the mob recovers.

<details>
<summary>Watch the same parry in third person</summary>

![The vindicator lowers its head as three gold stars circle above it.](docs/perfect-parry-side.gif)

</details>

## Getting started

Put the JAR in your `mods` folder. For multiplayer, install the same version on the server and on each player’s client. **No other mods are required.**

| Action | Default control |
| --- | --- |
| Guard | Hold **right-click** while facing an attack. A shield in your offhand takes priority. |
| Parry | Press **right-click** just before the hit lands. Keep holding to block the next swing. |
| Shield bash | **Left-click** while guarding with a shield. |
| Guard Only | Hold **Mouse 5** to guard with a weapon that has its own right-click ability. |

Change the keys under **Options → Controls → Key Binds → Iron Reprisal**.

## Timing a parry

Face a zombie with a sword in your main hand and your other hand empty. Press **right-click** as its swing lands. The game measures the time from the moment you raise your guard.

| Time since you raised your guard | Result | What happens |
| --- | --- | --- |
| **0–199 ms** | Perfect parry | Stop the hit, stagger the attacker and return 50% of the incoming melee damage, up to 25 damage. |
| **200–349 ms** | Parry | Stop the hit and push the attacker back. |
| **350 ms onward** | Block | A weapon stops 60% of the damage from the front. A shield stops the full hit. |

A perfect shield parry can also stagger other enemies in front of you within **five blocks**. Some mobs resist stagger. You can [hide the stars or turn off the dazed pose](DEVELOPMENT.md#client-settings) separately.

<details>
<summary><strong>Arrows, follow-up hits and missed parries</strong></summary>

- **Arrows** fly back in the direction you’re looking. Face the shot and aim at the archer as you parry.
- **A successful parry** protects you from follow-up hits for 250 ms. Extra hits don’t reset that timer.
- **A missed parry** costs 10 stamina. You can keep blocking, but you’ll need to wait 500 ms after the window closes to parry again.
- **A hard landing** can be parried too. Look down at least 45 degrees and time a perfect parry just before you hit the ground.

</details>

## Guard and stamina

You can block **three hits** before your guard breaks. The third block still protects you. A parry leaves all your remaining blocks intact.

- Each block costs **20%** of your maximum stamina. Holding guard past the parry window costs **5% per second**. Running out breaks your guard early.
- Lower your guard to recover one block every **2 seconds**. A guard break adds a **750 ms** delay before recovery starts. Release the button and press it again once a block returns.
- With a shield in either hand, three small shields above the crosshair show how many blocks you have left.

## Shield bashes

A light shield can interrupt a swing at close range. A tower shield takes longer to connect, but hits harder and pushes the enemy farther. A regular Minecraft shield uses the standard timing.

| Shield | Time to hit | Base damage | Cooldown |
| --- | ---: | ---: | ---: |
| Light | 200 ms | 2 | 1,800 ms |
| Standard | 300 ms | 3 | 2,500 ms |
| Tower | 350 ms | 4 | 3,500 ms |

Cooldowns start when you begin the bash. All timings use the default settings at 20 server ticks per second, or 50 ms per tick.

| Sword parry | Shield bash |
| :---: | :---: |
| ![A sword turns aside a vindicator’s axe.](docs/parry.gif) | ![Pushing a vindicator back with a shield.](docs/bash.gif) |
| ![The same sword parry in third person.](docs/parry-side.gif) | ![The attacker is knocked back by the shield.](docs/bash-side.gif) |

Without [Punchy](https://www.curseforge.com/minecraft/mc-mods/punchy), a sword rests across your chest like it did in classic Minecraft. With Punchy, you can see both hands brace a greatsword. In either view, your guard gives a little when a hit lands and pushes back on a parry.

Iron Reprisal includes its own [combat sounds](src/main/resources/IRON-REPRISAL-SOUNDS.txt). You can hear the difference between a block, a parry and a guard break.

## Reading the crosshair

The brackets show the width of your swing. Four marks appear around the center when a target is in reach. The lines refill as your weapon recovers. A hit flashes red, and a killing blow holds that flash a little longer.

With **Hackers & Slashers**, the brackets follow your combo and the side lines fill as you charge an attack. With vanilla combat, a swing that would miss can catch one visible monster just off center. It won’t pick a player or pet for you.

### Bows and crossbows

<p align="center"><img src="docs/shot-guide.gif" width="512" alt="The shot guide moves from the ground to the target as the bow is drawn."></p>

Draw a bow or hold a loaded crossbow. A short line shows the last part of the arrow’s path, and four small corners mark where it should land. The guide stays up while you aim, even when there are no enemies nearby. Arrow spread and moving targets can still throw off a shot.

You can [turn off the shot guide, change the crosshair or disable camera movement](DEVELOPMENT.md#client-settings) separately.

## Playing with other mods

### Recommended

- **Punchy** - adds first-person animations for raising your guard, taking a hit, parrying and bashing.
- **Hackers & Slashers** - leave your offhand empty to brace a heavy weapon with both hands. The crosshair follows your next swing in beta 3 and the HnScript version of beta 4.
- **ParCool** - shares one stamina bar between movement, guarding and shield bashes.

### Compatibility

- **Spartan Shields Unofficial** - uses the same bash controls as a regular shield. Payback and Firebrand work with bashes.
- **EMF Compat Core** - keeps third-person guard poses in sync with custom player models.
- **Fresh Animations and Entity Model Features** - stunned mobs keep their custom models. They lower their heads and relax their arms until the stun wears off.
- **HnS Integration** - a brief glint on a mob’s weapon hand warns you before a swing. Several enemies can flash at once without playing a sound for every attack.
- **[Gilded Fate](https://github.com/lexo07/Gilded-Fate)** - shield rarity and Ruby gems can increase bash damage. Moonstone can extend a perfect parry’s stagger. The shot guide accounts for projectile speed bonuses.

[Settings and build instructions](DEVELOPMENT.md) · [License](LICENSE)
