package io.github.lexlavelock.ironreprisal;

import io.github.lexlavelock.ironreprisal.ShieldProfiles.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "iron_reprisal")
public final class ShieldBash {
  public record Press(long seq, long guard, boolean off, int item) implements CustomPacketPayload {
    public static final Type<Press> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("iron_reprisal", "bash"));

    public Type<Press> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Press> CODEC =
        StreamCodec.of(
            (b, r) -> {
              b.writeVarLong(r.seq);
              b.writeVarLong(r.guard);
              b.writeBoolean(r.off);
              b.writeVarInt(r.item);
            },
            b -> new Press(b.readVarLong(), b.readVarLong(), b.readBoolean(), b.readVarInt()));
  }

  public enum Stage {
    START,
    RESUME,
    CANCEL,
    DENIED,
    HIT,
    MISS,
    BREAK,
    BROKEN
  }

  public record Motion(
      int entity,
      UUID owner,
      long serial,
      long request,
      long elapsed,
      int item,
      boolean off,
      Weight weight,
      Grip grip,
      Stage stage)
      implements CustomPacketPayload {
    static final Type<Motion> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("iron_reprisal", "bash_motion"));

    public Type<Motion> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Motion> CODEC =
        StreamCodec.of(
            (b, m) -> {
              b.writeVarInt(m.entity);
              b.writeUUID(m.owner);
              b.writeVarLong(m.serial);
              b.writeVarLong(m.request);
              b.writeVarLong(m.elapsed);
              b.writeVarInt(m.item);
              b.writeBoolean(m.off);
              b.writeEnum(m.weight);
              b.writeEnum(m.grip);
              b.writeEnum(m.stage);
            },
            b ->
                new Motion(
                    b.readVarInt(),
                    b.readUUID(),
                    b.readVarLong(),
                    b.readVarLong(),
                    b.readVarLong(),
                    b.readVarInt(),
                    b.readBoolean(),
                    b.readEnum(Weight.class),
                    b.readEnum(Grip.class),
                    b.readEnum(Stage.class)));
  }

  @EventBusSubscriber(modid = "iron_reprisal")
  public static final class Network {
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
      var r = event.registrar("2");
      r.playToServer(
          Press.TYPE,
          Press.CODEC,
          (m, ctx) ->
              ctx.enqueueWork(
                  () -> {
                    if (ctx.player() instanceof ServerPlayer p) request(p, m);
                  }));
      r.playToClient(
          Motion.TYPE,
          Motion.CODEC,
          (m, ctx) ->
              ctx.enqueueWork(
                  () -> io.github.lexlavelock.ironreprisal.client.BashClient.animate(m)));
    }
  }

  private record Action(
      long start,
      InteractionHand hand,
      ItemStack stack,
      Profile profile,
      Vec3 facing,
      net.minecraft.world.level.Level level,
      long serial,
      long request,
      int item) {
    Motion message(ServerPlayer p, Stage stage) {
      return new Motion(
          p.getId(),
          p.getUUID(),
          serial,
          request,
          stage == Stage.RESUME ? p.level().getGameTime() - start : 0L,
          item,
          hand == InteractionHand.OFF_HAND,
          profile.weight(),
          profile.grip(),
          stage);
    }
  }

  private static final Map<ServerPlayer, Action> actions = new WeakHashMap<>();
  private static final Map<ServerPlayer, Long> sequences = new WeakHashMap<>();
  private static long serial;
  private static final ThreadLocal<net.minecraft.world.damagesource.DamageSource> resolving =
      new ThreadLocal<>();

  public static boolean resolving(net.minecraft.world.damagesource.DamageSource source) {
    return source != null && source == resolving.get();
  }

  /** Fired once after target selection, before payback and normal damage mitigation. */
  public static final class BashDamage extends net.neoforged.bus.api.Event {
    public final ItemStack shield;
    public float amount;

    private BashDamage(ItemStack shield, float base) {
      this.shield = shield;
      this.amount = base;
    }
  }

  public static boolean active(ServerPlayer player) {
    return actions.containsKey(player);
  }

  private static boolean spartan() {
    return ModList.get().isLoaded("spartanshieldsunofficial");
  }

  private static void request(ServerPlayer p, Press m) {
    if (m.seq <= sequences.getOrDefault(p, 0L)) return;
    sequences.put(p, m.seq);
    if (!start(p, m))
      PacketDistributor.sendToPlayer(
          p,
          new Motion(
              p.getId(),
              p.getUUID(),
              0,
              m.seq,
              0L,
              0,
              false,
              Weight.STANDARD,
              Grip.NATIVE,
              Stage.DENIED));
  }

  // Key and item only identify a guard press. All gameplay values and targets come from the server.
  private static boolean start(ServerPlayer p, Press m) {
    if (!p.isAlive()
        || p.isSpectator()
        || active(p)
        || CombatStatus.stunned(p)
        || !Defense.guarding(p)
        || !Defense.shieldGuard(p)
        || Defense.guardBreakPending(p)
        || m.guard <= 0
        || m.guard != Defense.inputId(p)) return false;
    InteractionHand hand = p.getUsedItemHand();
    ItemStack item = p.getItemInHand(hand);
    if (!p.isUsingItem()
        || p.getUseItem() != item
        || !Loadout.shield(item)
        || (hand == InteractionHand.OFF_HAND) != m.off
        || Item.getId(item.getItem()) != m.item
        || p.getCooldowns().isOnCooldown(item.getItem())) return false;
    Profile profile = ShieldProfiles.resolve(item);
    if (!profile.enabled() || Endurance.available(p) < profile.stamina()) return false;
    Action action =
        new Action(
            p.level().getGameTime(),
            hand,
            item,
            profile,
            p.getLookAngle(),
            p.level(),
            ++serial,
            m.seq,
            m.item);
    actions.put(p, action);
    Defense.interrupt(p, profile.weight().duration);
    p.stopUsingItem();
    Endurance.spend(p, profile.stamina());
    p.getCooldowns().addCooldown(item.getItem(), profile.cooldown());
    p.resetAttackStrengthTicker();
    p.setSprinting(false);
    PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, action.message(p, Stage.START));
    sound(
        p,
        p.getEyePosition().add(0, -.35, 0),
        ShieldAudio.windup(profile.material()),
        .38f,
        switch (profile.weight()) {
          case LIGHT -> 1.18f;
          case STANDARD -> 1.04f;
          case TOWER -> .82f;
        });
    return true;
  }

  @SubscribeEvent
  public static void tracking(PlayerEvent.StartTracking event) {
    if (event.getTarget() instanceof ServerPlayer actor
        && event.getEntity() instanceof ServerPlayer viewer) {
      Action a = actions.get(actor);
      if (a != null && a.level == actor.level())
        PacketDistributor.sendToPlayer(viewer, a.message(actor, Stage.RESUME));
    }
  }

  @SubscribeEvent
  public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      actions.remove(p);
      sequences.remove(p);
    }
  }

  @SubscribeEvent
  public static void attack(AttackEntityEvent e) {
    if (e.getEntity() instanceof ServerPlayer p && active(p)) e.setCanceled(true);
  }

  @SubscribeEvent
  public static void tick(PlayerTickEvent.Post e) {
    if (!(e.getEntity() instanceof ServerPlayer p)) return;
    var a = actions.get(p);
    if (a == null) return;
    long age = p.level().getGameTime() - a.start;
    if (age >= a.profile.weight().duration) {
      actions.remove(p);
      return;
    }
    if (age < 0
        || p.level() != a.level
        || !p.isAlive()
        || p.isSpectator()
        || CombatStatus.stunned(p)
        || p.getItemInHand(a.hand) != a.stack
        || a.stack.isEmpty()) {
      actions.remove(p);
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, a.message(p, Stage.CANCEL));
      return;
    }
    int hit = a.profile.weight().hit;
    if (age == hit - 2) step(p, a.facing);
    if (age == hit) resolve(p, a);
  }

  // Give the accepted bash a short ground impulse. Vanilla handles friction and collisions.
  // Preserve vertical and lateral momentum and never stack extra speed on a sprint.
  private static void step(ServerPlayer p, Vec3 aim) {
    if (!p.onGround()
        || p.isPassenger()
        || p.isInWaterOrBubble()
        || p.isInLava()
        || p.getAbilities().flying
        || p.isFallFlying()
        || p.isShiftKeyDown()) return;
    Vec3 forward = new Vec3(aim.x, 0, aim.z);
    if (forward.lengthSqr() < .01) return;
    forward = forward.normalize();
    double impulse = Math.min(.21, .24 - p.getDeltaMovement().dot(forward));
    if (impulse <= 0) return;
    p.push(forward.x * impulse, 0, forward.z * impulse);
    p.hurtMarked = true;
  }

  private static LivingEntity target(ServerPlayer p, Action a) {
    Vec3 start = p.getEyePosition(), aim = a.facing;
    double reach = Math.min(p.entityInteractionRange(), a.profile.reach());
    Vec3 end = start.add(aim.scale(reach));
    var area = new AABB(start, end).inflate(.65);
    LivingEntity best = null;
    double score = Double.POSITIVE_INFINITY;
    for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, area)) {
      if (t == p
          || !t.isAlive()
          || t.isSpectator()
          || !t.isPickable()
          || t.isInvulnerable()
          || t instanceof ArmorStand
          || t.isAlliedTo(p)
          || p.isAlliedTo(t)
          || t.isPassengerOfSameVehicle(p)
          || t instanceof OwnableEntity pet && pet.getOwner() == p
          || t instanceof ServerPlayer other && !p.canHarmPlayer(other)) continue;
      AABB box = t.getBoundingBox();
      var contact = box.inflate(.36).clip(start, end);
      if (contact.isEmpty() && !box.inflate(.36).contains(start)) continue;
      Vec3 near = box.getCenter().subtract(start);
      if (near.dot(aim) < 0) continue;
      Vec3 onRay = start.add(aim.scale(Math.clamp(near.dot(aim), 0, reach)));
      Vec3 point =
          new Vec3(
              Math.clamp(onRay.x, box.minX, box.maxX),
              Math.clamp(onRay.y, box.minY, box.maxY),
              Math.clamp(onRay.z, box.minZ, box.maxZ));
      if (box.distanceToSqr(start) > reach * reach
          || !p.hasLineOfSight(t)
          || p.level()
                  .clip(
                      new ClipContext(
                          start, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
                  .getType()
              != HitResult.Type.MISS) continue;
      double rank = contact.orElse(start).distanceToSqr(start) + onRay.distanceToSqr(point) * 2;
      if (rank < score) {
        best = t;
        score = rank;
      }
    }
    return best;
  }

  private static void resolve(ServerPlayer p, Action a) {
    var t = target(p, a);
    // The tracked motion already moves the arm. A second vanilla swing fights the recoil.
    if (t == null) {
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, a.message(p, Stage.MISS));
      sound(
          p,
          p.getEyePosition().add(a.facing.scale(.75)).add(0, -.32, 0),
          SoundEvents.PLAYER_ATTACK_SWEEP,
          .55f,
          a.profile.weight().tower() ? .78f : .98f);
      return;
    }
    // A settled guard can be opened. Leave the live parry window to
    // the normal damage pipeline so an early counter still wins.
    boolean braced =
        t.isBlocking()
            && t.getLookAngle().dot(a.facing) < -.2
            && (!(t instanceof ServerPlayer defender)
                || !Defense.shieldGuard(defender)
                || Defense.isShieldBlocking(defender));
    boolean immune = CombatStatus.immune(t);
    if (braced && !immune) {
      if (t instanceof ServerPlayer defender) Defense.interrupt(defender, 16);
      t.stopUsingItem();
    }
    float base =
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new BashDamage(a.stack, a.profile.damage()))
            .amount;
    float charged = spartan() ? SpartanSupport.payback(p, a.stack) : 0;
    var source = p.damageSources().playerAttack(p);
    var previous = resolving.get();
    resolving.set(source);
    try {
      if (!Float.isFinite(base) || base < 0 || !t.hurt(source, base + charged)) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, a.message(p, Stage.MISS));
        return;
      }
    } finally {
      if (previous == null) resolving.remove();
      else resolving.set(previous);
    }
    if (!immune) {
      int stagger = a.profile.stagger() + (braced ? 4 : 0);
      if (t instanceof ServerPlayer) stagger = Math.min(8, stagger);
      if (stagger > 0) CombatStatus.stagger(t, stagger);
      int kb =
          a.stack.getEnchantmentLevel(
              p.registryAccess()
                  .lookupOrThrow(Registries.ENCHANTMENT)
                  .getOrThrow(Enchantments.KNOCKBACK));
      driveBack(p, t, a.facing, a.profile.knockback() + .1 * Math.min(kb, 3));
    }
    if (spartan()) SpartanSupport.hit(p, t, a.stack, charged);
    a.stack.hurtAndBreak(
        2, p, a.hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);
    var where =
        t.getBoundingBox().getCenter().add(a.facing.scale(-Math.min(.48, t.getBbWidth() * .5)));
    Impact.burst(p, where, braced ? 3 : 2);
    boolean broken = braced && !immune;
    PacketDistributor.sendToPlayersTrackingEntityAndSelf(
        p, a.message(p, broken ? Stage.BREAK : Stage.HIT));
    if (broken && t instanceof ServerPlayer defender)
      PacketDistributor.sendToPlayer(defender, a.message(p, Stage.BROKEN));
    var effect = ShieldAudio.hit(a.profile.material(), p.getRandom().nextInt(4));
    sound(
        p,
        where,
        effect,
        .85f,
        switch (a.profile.weight()) {
          case LIGHT -> 1.13f;
          case STANDARD -> .95f;
          case TOWER -> .79f;
        });
    if (broken) sound(p, where, SoundEvents.SHIELD_BREAK, .38f, .9f);
  }

  // HNS can rotate or cancel a second vanilla knockback using the previous combo step.
  // Resolve a single outward velocity after hurt and stun, preserving existing faster motion.
  private static void driveBack(ServerPlayer p, LivingEntity target, Vec3 aim, double strength) {
    if (!target.isAlive() || strength <= 0) return;
    double resistance =
        target.getAttributeValue(
            net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
    double push = strength * Math.clamp(1 - resistance, 0, 1);
    if (push <= 0) return;
    Vec3 away = new Vec3(target.getX() - p.getX(), 0, target.getZ() - p.getZ()).normalize();
    if (away.lengthSqr() < 1e-6) away = new Vec3(aim.x, 0, aim.z).normalize();
    if (away.lengthSqr() < 1e-6) away = Vec3.directionFromRotation(0, p.getYRot());
    Vec3 old = target.getDeltaMovement();
    double delta = Math.max(0, push - old.dot(away));
    double lift = target.onGround() ? Math.max(old.y, Math.min(.26, push * .34)) : old.y;
    target.setDeltaMovement(old.x + away.x * delta, lift, old.z + away.z * delta);
    target.hasImpulse = true;
    target.hurtMarked = true;
  }

  private static void sound(
      ServerPlayer p, Vec3 point, SoundEvent sound, float volume, float pitch) {
    if (!Rules.sounds.get()) return;
    float gain = volume * Rules.volume.get() / 100f;
    if (gain > 0)
      p.level().playSound(null, point.x, point.y, point.z, sound, SoundSource.PLAYERS, gain, pitch);
  }
}
