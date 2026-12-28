# Changelog

## [0.6.1 Beta](https://github.com/lexo07/Iron-Reprisal/releases/tag/v0.6.1)

### First-person blocking

- Fixed a one-handed sword guard that left the blade low and nearly edge-on with Punchy and Hackers & Slashers installed. The sword now comes up across your view as you block. Third-person poses and HnS attacks are unchanged.

### Compatibility

- NeoForge now stops at startup if you have both Iron Reprisal and Mallard Guard installed. Both mods handle blocking and parrying. Remove Mallard Guard to use Iron Reprisal.

Replace the 0.6 JAR with 0.6.1 on the client and server.

## [0.6 Beta](https://github.com/lexo07/Iron-Reprisal/releases/tag/v0.6)

If you already installed 0.6, replace the old JAR on your client and server. The version number stays the same.

### Fixes

- One swing from a vindicator could use two blocks. It now counts once.
- Removed the idle pose overrides for Hackers & Slashers and the change to its warning sounds. The crosshair still follows weapon reach and attack timing.
- Fixed a first-person grip that could stay active outside of guard with Punchy installed.
- Parried arrows now fly where you aim. They could turn back and hit you a second time.

### Combat

- Weapons recoil when they block a hit and push back on a perfect parry.
- The crosshair closes into a diamond when a target is in reach. Choose arrows, lines or no end markers in Client settings.

## [1.0.4](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.4) · Legacy prerelease

### Changes

- Greatswords and other two-handed weapons keep the same grip as you raise and lower your guard. With Punchy installed, both hands take the hit together.
- Two-handed battleaxes, maces and glaives now use a two-handed ready stance with Punchy and Hackers & Slashers beta 4.

### Fixes

- Fixed weapons snapping sideways when you lowered your guard while walking backward.
- Fixed a second jolt on impact in first person.
- Fixed shields dropping between hits when you held the separate guard key.

## [1.0.3](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.3) · Legacy prerelease

### Features

- Your guard gives a little when you block. Parry the same hit and your hands push the blow away.
- Stunned mobs lower their weapon arm first. They lift their head before bringing their arms back up.
- Two-handed guards keep both hands on the grip as you raise the weapon, take a hit and lower it.

### Bug Fixes

- Fixed the shield snapping into place in third person when you raised or lowered it.
- Fixed greatswords sitting too low and turning edge-on in Hackers & Slashers’ first-person view.
- Fixed two-handed weapons jumping between their ready pose and guard, especially after a quick tap.
- Extending a stun now keeps the mob in its resting pose without repeating the initial drop.

## [1.0.2](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.2) · Legacy prerelease

### Features

- Perfect parries leave three small, four-pointed gold stars above the attacker. Stunned mobs lower their heads and relax their arms. You can turn the stars and the pose off separately.
- Added sounds for blocks, parries and shield bashes. A wooden shield sounds different from a metal one.
- Without Punchy, swords use the classic Minecraft blocking pose. With Punchy, both hands stay on a two-handed weapon as you sidestep or land.
- Sparks leave short pixel trails and bounce off nearby surfaces.
- Two-handed guards and the crosshair now read weapon moves from both Hackers & Slashers 2.0 beta 3 and the HnScript build of beta 4.

### Bug Fixes

- Adjusted the sword angle and shield height in first person with Punchy.
- Letting go early now lowers your guard right away. Tapping again raises it from its current position.
- Blocking a hit pushes your guard back. A parry pushes it out again. Taking a second hit during either motion no longer resets your arms.
- Fixed a dip when a shield or sword lost durability and a second shield raise during bash recovery.
- Fixed guards starting over after a camera switch and bashes briefly freezing on a delayed hit.
- Reduced stutter when Punchy checks which hand should hold a two-handed weapon.
- Switching away from a raised weapon now lowers it before the next item appears.
- Swapping out a shield during windup stops the bash animation.
- Removed the glow around the edges of the impact flash.

## [1.0.1](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.1) · Legacy prerelease

### Changes

- The crosshair now eases into the next weapon’s swing width, even when you scroll through several slots in a row.
- Bows and crossbows show a short, fading line near the landing spot. Four small corners mark the hit.

### Fixes

- Fixed the crosshair snapping between charge and recovery during Hackers & Slashers attacks.
- Fixed the shot guide disappearing while aiming a loaded crossbow or drawing a bow in the off hand.
- The shot guide now stays gray-white with shaders on.

## [1.0.0](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.0) · Legacy prerelease

### Added

- Weapon and shield guards with a three-hit limit. A successful parry preserves a block.
- A 350 ms parry window. The first 200 ms count as a perfect parry and return half the incoming melee damage, up to 25 damage.
- Shield bashes with separate reach, damage and cooldowns for light, standard and tower shields.
- A melee crosshair that shows swing width and recovery, plus a separate shot guide for bows and crossbows.

### Fixed

- The player stays upright while guarding and parrying. The arms and weapon still recoil on impact.
- Fixed the sword swinging out of view when guarding without Punchy.

### Compatibility

- Added first-person guard and bash animations for Punchy, two-handed guards for Hackers & Slashers and shared stamina with ParCool.

[Controls and timing](README.md#block-or-parry) · [Settings](DEVELOPMENT.md)
