package io.github.lexlavelock.ironreprisal;

import io.github.lexlavelock.ironreprisal.GuardCycle.Phase;
import io.github.lexlavelock.ironreprisal.GuardNetwork.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = IronReprisal.ID)
public final class Defense {
  /** Equipment integrations can adjust a perfect parry without intercepting damage twice. */
  public static final class PerfectParry extends Event {
    public final ServerPlayer defender;
    public final LivingEntity attacker;
    public int ticks;

    PerfectParry(ServerPlayer defender, LivingEntity attacker, int ticks) {
      this.defender = defender;
      this.attacker = attacker;
      this.ticks = ticks;
    }
  }

  private static final class State {
    final GuardCycle clock = new GuardCycle();
    final GuardReserve reserve = new GuardReserve();
    int sentStamina = -1, sentBlocks = -1;
    long sentBreak;
    DamageSource weaponBlock;
    int returnedArrow = -1, returnedAt;

    void sync(ServerPlayer p) {
      int remaining = clock.lockRemaining(now(p));
      long until = remaining > 0 ? now(p) + remaining : 0;
      if (reserve.percent() == sentStamina && reserve.blocks() == sentBlocks && until == sentBreak)
        return;
      sentStamina = reserve.percent();
      sentBlocks = reserve.blocks();
      sentBreak = until;
      PacketDistributor.sendToPlayer(p, new Meter(sentStamina, sentBlocks, remaining));
    }

    double observe(ServerPlayer p) {
      double capacity = Endurance.capacity(p);
      if (capacity > 0) reserve.observe(Endurance.available(p), capacity, !clock.held());
      return capacity;
    }

    void breakGuard(ServerPlayer p) {
      interrupt(p, Rules.lock.get());
      sync(p);
      if (Rules.sounds.get())
        p.level().playSound(null, p.blockPosition(), Impact.Voice.BREAK.event(),
            SoundSource.PLAYERS, Rules.volume.get() * .006f, 1.12f);
    }

    long sequence, lastPress, lastTick = Long.MIN_VALUE;
    ItemStack stack = ItemStack.EMPTY;
    InteractionHand hand;
    boolean shield;

    Signal message(ServerPlayer p, Cue cue) {
      return GuardNetwork.signal(
          p, sequence, cue, hand == InteractionHand.OFF_HAND, Item.getId(stack.getItem()));
    }

    void show(ServerPlayer p, Cue cue) {
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, message(p, cue));
    }

    boolean valid(ServerPlayer p) {
      return hand != null
          && !stack.isEmpty()
          && p.getItemInHand(hand) == stack
          && p.isAlive()
          && !p.isSpectator()
          && !CombatStatus.stunned(p)
          && Loadout.eligible(p, stack)
          && (!p.isUsingItem() || p.getUseItem() == stack && shield);
    }
  }

  private static final Map<ServerPlayer, State> states = new WeakHashMap<>();

  private static long now(ServerPlayer p) {
    return p.level().getGameTime();
  }

  // Only the arrow redirected during this collision gets to skip the vanilla bounce.
  // Keep IDs on the defender so no projectile or world is retained between ticks.
  public static boolean consumeArrowReturn(ServerPlayer p, AbstractArrow arrow) {
    State s = states.get(p);
    if (s == null || s.returnedArrow != arrow.getId() || s.returnedAt != arrow.tickCount
        || arrow.getOwner() != p) return false;
    s.returnedArrow = -1;
    return true;
  }

  public static boolean guarding(ServerPlayer p) {
    var s = states.get(p);
    return s != null && s.clock.held() && s.valid(p);
  }

  public static boolean shieldGuard(ServerPlayer p) {
    return guarding(p) && states.get(p).shield;
  }

  public static boolean isShieldBlocking(ServerPlayer p) {
    return shieldGuard(p) && states.get(p).clock.phase(now(p)) == Phase.BLOCK;
  }

  public static long inputId(ServerPlayer p) {
    var s = states.get(p);
    return s == null ? 0 : s.sequence;
  }

  public static boolean guardBreakPending(ServerPlayer p) {
    var s = states.get(p);
    return s != null && (s.clock.phase(now(p)) == Phase.BROKEN || !s.reserve.canRaise());
  }

  public static int remainingBlocks(ServerPlayer p) {
    var s = states.get(p);
    return s == null ? GuardReserve.MAX : s.reserve.blocks();
  }

  // Vanilla can start a new offhand shield use before the guard packet arrives.
  @SubscribeEvent
  public static void shieldUse(LivingEntityUseItemEvent.Start e) {
    if (e.getEntity() instanceof ServerPlayer p && Loadout.shield(e.getItem())
        && guardBreakPending(p)) e.setCanceled(true);
  }

  public static Phase phase(ServerPlayer p) {
    var s = states.get(p);
    return s == null ? Phase.IDLE : s.clock.phase(now(p));
  }

  public static void input(ServerPlayer p, Input m) {
    State s = states.computeIfAbsent(p, k -> new State());
    if (!m.down()) {
      if (m.seq() == s.sequence && s.clock.held()) {
        s.clock.release();
        if (s.shield && p.getUseItem() == s.stack) p.stopUsingItem();
        if (s.clock.phase(now(p)) == Phase.IDLE) clear(p, s, Cue.LOWER);
      }
      return;
    }
    if (m.seq() <= s.lastPress) return;
    s.lastPress = m.seq();
    settle(p, s);
    if (!begin(p, s, m))
      PacketDistributor.sendToPlayer(p, GuardNetwork.signal(p, m.seq(), Cue.REJECT, false, 0));
  }

  private static boolean begin(ServerPlayer p, State s, Input m) {
    long t = now(p);
    if (t == s.lastTick
        || !p.isAlive()
        || p.isSpectator()
        || CombatStatus.stunned(p)
        || ShieldBash.active(p)) return false;
    InteractionHand hand = m.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    ItemStack stack = p.getItemInHand(hand);
    if (hand != Loadout.choose(p) || Item.getId(stack.getItem()) != m.item()) return false;
    boolean shield = Loadout.shield(stack);
    if (p.isUsingItem() && (!shield || p.getUseItem() != stack)) return false;
    s.observe(p);
    if (!s.reserve.canRaise()) {
      if (shield && p.getUseItem() == stack) p.stopUsingItem();
      s.sync(p);
      return false;
    }
    if (!s.clock.begin(
        t,
        Rules.perfect.get(),
        Rules.window.get(),
        Rules.parry.get() && Endurance.available(p) >= Rules.cost.get())) return false;
    s.lastTick = t;
    s.sequence = m.seq();
    s.hand = hand;
    s.stack = stack;
    s.shield = shield;
    if (shield && !p.isUsingItem()) p.startUsingItem(hand);
    p.setSprinting(false);
    s.sync(p);
    s.show(p, Cue.RAISE);
    return true;
  }

  public static void interrupt(ServerPlayer p, int ticks) {
    var s = states.computeIfAbsent(p, k -> new State());
    s.clock.interrupt(now(p), ticks);
    if (s.hand != null) {
      if (s.shield && p.getUseItem() == s.stack) p.stopUsingItem();
      clear(p, s, ShieldBash.active(p) ? Cue.LOWER : Cue.BREAK);
    }
  }

  private static void clear(ServerPlayer p, State s, Cue cue) {
    s.show(p, cue);
    s.hand = null;
    s.stack = ItemStack.EMPTY;
    s.shield = false;
  }

  private static void settle(ServerPlayer p, State s) {
    if (s.hand == null) return;
    if (!s.valid(p) || (s.shield && s.clock.held() && !p.isUsingItem())) {
      s.clock.interrupt(now(p), Rules.recovery.get());
      clear(p, s, Cue.LOWER);
      return;
    }
    if (s.clock.settle(now(p), Rules.recovery.get()) && !p.getAbilities().instabuild) {
      double capacity = s.observe(p);
      int cost = Rules.cost.get();
      s.reserve.spend((int) Math.ceil(cost * 10000d / (capacity > 0 ? capacity : 100)));
      Endurance.spend(p, cost);
      if (!s.reserve.canRaise()) {
        s.breakGuard(p);
        return;
      }
      s.sync(p);
    }
    if (s.clock.phase(now(p)) == Phase.IDLE) clear(p, s, Cue.LOWER);
  }

  @SubscribeEvent
  public static void update(PlayerTickEvent.Post e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      var state = states.get(p);
      if (state == null) return;
      state.weaponBlock = null;
      if (state.hand == null && state.reserve.full() && state.sentBreak == 0) return;
      if (state.hand != null) settle(p, state);
      long t = now(p);
      boolean external = state.observe(p) > 0;
      int debit = state.reserve.tick(t, state.clock.held(), state.clock.phase(t) == Phase.BLOCK,
          state.clock.lockRemaining(t) > 0, external, Rules.guardReset.get(),
          p.getAbilities().instabuild ? 0 : Rules.holdCost.get());
      if (external) Endurance.drain(p, debit);
      if (state.clock.held() && !state.reserve.canRaise()) state.breakGuard(p);
      else state.sync(p);
    }
  }

  @SubscribeEvent
  public static void tracked(PlayerEvent.StartTracking e) {
    if (e.getEntity() instanceof ServerPlayer p
        && e.getTarget() instanceof ServerPlayer actor
        && guarding(actor))
      PacketDistributor.sendToPlayer(p, states.get(actor).message(actor, Cue.RAISE));
  }

  @SubscribeEvent
  public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
    states.remove(e.getEntity());
  }

  @SubscribeEvent
  public static void die(LivingDeathEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) states.remove(p);
  }

  @SubscribeEvent
  public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      interrupt(p, 0);
      states.remove(p);
    }
  }

  @SubscribeEvent
  public static void landed(LivingDamageEvent.Post e) {
    if (e.getNewDamage() <= 0 || e.getSource().is(DamageTypes.THORNS)) return;
    if (e.getSource().getDirectEntity() instanceof ServerPlayer p && e.getEntity() != p) {
      var cue = e.getEntity().isAlive() ? Cue.HIT : Cue.KILL;
      PacketDistributor.sendToPlayer(p, GuardNetwork.signal(p, 0, cue, false, 0));
    }
    if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof LivingEntity) {
      // Partial weapon blocks already have their own feedback. A hit from behind or
      // during a guard break still needs the damage flash.
      var state = states.get(p);
      if (state != null && state.weaponBlock == e.getSource()) {
        state.weaponBlock = null;
        return;
      }
      PacketDistributor.sendToPlayer(p, GuardNetwork.signal(p, 0, Cue.HURT, false, 0));
    }
  }

  @SubscribeEvent
  public static void attack(AttackEntityEvent e) {
    if (CombatStatus.stunned(e.getEntity())
        || (e.getEntity() instanceof ServerPlayer p && guarding(p))) e.setCanceled(true);
  }

  public static boolean facing(Vec3 look, Vec3 incoming, boolean vertical, double angle) {
    if (!vertical) {
      look = new Vec3(look.x, 0, look.z);
      incoming = new Vec3(incoming.x, 0, incoming.z);
    }
    return incoming.lengthSqr() < 1.e-8
        || look.normalize().dot(incoming.normalize()) + 1.e-7 >= Math.cos(Math.toRadians(angle));
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void incoming(LivingIncomingDamageEvent e) {
    DamageSource src = e.getSource();
    if (src.getDirectEntity() instanceof LivingEntity a
        && CombatStatus.stunned(a)
        && !src.is(DamageTypes.THORNS)) {
      e.setCanceled(true);
      return;
    }
    if (!(e.getEntity() instanceof ServerPlayer p)
        || e.getAmount() <= 0
        || src.is(DamageTypes.THORNS)
        || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
    // A fast swing can land before its animation ends. Retire that attacker's glint
    // before the defender's block or parry particles are sent.
    if (src.getDirectEntity() instanceof Mob mob) CombatStatus.finishWindup(mob);
    State s = states.get(p);
    if (s == null) return;
    Mob melee = src.is(DamageTypes.MOB_ATTACK) && !src.is(DamageTypeTags.BYPASSES_COOLDOWN)
        && src.getDirectEntity() instanceof Mob mob && mob.swinging ? mob : null;
    if (melee != null && s.reserve.repeated(melee.getId(), now(p), e.getAmount())) {
      e.setCanceled(true);
      return;
    }
    if (s.hand == null) return;
    settle(p, s);
    Phase phase = s.clock.phase(now(p));
    if (phase == Phase.IDLE || phase == Phase.BROKEN) return;
    boolean perfect = phase == Phase.PERFECT;
    boolean block = phase == Phase.BLOCK;
    boolean fall = src.is(DamageTypes.FALL), blast = src.is(DamageTypeTags.IS_EXPLOSION);
    boolean shot = src.is(DamageTypeTags.IS_PROJECTILE);
    if (fall) {
      if (!Rules.falls.get() || !perfect || p.getXRot() < 45) return;
    } else {
      if (src.is(DamageTypeTags.BYPASSES_SHIELD)
          || src.getEntity() == p
          || (blast && !Rules.blasts.get())
          || (shot && !Rules.projectiles.get())
          || (!shot && !blast && !(src.getDirectEntity() instanceof LivingEntity))) return;
      Vec3 at = src.getSourcePosition();
      if (at == null && src.getDirectEntity() != null) at = src.getDirectEntity().position();
      if (at == null) return;
      Vec3 direction = at.subtract(p.getEyePosition());
      if (shot
          && src.getDirectEntity() instanceof Projectile proj
          && proj.getDeltaMovement().lengthSqr() > .001)
        direction = proj.getDeltaMovement().scale(-1);
      if (!facing(p.getLookAngle(), direction, shot || blast, Rules.arc.get())) return;
    }
    if (block && !Rules.block.get()) return;
    if (block) {
      s.observe(p);
      if (!s.reserve.canRaise()) {
        s.breakGuard(p);
        return;
      }
      if (melee != null) s.reserve.remember(melee.getId(), now(p), e.getAmount());
      s.reserve.block();
      if (!p.getAbilities().instabuild) {
        int amount = Rules.blockCost.get() * 100;
        s.reserve.spend(amount);
        Endurance.drain(p, amount);
      }
      s.sync(p);
    }
    if (block && !s.shield) {
      s.weaponBlock = src;
      e.setAmount((float) (e.getAmount() * (1 - Rules.reduction.get())));
    } else e.setCanceled(true);
    if (!block) s.clock.intercept(now(p), Rules.follow.get());
    if (!block && !blast && src.getDirectEntity() instanceof Projectile proj) {
      double speed = Math.clamp(proj.getDeltaMovement().length(), .4, 4);
      proj.setOwner(p);
      Vec3 aim = p.getLookAngle();
      proj.shoot(aim.x, aim.y, aim.z, (float) speed, 0);
      if (proj instanceof AbstractArrow arrow) {
        s.returnedArrow = arrow.getId();
        s.returnedAt = arrow.tickCount;
      }
      proj.hasImpulse = true;
      proj.hurtMarked = true;
    }
    if (!block && !shot && !blast && src.getDirectEntity() instanceof LivingEntity attacker) {
      boolean immune = CombatStatus.immune(attacker);
      if (perfect && !immune) {
        int base = s.shield ? Rules.shieldStun.get() : Rules.weaponStun.get();
        var bonus = NeoForge.EVENT_BUS.post(new PerfectParry(p, attacker, base));
        CombatStatus.stagger(attacker, Math.clamp(bonus.ticks, 0, 240));
      }
      if (!immune)
        attacker.knockback(
            perfect ? .49 : .23, p.getX() - attacker.getX(), p.getZ() - attacker.getZ());
      float damage = (float) Math.min(Rules.cap.get(), e.getAmount() * Rules.reflect.get());
      if (perfect && damage > 0) attacker.hurt(p.damageSources().thorns(p), damage);
    }
    if (perfect && s.shield && !fall) pulse(p, src.getDirectEntity(), e.getAmount());
    if (fall) p.resetFallDistance();
    var cue = block ? Cue.BLOCK : perfect ? Cue.PERFECT : Cue.PARRY;
    s.show(p, cue);
    Impact.guard(p, cue, s.shield, fall);
    int wear = perfect ? 1 : block ? 4 : 2;
    s.stack.hurtAndBreak(
        wear,
        p,
        s.hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);
    if (block && !s.reserve.canRaise()) s.breakGuard(p);
    else if (s.stack.isEmpty()) interrupt(p, Rules.lock.get());
    else if (s.clock.phase(now(p)) == Phase.IDLE) clear(p, s, Cue.LOWER);
  }

  /** The direct attacker already received a counter. Catch nearby hostiles in front once. */
  private static void pulse(ServerPlayer p, Entity direct, float incoming) {
    double radius = Rules.wave.get();
    if (radius <= 0) return;
    var area = p.getBoundingBox().inflate(radius);
    float amount = (float) Math.min(Rules.cap.get(), incoming * Rules.pulseDamage.get());
    for (var mob : p.level().getEntitiesOfClass(Mob.class, area)) {
      if (mob == direct
          || !mob.isAlive()
          || mob.isAlliedTo(p)
          || CombatStatus.immune(mob)
          || !(mob instanceof net.minecraft.world.entity.monster.Enemy || mob.getTarget() == p)
          || mob instanceof OwnableEntity pet && pet.getOwner() != null
          || mob.distanceToSqr(p) > radius * radius
          || !facing(p.getLookAngle(), mob.position().subtract(p.position()), false, 45)
          || !p.hasLineOfSight(mob)) continue;
      CombatStatus.stagger(mob, Rules.shieldStun.get());
      mob.knockback(.35, p.getX() - mob.getX(), p.getZ() - mob.getZ());
      if (amount > 0) mob.hurt(p.damageSources().thorns(p), amount);
    }
  }
}
