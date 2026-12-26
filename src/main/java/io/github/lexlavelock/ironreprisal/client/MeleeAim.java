package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.InputEvent;

final class MeleeAim {
  static final boolean HNS = ModList.get().isLoaded("hackersandslashers");

  static boolean melee(LocalPlayer p) {
    var stack = p.getMainHandItem();
    if (stack.isEmpty()) return true;
    if (Loadout.shield(stack) || stack.is(Loadout.EXCLUDED)
        || stack.getItem() instanceof ProjectileWeaponItem) return false;
    if (stack.is(Loadout.WEAPONS) || stack.getItem() instanceof SwordItem
        || (HNS && HnsSight.weapon(stack))) return true;
    for (var mod : stack.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
        net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers())
      if (mod.slot().test(EquipmentSlot.MAINHAND) && mod.attribute().is(Attributes.ATTACK_DAMAGE))
        return true;
    return false;
  }

  static SwingGuide sample(LocalPlayer p) {
    if (HNS && HnsSight.MOVES != null && (p.getMainHandItem().isEmpty() || HnsSight.weapon(p.getMainHandItem())))
      return HnsSight.sample(p);
    var guide = vanilla(p);
    var hit = Minecraft.getInstance().hitResult;
    boolean direct = hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity target
        && target.isAlive() && p.canInteractWithEntity(target, 0);
    return guide.focused(direct || extra(p, guide) != null);
  }

  private static SwingGuide vanilla(LocalPlayer p) {
    var stack = p.getMainHandItem();
    double horizontal = stack.getItem() instanceof TridentItem ? 15
        : stack.is(ItemTags.HOES) ? 60 : stack.getItem() instanceof MaceItem ? 30
        : stack.isEmpty() ? 28 : 35;
    double vertical = stack.getItem() instanceof MaceItem ? 40 : stack.is(ItemTags.HOES) ? 50
        : stack.is(ItemTags.AXES) || stack.getItem() instanceof TridentItem ? 25
        : stack.isEmpty() ? 22 : 30;
    double reach = p.entityInteractionRange();
    return new SwingGuide(reach, horizontal, vertical, p.getAttackStrengthScale(.5f),
        false, false, SwingGuide.profile(horizontal, reach, 3));
  }

  // Called again on the actual click. A target from a previous tick is never used for damage.
  static void attack(InputEvent.InteractionKeyMappingTriggered e) {
    if (HNS || !e.isAttack() || Hands.raised() || Hands.disabled()) return;
    var mc = Minecraft.getInstance();
    var p = mc.player;
    if (p == null || p.isSpectator() || !p.isAlive() || p.isUsingItem() || mc.gameMode == null
        || mc.gameMode.isDestroying() || !melee(p)) return;
    var victim = extra(p, vanilla(p));
    if (victim == null) return;
    e.setCanceled(true);
    e.setSwingHand(false);
    mc.gameMode.attack(p, victim);
    p.swing(InteractionHand.MAIN_HAND);
  }

  // A normal pick, block interaction or mining operation always wins. Never acquire bystanders,
  // pets or players as extra targets. This uses the standard vanilla attack and server checks.
  private static LivingEntity extra(LocalPlayer p, SwingGuide guide) {
    if (HNS || !Rules.swingCone.get()) return null;
    var hit = Minecraft.getInstance().hitResult;
    if (hit == null || hit.getType() != HitResult.Type.MISS) return null;
    Vec3 eye = p.getEyePosition(), forward = p.getLookAngle();
    Vec3 right = Vec3.directionFromRotation(0, p.getYRot() + 90);
    Vec3 up = right.cross(forward);
    LivingEntity selected = null;
    double best = Double.NEGATIVE_INFINITY;
    for (var mob : p.level().getEntitiesOfClass(LivingEntity.class,
        p.getBoundingBox().inflate(guide.reach()), e -> e instanceof Enemy && e.isAlive()
            && e.isPickable() && e.isAttackable() && !e.isSpectator() && !p.isAlliedTo(e)
            && !e.isPassengerOfSameVehicle(p) && !(e instanceof OwnableEntity pet
            && pet.getOwnerUUID() != null))) {
      if (!p.canInteractWithEntity(mob, 0)) continue;
      var box = mob.getBoundingBox();
      var front = eye.add(forward.scale(Math.max(0, box.getCenter().subtract(eye).dot(forward))));
      var at = new Vec3(Math.clamp(front.x, box.minX, box.maxX),
          Math.clamp(front.y, box.minY, box.maxY), Math.clamp(front.z, box.minZ, box.maxZ));
      var v = at.subtract(eye);
      double z = v.dot(forward);
      if (!guide.inside(v.dot(right), v.dot(up), z)) continue;
      double score = z / v.length() - .005 * v.length();
      if (score > best && p.level().clip(new ClipContext(eye, at,
          ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
        best = score;
        selected = mob;
      }
    }
    return selected;
  }
}
