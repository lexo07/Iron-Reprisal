package io.github.lexlavelock.ironreprisal.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.dndats.hackersandslashers.datapacks.enums.HitType;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;

/** Loaded only on HnS clients. No combat packets or mutations of the live combo queue. */
final class HnsSight {
  private static final String NORMAL = "hackersandslashers:hns_weapon_attack_event";
  private static Bridge bridge = Bridge.find();

  static boolean weapon(ItemStack item) {
    return ItemHelper.isMeleeWeapon(item);
  }

  static SwingGuide sample(LocalPlayer p) {
    var state = ComboManager.getState(p);
    boolean charging = state.isPowerAttackCharging;
    boolean active = state.currentMoveId != null && !state.currentMoveId.isEmpty()
        && !SwingGuide.windowClosed(state.firedInstructions);
    boolean winding = !active && state.pressStartTick >= 0 && p.tickCount > state.pressStartTick;
    String id = active ? state.currentMoveId : next(p, charging);
    var move = id == null ? null : MoveDefinitionLoader.getMove(id);
    HitType shape = move != null && move.hitType != null ? move.hitType
        : p.getMainHandItem().isEmpty() ? HitType.BLUNT : HitType.SLASH;
    float ready = 1;
    if (active) {
      // ComboManager uses an explicit pair of overrides, then the animation's own timeline.
      // The length of a follow-through is not the cooldown for the next combo step.
      String animation = move != null && move.animation != null ? move.animation : id;
      float end = move != null && move.attackWindowStart != null && move.attackWindowEnd != null
          ? move.attackWindowEnd
          : SwingGuide.windowEnd(AnimationTimelineCache.getTimeline(animation));
      if (end > 0) ready = Math.clamp(state.currentAnimationTimeSeconds / end, 0f, 1f);
    } else if (!charging && winding) {
      ready = Math.clamp((p.tickCount - state.pressStartTick) / 7f, 0f, .99f);
    }

    if (bridge != null) {
      try {
        double reach = (double) bridge.reach.invoke(null, p);
        Vec3 direction = ((Vec3) bridge.aim.invoke(null, p)).normalize();
        boolean target = shape == HitType.ON_HIT ? direct(p, reach)
            : shape != HitType.NONE && bridge.visible(p, shape, direction, reach);
        // The bridge tests a swept .22 block tolerance on thrusts and angular cones on sweeps.
        double angle = switch (shape) {
          case THRUST, ON_HIT -> Math.toDegrees(Math.atan2(.22, reach));
          case SLASH -> 60;
          case NONE -> 0;
          default -> Math.toDegrees(Math.acos(.72));
        };
        return new SwingGuide(reach, angle, angle, ready, charging || winding, target,
            display(p.getMainHandItem(), shape, reach));
      } catch (ReflectiveOperationException | RuntimeException ex) {
        LogUtils.getLogger().warn("HnS reach integration unavailable, using native targeting", ex);
        bridge = null;
      }
    }
    // Stock HnS has its own hitbox dimensions. Do not run the pack's sweep or vanilla cone.
    double reach = p.entityInteractionRange();
    double depth = Math.max(.01, shape.forwardOffset + shape.depth / 2);
    return new SwingGuide(reach, Math.toDegrees(Math.atan2(shape.width / 2, depth)),
        Math.toDegrees(Math.atan2(shape.height / 2, depth)), ready, charging || winding, direct(p, reach));
  }

  // HnS uses a shared hit tolerance for different weapon families. Keep its contact test
  // authoritative and size the HUD with each family's arc, including changes to item reach.
  private static double display(ItemStack stack, HitType shape, double reach) {
    if (shape == HitType.THRUST || shape == HitType.ON_HIT)
      return SwingGuide.profile(15, reach, 2.5);
    if (stack.isEmpty()) return SwingGuide.profile(28, reach, 1.5);
    var preset = ItemHelper.resolvePresetStats(stack);
    var style = preset == null || preset.weaponStyle == null
        ? WeaponStyle.identify(stack) : preset.weaponStyle;
    return switch (style) {
      case RAPIER -> SwingGuide.profile(13, reach, 1.5);
      case SPEAR, TRIDENT -> SwingGuide.profile(15, reach, 2.5);
      case DAGGER -> SwingGuide.profile(49, reach, 1.5);
      case MACE -> SwingGuide.profile(30, reach, 2);
      case HAMMER -> SwingGuide.profile(36, reach, 2);
      case GLAIVE, SCYTHE, HOE -> SwingGuide.profile(60, reach, 2.5);
      case GAUNTLET -> SwingGuide.profile(28, reach, 1.5);
      default -> SwingGuide.profile(35, reach, 1.5);
    };
  }

  private static boolean direct(LocalPlayer p, double reach) {
    return Minecraft.getInstance().hitResult instanceof EntityHitResult pick
        && pick.getEntity() instanceof LivingEntity mob && mob.isAlive()
        && p.getEyePosition().distanceToSqr(pick.getLocation()) <= reach * reach;
  }

  private static String next(LocalPlayer p, boolean power) {
    var stack = p.getMainHandItem();
    var stats = ItemHelper.resolvePresetStats(stack, p);
    if (stats == null || stats.moveset == null || stats.moveset.actions == null) return null;
    var moves = stats.moveset.actions.get(NORMAL);
    if (moves == null) return null;
    var steps = (!moves.dualHanded.isEmpty() &&
        (moves.oneHanded.isEmpty() || ItemHelper.isSameStyle(stack, p.getOffhandItem())))
        ? moves.dualHanded : moves.oneHanded;
    int level = Math.max(1, BondingManager.getWeaponLevel(stack));
    int count = 0;
    for (var step : steps) if (unlocked(step, level)) count++;
    if (count == 0) return null;
    int index = Math.floorMod(PlayerHelper.getComboIndex(p), count);
    for (var step : steps) {
      if (!unlocked(step, level) || index-- != 0) continue;
      if (power && unlocked(step.onPowerAttack, level)) return step.onPowerAttack.moveId;
      return step.moveId;
    }
    return null;
  }

  private static boolean unlocked(WeaponComboStep step, int level) {
    return step != null && (step.requiredLevel == null || level >= step.requiredLevel);
  }

  /** The optional pack bridge is not needed to compile or run Iron Reprisal. */
  private record Bridge(Method reach, Method aim, Method impact) {
    static Bridge find() {
      var bridgeFile = ModList.get().getModFileById("hns_combat_bridge");
      if (bridgeFile == null) return null;
      try {
        // Resolve the optional bridge once, from its own mod file. Its package can change
        // between pack versions without changing the contact or reach methods.
        String name = bridgeFile.getFile().getScanResult().getClasses().stream()
            .map(entry -> entry.clazz().getClassName())
            .filter(c -> c.endsWith(".WorldReachCombat"))
            .findFirst().orElseThrow(() -> new ClassNotFoundException("WorldReachCombat"));
        Class<?> worldReach = Class.forName(name);
        String base = worldReach.getPackageName() + ".";
        Method range = worldReach.getMethod("reach", Player.class);
        Method dir = Class.forName(base + "CombatAim").getMethod("direction", Player.class);
        Method contact = Class.forName(base + "SwingSweep").getDeclaredMethod(
            "impact", Player.class, LivingEntity.class, HitType.class, Vec3.class);
        if (!contact.trySetAccessible()) throw new IllegalAccessException("SwingSweep.impact");
        return new Bridge(range, dir, contact);
      } catch (ReflectiveOperationException | LinkageError ex) {
        LogUtils.getLogger().warn("Could not access HnS Integration's contact test", ex);
        return null;
      }
    }

    boolean visible(LocalPlayer p, HitType shape, Vec3 dir, double range)
        throws ReflectiveOperationException {
      for (var candidate : p.level().getEntitiesOfClass(LivingEntity.class,
          p.getBoundingBox().inflate(range + .0001), mob -> mob != p && mob.isAlive()
              && mob.isPickable() && !mob.isSpectator() && !p.isPassengerOfSameVehicle(mob))) {
        if (impact.invoke(null, p, candidate, shape, dir) != null) return true;
      }
      return false;
    }
  }
}
