package io.github.lexlavelock.ironreprisal;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;

public final class CombatStatus {
  private static final TagKey<EntityType<?>> IMMUNE =
      TagKey.create(Registries.ENTITY_TYPE, IronReprisal.key("stagger_immune"));

  public static boolean immune(LivingEntity e) {
    return e == null
        || e instanceof WitherBoss
        || e instanceof EnderDragon
        || e instanceof Warden
        || e.getType().is(IMMUNE)
        || (!(e instanceof net.minecraft.world.entity.player.Player) && e.getMaxHealth() >= 150);
  }

  public static boolean stunned(LivingEntity e) {
    return e != null && e.hasEffect(IronReprisal.STAGGER);
  }

  public static int remaining(LivingEntity e) {
    if (e == null) return 0;
    var effect = e.getEffect(IronReprisal.STAGGER);
    return effect == null ? 0 : effect.getDuration();
  }

  public static void stagger(LivingEntity e, int ticks) {
    if (ticks <= 0 || !e.isAlive() || immune(e) || e.level().isClientSide) return;
    if (e instanceof ServerPlayer p) {
      ticks = Math.min(ticks, 8);
      Defense.interrupt(p, ticks);
    }
    if (!e.addEffect(new MobEffectInstance(IronReprisal.STAGGER, ticks, 0, false, false, false)))
      return;
    e.stopUsingItem();
    if (e instanceof Mob m) m.getNavigation().stop();
  }

  // HnS reports the start of a committed mob attack. Emit one small cue per wind-up.
  private static final Map<Mob, Long> warnings = new WeakHashMap<>();

  public static void fallback(Mob mob, int ticks) {
    if (!(mob.level() instanceof ServerLevel world)
        || ticks < 1
        || !Rules.particles.get()
        || stunned(mob)) return;
    long now = world.getGameTime();
    if (warnings.getOrDefault(mob, 0L) > now) return;
    warnings.put(mob, now + Math.min(ticks, 20));
    var pos = mob.getEyePosition().add(mob.getLookAngle().scale(.38));
    world.sendParticles(
        ParticleTypes.ENCHANTED_HIT, pos.x, pos.y - .14, pos.z, 3, .07, .04, .07, .04);
  }

  public static void tick(Mob mob) {
    if (!mob.level().isClientSide
        && !warnings.isEmpty()
        && warnings.getOrDefault(mob, Long.MAX_VALUE) <= mob.level().getGameTime())
      warnings.remove(mob);
  }
}
