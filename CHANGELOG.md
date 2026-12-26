# Changelog

## Unreleased

- A perfect parry now leaves three gold stars circling a stunned mob’s head. The mob sways, lowers its head and straightens up when the stun wears off.
- Added separate settings for stars and the dazed pose. Turning either one off leaves the stun duration alone.
- Sparks leave short trails of bright pixels. They follow the terrain when they hit a wall or the ground. The impact flash no longer adds a glow around the edges.
- Two-handed weapons now sway when you step sideways and settle when you land. Both hands stay on the grip.

## [1.0.1](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.1)

### Changes

- The crosshair now eases into the next weapon’s swing width, even when you scroll through several slots in a row.
- Bows and crossbows show a short, fading line near the landing spot. Four small corners mark the hit.

### Fixes

- Fixed the crosshair snapping between charge and recovery during Hackers & Slashers attacks.
- Fixed the shot guide disappearing while aiming a loaded crossbow or drawing a bow in the off hand.
- The shot guide now stays gray-white with shaders on.

## [1.0.0](https://github.com/lexo07/Iron-Reprisal/releases/tag/v1.0.0)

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

[Controls and timing](README.md#timing-a-parry) · [Settings](DEVELOPMENT.md)
