package io.github.lexlavelock.ironreprisal;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = IronReprisal.ID)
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
    if (e instanceof Mob m && m.level() instanceof ServerLevel level) {
      m.getNavigation().stop();
      finishWindup(m);
      // Nearby players need the mob's actual remaining duration, including gem bonuses.
      var effect = m.getEffect(IronReprisal.STAGGER);
      if (effect != null) level.getChunkSource().broadcast(m,
          new ClientboundUpdateMobEffectPacket(m.getId(), effect, false));
    }
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void clearStagger(MobEffectEvent.Remove event) {
    if (event.getEntity() instanceof Mob mob && event.getEffect().is(IronReprisal.STAGGER)
        && mob.level() instanceof ServerLevel level) {
      level.getChunkSource().broadcast(mob, new ClientboundRemoveMobEffectPacket(mob.getId(), IronReprisal.STAGGER));
    }
  }

  // The HnS integration calls these hooks on the server's delayed attack timeline.
  private record Warning(long start, int ticks, int target, Item weapon) {}
  private static final Map<Mob, Warning> warnings = new WeakHashMap<>();

  private static void announce(Mob mob, long start, int ticks) {
    PacketDistributor.sendToPlayersTrackingEntity(mob,
        new GuardNetwork.Windup(mob.getId(), mob.getUUID(), start, ticks));
  }

  public static void fallback(Mob mob, int ticks) {
    if (!(mob.level() instanceof ServerLevel world)
        || ticks < 1
        || !Rules.particles.get() || !mob.isAlive() || stunned(mob)) return;
    long now = world.getGameTime();
    Warning last = warnings.get(mob);
    if (last != null && last.start == now) return;
    int target = mob.getTarget() == null ? -1 : mob.getTarget().getId();
    int duration = Math.min(ticks, 200);
    warnings.put(mob, new Warning(now, duration, target, mob.getMainHandItem().getItem()));
    announce(mob, now, duration);
  }

  static void finishWindup(Mob mob) {
    if (warnings.isEmpty()) return;
    Warning w = warnings.remove(mob);
    if (w != null) announce(mob, w.start, 0);
  }

  public static void tick(Mob mob) {
    if (mob.level().isClientSide || warnings.isEmpty()) return;
    Warning w = warnings.get(mob);
    if (w == null) return;
    // The hit can be delivered later in the final tick, after the mob's own update.
    if (mob.level().getGameTime() > w.start + w.ticks) {
      warnings.remove(mob);
    } else if (!mob.isAlive() || stunned(mob) || mob.getMainHandItem().getItem() != w.weapon
        || (w.target >= 0 && (mob.getTarget() == null || !mob.getTarget().isAlive()
            || mob.getTarget().getId() != w.target))) {
      finishWindup(mob);
    }
  }
}
