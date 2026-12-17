<h1 align="center">Iron Reprisal</h1>
<p align="center"><em>Reprisal</em> (ri-PRY-zuhl) · <em>an act of retaliation.</em></p>

> The first arrow knocked me off the bridge.
>
> By the time I climbed back up, the skeleton had another one drawn.
>
> I caught it on the edge of my sword and sent it back.

**Iron Reprisal** lets you turn a well-timed block into a counterattack. Parry a sword swing to leave your opponent open, send an arrow back at the archer, or use your shield to make room when you’re surrounded.

**Minecraft Java Edition 1.21.1 · NeoForge · Singleplayer and multiplayer**

[Download Iron Reprisal](https://github.com/lexo07/Iron-Reprisal/releases/latest) · [Settings and build guide](DEVELOPMENT.md) · [Changelog](CHANGELOG.md)

## Getting started

Put the JAR in your `mods` folder. For multiplayer, install the same version on the server and each player’s client. All other mods are optional.

Try it against a zombie with an iron sword and an empty offhand. Face the zombie and hold **right-click** as it gets close. You’ll still take some damage, but you’ll see your guard give under the hit. Next time, wait until the zombie is about to hit you. Land the parry and you’ll push its attack away.

| Action | Default control |
| --- | --- |
| Guard | Hold **right-click** with a weapon or shield. An offhand shield takes priority. |
| Parry | Tap **right-click** just before impact. Hold it down to keep blocking afterward. |
| Shield bash | **Left-click** while guarding with a shield. |
| Guard Only | Hold **Mouse 5** to guard when right-click would use an item or activate an ability. |

Change your keys under **Options → Controls → Key Binds → Iron Reprisal**.

## Timing a parry

You have **350 milliseconds (ms)** from the moment you raise your guard. The first **200 ms** count as a perfect parry.

| Time since you raised your guard | What happens |
| --- | --- |
| 0–199 ms | **Perfect parry.** Stop the hit, stagger the attacker and return half the incoming melee damage, up to 25 damage. |
| 200–349 ms | **Parry.** Stop the hit and push the attacker back. |
| 350 ms onward | **Block.** Keep holding guard. Weapons reduce incoming damage from the front by 60%. Shields stop the full hit. |

A perfect melee parry staggers the attacker for **750 ms** with a weapon or **1,500 ms** with a shield. Some enemies resist stagger.

<details>
<summary><strong>More ways to parry</strong></summary>

- **Arrows.** Face the shot and aim where you want the arrow to go. A normal parry is enough to send it back.
- **Groups.** A perfect shield parry can knock back and stagger other enemies in front of you within five blocks. Tamed pets are safe.
- **Fast attacks.** After a successful parry, you have 250 ms of protection against follow-up hits. Extra hits don’t extend it.
- **Missed timing.** If nothing hits your guard during the parry window, you can still block. Wait 500 ms after the window closes before trying another parry.
- **Falls.** Look down at least 45 degrees and time a perfect parry just before landing to avoid fall damage.

</details>

## Shield bashes

A bash steps you forward and knocks your target back. A buckler is quick enough to interrupt a close attack. A tower shield hits harder, but you’ll have to wait longer before you can bash again.

| Shield | Time to hit | Base damage | Cooldown |
| --- | ---: | ---: | ---: |
| Light | 200 ms | 2 | 1,800 ms |
| Standard | 300 ms | 3 | 2,500 ms |
| Tower | 350 ms | 4 | 3,500 ms |

The cooldown starts when you begin the bash. All timings here use the default settings at 20 server ticks per second. Each tick lasts 50 ms.

## Playing with other mods

Recommended:

- **Punchy** - animates your hands and weapon in first person as you raise your guard, take a hit, parry or bash.
- **Hackers & Slashers** - gives heavy weapons two-handed guards. Leave your offhand empty so you can brace the weapon with both hands.
- **ParCool** - makes missed parries and shield bashes cost stamina.

Compatibility:

- **Spartan Shields Unofficial** - uses the same bash controls as vanilla shields. Payback and Firebrand work with bashes.
- **EMF Compat Core** - keeps third-person guard poses in sync with custom player models.
- **[Gilded Fate](https://github.com/lexo07/Gilded-Fate)** - lets shield rarity and Ruby gems increase bash damage. Moonstone extends the stagger from a perfect parry.

[License](LICENSE)
