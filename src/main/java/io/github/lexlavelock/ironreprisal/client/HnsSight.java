package io.github.lexlavelock.ironreprisal.client;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;

/** Loaded only on HnS clients. No combat packets or mutations of the live combo queue. */
public final class HnsSight {
  static final HnsMoves MOVES = HnsMoves.load();
  private static Preview preview;

  /** Optional client HUD input for packs that use different melee hitboxes. */
  public interface Preview {
    SwingGuide measure(LocalPlayer player, Enum<?> shape, float ready, boolean charging);
  }

  public static void setPreview(Preview provider) {
    preview = provider;
  }

  static boolean weapon(ItemStack item) {
    return ItemHelper.isMeleeWeapon(item);
  }

  static SwingGuide sample(LocalPlayer p) {
    var state = ComboManager.getState(p);
    boolean charging = state.isPowerAttackCharging;
    boolean active = state.currentMoveId != null && !state.currentMoveId.isEmpty()
        && !SwingGuide.windowClosed(state.firedInstructions);
    boolean winding = !active && state.pressStartTick >= 0 && p.tickCount > state.pressStartTick;
    String id = active ? state.currentMoveId : MOVES.next(p, charging);
    var move = MOVES.move(id, p.getMainHandItem().isEmpty());
    float ready = 1;
    if (active) {
      // ComboManager uses an explicit pair of overrides, then the animation's own timeline.
      // The length of a follow-through is not the cooldown for the next combo step.
      float end = move.windowEnd() != null ? move.windowEnd()
          : SwingGuide.windowEnd(AnimationTimelineCache.getTimeline(move.animation()));
      if (end > 0) ready = Math.clamp(state.currentAnimationTimeSeconds / end, 0f, 1f);
    } else if (!charging && winding) {
      ready = Math.clamp((p.tickCount - state.pressStartTick) / 7f, 0f, .99f);
    }

    if (preview != null) {
      var guide = preview.measure(p, move.hit(), ready, charging || winding);
      if (guide != null) return guide;
    }
    double reach = p.entityInteractionRange();
    double depth = Math.max(.01, move.depth());
    return new SwingGuide(reach, Math.toDegrees(Math.atan2(move.width() / 2, depth)),
        Math.toDegrees(Math.atan2(move.height() / 2, depth)), ready, charging || winding, direct(p, reach));
  }

  private static boolean direct(LocalPlayer p, double reach) {
    return Minecraft.getInstance().hitResult instanceof EntityHitResult pick
        && pick.getEntity() instanceof LivingEntity mob && mob.isAlive()
        && p.getEyePosition().distanceToSqr(pick.getLocation()) <= reach * reach;
  }
}
