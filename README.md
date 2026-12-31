<h1 align="center"><img src="docs/iron-reprisal.png" width="744" alt="Iron Reprisal"></h1>

<p align="center">
  <a href="https://github.com/lexo07"><picture><source media="(max-width: 1199px)" srcset="docs/buttons/github-compact.png"><img src="docs/buttons/github.png" alt="GitHub" height="40"></picture></a>
  <a href="https://discord.gg/CzkPEhrVDC"><picture><source media="(max-width: 1199px)" srcset="docs/buttons/discord-compact.png"><img src="docs/buttons/discord.png" alt="Discord" height="40"></picture>&#8288;<picture><source media="(max-width: 559px)" srcset="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fdiscord.com%2Fapi%2Fv10%2Finvites%2FCzkPEhrVDC%3Fwith_counts%3Dtrue&amp;query=%24.approximate_presence_count&amp;label=&amp;style=flat-square&amp;color=5865c5"><img src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fdiscord.com%2Fapi%2Fv10%2Finvites%2FCzkPEhrVDC%3Fwith_counts%3Dtrue&amp;query=%24.approximate_presence_count&amp;suffix=%20online&amp;label=&amp;style=for-the-badge&amp;color=5865c5" alt="Online members" height="40"></picture></a>
  <a href="https://github.com/lexo07/Iron-Reprisal/releases"><picture><source media="(max-width: 1199px)" srcset="docs/buttons/minecraft-1.21.1-compact.png"><img src="docs/buttons/minecraft-1.21.1.png" alt="Minecraft 1.21.1 on NeoForge" height="40"></picture></a>
  <a href="https://github.com/lexo07/Iron-Reprisal/issues?q=is%3Aissue+is%3Aopen"><picture><source media="(max-width: 1199px)" srcset="docs/buttons/issues-compact.png"><img src="docs/buttons/issues.png" alt="Issues" height="40"></picture>&#8288;<picture><source media="(max-width: 559px)" srcset="https://img.shields.io/github/issues-raw/lexo07/Iron-Reprisal?style=flat-square&amp;label=&amp;color=b04a59"><img src="https://img.shields.io/github/issues/lexo07/Iron-Reprisal?style=for-the-badge&amp;label=&amp;color=b04a59" alt="Open issues" height="40"></picture></a>
</p>

<p align="center">
  <strong>Minecraft Java 1.21.1 &nbsp;·&nbsp; NeoForge &nbsp;·&nbsp; Client and server</strong><br>
  <a href="https://github.com/lexo07/Iron-Reprisal/releases/tag/v0.6.1">Download 0.6.1 Beta</a> &nbsp;·&nbsp;
  <a href="https://www.curseforge.com/minecraft/mc-mods/iron-reprisal/gallery">CurseForge gallery</a> &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
</p>

You can block with a sword, axe, mace or trident. Time it just right and you’ll stun the attacker. You can even knock a skeleton’s arrow back at it.

**Installation** · Put Iron Reprisal in your `mods` folder. In multiplayer, install the same version on the server and each player’s computer. No other mods are required.

**Already using Mallard Guard?** Remove it before starting Minecraft. Both mods handle blocking and parrying, so NeoForge won’t load them together.

## Blocking and parrying

Face the attacker and hold **right-click**. If you have a shield in your offhand, you’ll raise it first. For items that already use right-click, hold **Mouse 5**. You can rebind **Guard Only** in Controls.

| Time from raising your guard to impact | Result |
| --- | --- |
| Under 200 ms | **Perfect parry.** Stop the hit, stun the attacker and return half the melee damage, up to 25 damage. |
| 200 ms to just under 350 ms | **Parry.** Stop the hit and push the attacker back. |
| 350 ms or more | **Block.** A shield stops the full hit. A weapon blocks 60% of the damage. |

Stars above a mob’s head mean it’s stunned. A weapon stuns for **750 ms**. A shield stuns for **1,500 ms** and can catch other enemies up to five blocks in front of you. Some mobs resist stuns.

**Three blocks break your guard.** The third hit is still covered. Lower your guard to recover one block every two seconds. A parry costs no blocks. With a shield equipped, the small shields above your crosshair show how many blocks you have left.

<details>
<summary>Stamina and recovery</summary>

An ordinary block costs 20% of your stamina bar. Holding guard past the parry window costs another 5% per second. Running out of stamina also breaks your guard. After a break, there’s a 750 ms delay before recovery starts.

If you raise your guard too early, you spend 10 stamina and have to wait 500 ms before you can parry again. You can still block. A successful parry protects you from follow-up hits for 250 ms.

All timings use the default settings at 20 server ticks per second.

</details>

## Shield bash

**Left-click with your shield raised** to knock an enemy away. A Minecraft shield hits after 300 ms, deals 3 damage and takes 2,500 ms to recharge. Light shields strike sooner. Tower shields hit harder.

## Crosshair and shot guide

The arrows mark the width of your swing. The side bars fill as your attack recovers or charges. The center closes into a diamond when an enemy is in reach and flashes red when you land a hit.

Draw a bow or load a crossbow to see where the shot should land. To return an incoming arrow, aim where you want it to go and parry just before it reaches you.

Under **Mods → Iron Reprisal → Config → Client settings**, you can switch back to the vanilla crosshair and keep the shot guide. You can also change the bar ends or turn off the sparks.

## Recommended

- **[Punchy](https://www.curseforge.com/minecraft/mc-mods/punchy)** - animates your hands in first person when you guard, parry or bash with a shield.
- **ParCool** - lets guarding and movement draw from the same stamina bar.

## Compatibility

- **Hackers & Slashers** - the crosshair follows your weapon’s reach and attack timing. You can guard with both hands on a two-handed weapon. HnS still controls your attacks and idle stance. Tested with beta 3 and the beta 4 snapshot.
- **Spartan Shields Unofficial** - light and tower shields have their own bash speeds, damage and knockback.
- **Spartan Weaponry Unofficial** - weapons marked as two-handed in HnS use both hands to guard when your offhand is empty.
- **Gilded Fate** - shield rarity and Ruby gems can increase bash damage. Moonstone can extend a stun.
- **EMF Compat Core** - keeps guard poses in sync with custom player models.

[Settings and modpack setup](DEVELOPMENT.md) · [Report a bug](https://github.com/lexo07/Iron-Reprisal/issues) · [Sound credits](src/main/resources/IRON-REPRISAL-SOUNDS.txt) · [License](LICENSE)
