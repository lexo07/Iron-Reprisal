package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.lexlavelock.ironreprisal.*;
import io.github.lexlavelock.ironreprisal.ShieldProfiles.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "iron_reprisal", value = Dist.CLIENT)
public final class BashClient {
  private record Motion(
      int start,
      InteractionHand hand,
      Weight weight,
      Grip grip,
      int item,
      long ticket,
      long serial,
      boolean confirmed) {
    Motion confirm() {
      return new Motion(start, hand, weight, grip, item, ticket, serial, true);
    }

    float phase(Player p, float partial) {
      // Use the same uninterrupted clock as the Punchy clip. A late result
      // can add hit feedback, but must never pause the arm or rush its return.
      return p.tickCount - start + partial;
    }
  }

  private record Pending(Player owner, InteractionHand hand, ItemStack stack, int until) {}

  private static final Map<Player, Motion> actions = new WeakHashMap<>();
  private static final Map<Player, Long> latest = new WeakHashMap<>();
  private static long seq, waiting, guard;
  private static int expires;
  private static Pending buffered;
  private static boolean captured;

  private static final class Tap {
    boolean down;
    Pending pending;
    int lastTick = -1;
    boolean answer;

    void clear() {
      down = false;
      pending = null;
      lastTick = -1;
    }
  }

  private static final Tap normal = new Tap(), dedicated = new Tap();

  @SubscribeEvent
  public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
    ReprisalFeedback.load();
  }

  public static void guardInput(long id) {
    guard = id;
    if (id == 0) buffered = null;
  }

  private static InteractionHand shield(Player p) {
    if (p.isUsingItem()) return Loadout.shield(p.getUseItem()) ? p.getUsedItemHand() : null;
    if (Loadout.shield(p.getOffhandItem())) return InteractionHand.OFF_HAND;
    return Loadout.shield(p.getMainHandItem()) ? InteractionHand.MAIN_HAND : null;
  }

  private static boolean valid(Pending q, Player p) {
    return q != null
        && q.owner == p
        && p.tickCount <= q.until
        && p.getItemInHand(q.hand) == q.stack
        && !q.stack.isEmpty()
        && p.isAlive()
        && !p.isSpectator()
        && !Hands.disabled();
  }

  // Preserve one fresh guard tap at the end of shield recovery. Never repeat a held press.
  public static boolean bufferGuard(boolean held, boolean special, boolean active, boolean locked) {
    var mc = Minecraft.getInstance();
    var p = mc.player;
    Tap t = special ? dedicated : normal;
    int window = ReprisalFeedback.buffer();
    if (p == null
        || mc.screen != null
        || locked
        || mc.isPaused()
        || window == 0
        || Hands.disabled()) {
      t.clear();
      return held;
    }
    if (t.lastTick == p.tickCount) return t.answer;
    t.lastTick = p.tickCount;
    boolean fresh = held && !t.down;
    t.down = held;
    if (active || !special && Hands.usingAbility(p) || Loadout.consuming(p)) {
      t.pending = null;
      return t.answer = held;
    }
    var hand = shield(p);
    if (fresh && hand != null && p.getCooldowns().isOnCooldown(p.getItemInHand(hand).getItem()))
      t.pending = new Pending(p, hand, p.getItemInHand(hand), p.tickCount + window);
    if (!valid(t.pending, p) || t.pending.hand != hand) {
      t.pending = null;
      return t.answer = held;
    }
    if (p.getCooldowns().isOnCooldown(t.pending.stack.getItem())) return t.answer = false;
    t.pending = null;
    return t.answer = true;
  }

  public static void animate(ShieldBash.Motion msg) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) return;
    if (msg.stage() == ShieldBash.Stage.BROKEN) {
      ReprisalFeedback.block(true);
      return;
    }
    if (!(mc.level.getEntity(msg.entity()) instanceof Player p) || !msg.owner().equals(p.getUUID()))
      return;
    if (p == mc.player && msg.request() == waiting) waiting = 0;
    if (msg.stage() == ShieldBash.Stage.DENIED) return;
    long last = latest.getOrDefault(p, 0L);
    if (msg.serial() < last) return;
    if (msg.stage() == ShieldBash.Stage.CANCEL) {
      latest.put(p, msg.serial());
      stop(p);
      return;
    }
    if (msg.stage() == ShieldBash.Stage.HIT
        || msg.stage() == ShieldBash.Stage.BREAK
        || msg.stage() == ShieldBash.Stage.MISS) {
      var live = actions.get(p);
      if (live == null || msg.serial() != live.serial || live.confirmed) return;
      actions.put(p, live.confirm());
      if (p == mc.player && msg.stage() != ShieldBash.Stage.MISS)
        ReprisalFeedback.bash(msg.weight(), msg.stage() == ShieldBash.Stage.BREAK);
      return;
    }
    if (msg.serial() == last) return;
    latest.put(p, msg.serial());
    stop(p);
    var hand = msg.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    // The live windup and its audio arrive together. Only a late tracking
    // snapshot seeks into the clip, using elapsed server ticks (no world clock skew).
    long age = msg.stage() == ShieldBash.Stage.RESUME ? Math.max(0, msg.elapsed()) : 0;
    if (age >= msg.weight().duration || Item.getId(p.getItemInHand(hand).getItem()) != msg.item())
      return;
    long ticket = 0;
    if (p == mc.player
        && ModList.get().isLoaded("punchy")
        && mc.options.getCameraType().isFirstPerson())
      ticket = BashPunchy.start(p, hand, msg.weight(), (int) age);
    actions.put(
        p,
        new Motion(
            p.tickCount - (int) age,
            hand,
            msg.weight(),
            msg.grip(),
            msg.item(),
            ticket,
            msg.serial(),
            age >= msg.weight().hit));
  }

  private static void stop(Player p) {
    Motion m = actions.remove(p);
    if (m == null) return;
    if (m.ticket != 0) BashPunchy.releaseBash(m.ticket, p.tickCount - m.start < m.weight.duration);
    if (ModList.get().isLoaded("emf_compat_core")) Emf.clear(p);
  }

  @SubscribeEvent
  public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
    for (Player p : new ArrayList<>(actions.keySet())) stop(p);
    latest.clear();
    seq = waiting = guard = 0;
    captured = false;
    buffered = null;
    normal.clear();
    dedicated.clear();
    ReprisalFeedback.reset();
  }

  private static boolean mapped(int button, int key, int scan) {
    var options = Minecraft.getInstance().options;
    for (var mapping : options.keyMappings) {
      if (mapping != options.keyAttack
          && !mapping.getName().equals("key.spartanshieldsunofficial.alt_shield_bash")) continue;
      if (!mapping.isUnbound()
          && (button >= 0 ? mapping.matchesMouse(button) : mapping.matches(key, scan))) return true;
    }
    return false;
  }

  private static boolean ready(Player p, InteractionHand hand) {
    return guard > 0
        && p.isUsingItem()
        && p.getUsedItemHand() == hand
        && Loadout.shield(p.getUseItem())
        && (Hands.raised() || p.isBlocking())
        && !p.getCooldowns().isOnCooldown(p.getUseItem().getItem());
  }

  private static void send(Player p, InteractionHand hand) {
    buffered = null;
    waiting = ++seq;
    expires = p.tickCount + 30;
    PacketDistributor.sendToServer(
        new ShieldBash.Press(
            waiting,
            guard,
            hand == InteractionHand.OFF_HAND,
            Item.getId(p.getItemInHand(hand).getItem())));
  }

  private static boolean heldOrRouting(Player p) {
    return Hands.raised() || Hands.guardKeyDown() && !Hands.usingAbility(p);
  }

  private static boolean press() {
    var mc = Minecraft.getInstance();
    var p = mc.player;
    if (p == null
        || mc.screen != null
        || mc.isPaused()
        || p.isSpectator()
        || !p.isAlive()
        || Hands.disabled()) return false;
    if (motion(p) != null || waiting != 0 && p.tickCount < expires) return true;
    var hand = shield(p);
    if (hand == null) return false;
    if (ready(p, hand)) {
      send(p, hand);
      return true;
    }
    if (!heldOrRouting(p) || Hands.usingAbility(p) || Loadout.consuming(p)) return false;
    int window = ReprisalFeedback.buffer();
    if (window == 0) return false;
    if (!valid(buffered, p))
      buffered = new Pending(p, hand, p.getItemInHand(hand), p.tickCount + window);
    return true;
  }

  // Handle the physical edge before HNS can convert it to a sword charge.
  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void mouse(InputEvent.MouseButton.Pre e) {
    if (!mapped(e.getButton(), -1, -1)) return;
    if (e.getAction() == 1 && press()) {
      captured = true;
      e.setCanceled(true);
    } else if (e.getAction() == 0 && captured) {
      captured = false;
      Minecraft.getInstance().options.keyAttack.setDown(false);
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void key(InputEvent.Key e) {
    if (e.getAction() != 1 || !mapped(-1, e.getKey(), e.getScanCode()) || !press()) return;
    var attack = Minecraft.getInstance().options.keyAttack;
    if (attack.matches(e.getKey(), e.getScanCode())) {
      attack.consumeClick();
      attack.setDown(false);
    }
  }

  public static boolean bashing(Player p) {
    return p != null && motion(p) != null;
  }

  private static Motion motion(Player p) {
    var m = actions.get(p);
    if (m == null) return null;
    if (!p.isAlive()
        || p.isRemoved()
        || p.isSpectator()
        || p.level() != Minecraft.getInstance().level
        || p.tickCount - m.start >= m.weight.duration
        || (p == Minecraft.getInstance().player && Hands.disabled())
        || Item.getId(p.getItemInHand(m.hand).getItem()) != m.item
        || !Loadout.shield(p.getItemInHand(m.hand))) {
      stop(p);
      return null;
    }
    return m;
  }

  private static float ease(float t) {
    t = Mth.clamp(t, 0, 1);
    return t * t * (3 - 2 * t);
  }

  static float shieldLift(Player player, boolean right, float partial) {
    Motion motion = motion(player);
    if (motion == null || Hands.right(player, motion.hand) != right) return 0;
    if (!player.getItemInHand(motion.hand).is(net.minecraft.world.item.Items.SHIELD)) return 0;
    // Keep the raised guard through anticipation. By contact the authored
    // bash owns the entire pose, including the overshoot and recovery.
    float phase = motion.phase(player, partial) / motion.weight.hit;
    return 1 - ease((phase - .28f) / .72f);
  }

  public static ItemStack keepGrip(Player player, InteractionHand hand, ItemStack shown) {
    var held = player.getItemInHand(hand);
    if (shown == held || shown.isEmpty() || held.isEmpty() || !ItemStack.isSameItem(shown, held)
        || shown.getDamageValue() >= held.getDamageValue()) return shown;
    var bash = motion(player);
    if ((bash == null || bash.hand != hand) && !Hands.posing(player, hand)) return shown;
    // A durability packet replaces the client stack. A change to any other
    // component must still go through the normal item swap.
    var worn = shown.copy();
    worn.setDamageValue(held.getDamageValue());
    return ItemStack.matches(worn, held) ? held : shown;
  }

  public static void hand(LivingEntity actor, ItemStack shown, ItemDisplayContext view, PoseStack poses) {
    var mc = Minecraft.getInstance();
    if (!(actor instanceof Player p)) return;
    boolean third = view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    if (third) {
      // Vanilla changes the held shield's display transform on the first
      // frame of use. Interpolate that change independently for each arm.
      if (!shown.is(net.minecraft.world.item.Items.SHIELD)) return;
    } else if (p != mc.player || !view.firstPerson() || !Loadout.shield(shown)) return;
    boolean left = view == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
        || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    var hand = left == (p.getMainArm() == HumanoidArm.LEFT)
        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    if (!p.getItemInHand(hand).is(shown.getItem())) return;
    if (third) {
      ShieldGrip.apply(p, shown, view, poses, mc.getTimer().getGameTimeDeltaPartialTick(true),
          p.isUsingItem() && p.getUsedItemHand() == hand, -1, false);
      return;
    }
    var m = motion(p);
    if (m != null && m.hand != hand) m = null;
    // A queued Punchy bash already owns the hand. Do not insert a frame
    // of the fallback between the stock shield pose and the first key.
    if (ModList.get().isLoaded("punchy") && BashPunchy.ownsHand(hand)
        && (m == null || m.ticket != 0)) return;
    float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
    float age = m == null ? -1 : m.phase(p, partial) * m.weight.rate();
    ShieldGrip.apply(p, shown, view, poses, partial, p.isUsingItem() && p.getUsedItemHand() == hand,
        age, m != null && m.weight.tower());
  }

  private static Motion thirdPerson(Player p) {
    var m = motion(p);
    if (m == null) return null;
    if (CombatStatus.stunned(p)) {
      if (ModList.get().isLoaded("emf_compat_core")) Emf.clear(p);
      return null;
    }
    return m;
  }

  public static void grip(Player p, HumanoidArm arm, PoseStack poses) {
    var m = thirdPerson(p);
    if (m == null) {
      if (arm == p.getMainArm())
        GuardMotion.grip(p, poses, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
      return;
    }
    if ((arm == p.getMainArm()) != (m.hand == InteractionHand.MAIN_HAND)) return;
    float age = m.phase(p, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    int hit = m.weight.hit;
    float turn =
        ease(age / (hit - .25f))
            * (1 - ease((age - hit - .65f) / ((m.weight.tower() ? 7f : 5.6f) / m.weight.rate())));
    // The wrist is ten model pixels down the arm. Rotate the shield around
    // its grip in the arm's frame so the face follows the keyframed drive.
    float side = arm == HumanoidArm.RIGHT ? -1 : 1;
    if (m.grip == Grip.NATIVE) return;
    if (m.grip == Grip.FLAT) {
      // Spartan's basic shields use a flat generated model. Its baked
      // 60/-40 degree display transform already supplies part of the turn.
      poses.translate(side * (.09375f - .04f * turn), .625f + .145f * turn, -.1875f * (1 - turn));
      poses.mulPose(Axis.ZP.rotationDegrees(side * 17f * turn));
      poses.mulPose(Axis.XP.rotationDegrees(60f * turn));
      poses.translate(-side * .09375f, -.625f, .1875f);
    } else {
      poses.translate(0, .625f, 0);
      poses.mulPose(Axis.ZP.rotationDegrees(side * 67f * turn));
      poses.translate(0, -.625f, 0);
    }
  }

  public static Runnable pose(Player p, HumanoidModel<?> model, float partial) {
    var m = thirdPerson(p);
    if (m == null) return Hands.pose(p, model, partial);
    boolean right = (p.getMainArm() == HumanoidArm.RIGHT) == (m.hand == InteractionHand.MAIN_HAND);
    float age = m.phase(p, partial);
    var restore = BashBody.apply(model, right, m.weight.tower(), age * m.weight.rate());
    if (ModList.get().isLoaded("emf_compat_core")) Emf.save(p, model);
    return restore;
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void tick(ClientTickEvent.Post e) {
    var mc = Minecraft.getInstance();
    var p = mc.player;
    if (p == null || p.tickCount >= expires) waiting = 0;
    if (buffered != null) {
      if (p == null
          || mc.screen != null
          || mc.isPaused()
          || !valid(buffered, p)
          || !heldOrRouting(p)
          || Hands.usingAbility(p)) buffered = null;
      else if (waiting == 0 && motion(p) == null && ready(p, buffered.hand)) send(p, buffered.hand);
    }
    if (actions.isEmpty()) return;
    for (Player actor : new ArrayList<>(actions.keySet())) {
      motion(actor);
    }
  }

  static final class Emf {
    static final String SOURCE = "iron_reprisal_bash";

    static {
      strm.emfcompat.core.PoseManager.setSourcePriority(SOURCE, 80);
    }

    static void save(Player p, HumanoidModel<?> model) {
      var left = new strm.emfcompat.core.PoseSnapshot(model.leftArm).blended(1);
      var right = new strm.emfcompat.core.PoseSnapshot(model.rightArm).blended(1);
      var torso = new strm.emfcompat.core.PoseSnapshot(model.body).blended(1);
      strm.emfcompat.core.PoseManager.savePoses(
          p.getUUID(), SOURCE, left, right, Map.of("body", torso));
    }

    static void clear(Player p) {
      strm.emfcompat.core.PoseManager.clearPoses(p.getUUID(), SOURCE);
    }
  }
}
