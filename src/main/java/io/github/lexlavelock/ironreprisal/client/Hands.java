package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.*;
import io.github.lexlavelock.ironreprisal.GuardNetwork.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class Hands {
  public static final KeyMapping GUARD = key("guard", 1), ONLY = key("only", 4);

  private static KeyMapping key(String id, int button) {
    return new KeyMapping(
        "key.iron_reprisal." + id,
        KeyConflictContext.IN_GAME,
        InputConstants.Type.MOUSE,
        button,
        "key.categories.iron_reprisal");
  }

  @SubscribeEvent
  public static void mappings(RegisterKeyMappingsEvent e) {
    e.register(GUARD);
    e.register(ONLY);
  }

  private record Pose(InteractionHand hand, int item, int start, long seq, float initial) {}

  private record Release(Pose pose, float start) {}

  private static final Map<Player, Release> lowering = new WeakHashMap<>();
  private static final Map<Player, Pose> poses = new WeakHashMap<>();

  private record Contact(
      int tick, float offset, boolean weapon, float parry, float carry, float twist) {
    float roll(Player p, float partial) {
      float t = p.tickCount - tick + partial - offset;
      return weapon ? BladeImpact.sample(t, parry, twist, true)
          : GuardTravel.reaction(t, parry, twist, true);
    }

    float displacement(Player p, float partial) {
      float t = p.tickCount - tick + partial - offset;
      return weapon ? BladeImpact.sample(t, parry, carry, false)
          : GuardTravel.response(t, parry, carry);
    }
  }

  private static final Map<Player, Contact> recoil = new WeakHashMap<>();
  private static long next, active, pulseTime;
  private static int response;
  private static boolean locked, consumed;
  private static LocalPlayer owner;

  private static boolean shared() {
    return GUARD.getKey().equals(Minecraft.getInstance().options.keyUse.getKey());
  }

  public static boolean guardKeyDown() {
    return ONLY.isDown()
        || (shared() ? Minecraft.getInstance().options.keyUse.isDown() : GUARD.isDown());
  }

  public static boolean disabled() {
    return CombatStatus.stunned(Minecraft.getInstance().player);
  }

  public static boolean raised() {
    return active != 0;
  }

  public static boolean usingAbility(Player p) {
    return p.isUsingItem() && !Loadout.shield(p.getUseItem());
  }

  public static boolean guarding(LivingEntity e) {
    return e instanceof Player p && current(p) != null;
  }

  static boolean posing(Player p, InteractionHand hand) {
    var held = current(p);
    if (held != null) return held.hand == hand;
    var tail = lowering.get(p);
    return tail != null && tail.pose.hand == hand && p.tickCount - tail.start < 6;
  }

  private static Pose current(Player p) {
    var pose = poses.get(p);
    if (pose == null
        || !p.isAlive()
        || CombatStatus.stunned(p)
        || p.isSpectator()
        || Item.getId(p.getItemInHand(pose.hand).getItem()) != pose.item) return null;
    return pose;
  }

  private static boolean valid(LocalPlayer p) {
    var mc = Minecraft.getInstance();
    return p != null
        && p.isAlive()
        && !p.isSpectator()
        && !disabled()
        && mc.screen == null
        && !mc.isPaused()
        && mc.getConnection() != null
        && !usingAbility(p);
  }

  public static boolean interceptUse() {
    return raised() && guardKeyDown() && valid(Minecraft.getInstance().player);
  }

  // Called only after both vanilla hands have passed, including block and entity interaction.
  public static void unusedPress() {
    var p = Minecraft.getInstance().player;
    if (p == null || !shared() || !guardKeyDown() || locked || consumed) return;
    if (p.getMainHandItem().is(Loadout.RESERVED) || p.getOffhandItem().is(Loadout.RESERVED)) return;
    raise(p);
  }

  public static void beginUse() {
    consumed = true;
  }

  public static void bothPassed() {
    consumed = false;
    unusedPress();
  }

  @SubscribeEvent
  public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
    ModList.get().getModContainerById(IronReprisal.ID).orElseThrow()
        .registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    if (ModList.get().isLoaded("punchy")) event.enqueueWork(() -> {
      SwordGrip.install();
      BashPunchy.install();
    });
  }

  private static void raise(LocalPlayer p) {
    if (active != 0 || locked || !valid(p)) return;
    var hand = Loadout.choose(p);
    if (hand == null) return;
    var stack = p.getItemInHand(hand);
    if (Loadout.shield(stack) && !p.isUsingItem()) p.startUsingItem(hand);
    active = ++next;
    owner = p;
    int item = Item.getId(stack.getItem());
    beginPose(p, hand, item, active);
    BashClient.guardInput(active);
    if (!Loadout.shield(stack)) animate(p, hand);
    PacketDistributor.sendToServer(
        new Input(active, true, hand == InteractionHand.OFF_HAND, Item.getId(stack.getItem())));
  }

  private static void beginPose(Player p, InteractionHand hand, int item, long seq) {
    var tail = lowering.remove(p);
    float initial = 0;
    if (tail != null && tail.pose.hand == hand && tail.pose.item == item) {
      String profile = TwoHandGuard.profile(p, hand);
      initial = GuardTravel.weight(tail.pose.initial, p.tickCount - tail.pose.start,
          Loadout.shield(p.getItemInHand(hand)) ? 3.8f : 20 * GuardMotion.lift(profile),
          p.tickCount - tail.start, profile);
    }
    if (initial == 0) recoil.remove(p);
    poses.put(p, new Pose(hand, item, p.tickCount, seq, initial));
  }

  private static void lower(boolean notify) {
    long id = active;
    active = 0;
    BashClient.guardInput(0);
    if (id != 0 && notify && Minecraft.getInstance().getConnection() != null)
      PacketDistributor.sendToServer(new Input(id, false, false, 0));
    if (owner != null) {
      remove(owner);
      if (owner.isUsingItem() && Loadout.shield(owner.getUseItem())) owner.stopUsingItem();
    }
    stop();
  }

  private static void remove(Player p) {
    Pose pose = poses.remove(p);
    if (pose != null) {
      lowering.put(p, new Release(pose, p.tickCount));
    } else {
      lowering.remove(p);
      recoil.remove(p);
    }
    if (ModList.get().isLoaded("emf_compat_core")) BashClient.Emf.clear(p);
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post e) {
    var p = Minecraft.getInstance().player;
    if (ModList.get().isLoaded("punchy")) {
      TwoHandGuard.prepare(p);
      SwordGrip.prepare(p);
    }
    if (p != owner && owner != null) {
      lower(false);
      owner = null;
      locked = consumed = false;
    }
    if (!valid(p)) {
      if (raised()) lower(true);
      locked = guardKeyDown();
      return;
    }
    boolean down = guardKeyDown();
    if (!down) {
      locked = false;
      consumed = false;
    }
    boolean dedicated = ONLY.isDown() || !shared();
    boolean requested = BashClient.bufferGuard(down, dedicated, raised(), locked);
    if (raised()
        && (!down
            || current(p) == null
            || (Loadout.shield(p.getItemInHand(current(p).hand)) && !p.isUsingItem()))) {
      lower(true);
      locked = down;
    } else if (requested
        && !locked
        && !raised()
        && (dedicated || p.isUsingItem() && Loadout.shield(p.getUseItem()) || !down && !consumed))
      raise(p);
    if (raised()) {
      p.setSprinting(false);
      var pose = current(p);
      if (pose != null && !Loadout.shield(p.getItemInHand(pose.hand))) animate(p, pose.hand);
    }
  }

  @SubscribeEvent
  public static void reset(ClientPlayerNetworkEvent.LoggingOut e) {
    TwoHandGuard.prepare(null);
    if (ModList.get().isLoaded("punchy")) SwordGrip.prepare(null);
    lower(false);
    owner = null;
    poses.clear();
    lowering.clear();
    recoil.clear();
    next = 0;
    locked = consumed = false;
    response = 0;
  }

  @SubscribeEvent
  public static void slow(MovementInputUpdateEvent e) {
    if (!raised() || e.getEntity().isUsingItem()) return;
    e.getInput().forwardImpulse *= Rules.speed.get().floatValue();
    e.getInput().leftImpulse *= Rules.speed.get().floatValue();
  }

  @SubscribeEvent
  public static void camera(ViewportEvent.ComputeCameraAngles e) {
    ReprisalFeedback.camera(e, response, pulseTime, 100, 190);
  }

  @SubscribeEvent
  public static void preventAttack(InputEvent.InteractionKeyMappingTriggered e) {
    if (e.isAttack() && (raised() || disabled())) {
      e.setSwingHand(false);
      e.setCanceled(true);
    }
  }

  public static void receive(Signal msg) {
    var mc = Minecraft.getInstance();
    if (mc.level == null
        || !(mc.level.getEntity(msg.entity()) instanceof Player p)
        || !p.getUUID().equals(msg.owner())) return;
    boolean mine = p == mc.player;
    if (msg.cue() == Cue.HIT || msg.cue() == Cue.KILL || msg.cue() == Cue.HURT) {
      if (mine) CombatReticle.impact(msg.cue());
      return;
    }
    if (msg.cue() == Cue.SPEND || msg.cue() == Cue.DRAIN) {
      if (mine && ModList.get().isLoaded("parcool"))
        Energy.debit(mc.player, msg.value(), msg.cue() == Cue.DRAIN);
      return;
    }
    if (mine && msg.seq() != active && msg.cue() != Cue.BREAK) {
      // The result of a quick tap can arrive just after button-up.
      var tail = lowering.get(p);
      if (active != 0
          || tail == null
          || tail.pose.seq != msg.seq()
          || p.tickCount - tail.start >= 5
          || (msg.cue() != Cue.PARRY && msg.cue() != Cue.PERFECT)) return;
    }
    if (mine) CombatReticle.impact(msg.cue());
    switch (msg.cue()) {
      case RAISE -> {
        if (!mine) {
          var previous = poses.get(p);
          if (previous == null || previous.seq != msg.seq())
            beginPose(p, msg.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                msg.value(), msg.seq());
        }
      }
      case REJECT, LOWER, BREAK -> {
        if (mine) {
          lower(false);
          locked = guardKeyDown();
          if (msg.cue() == Cue.BREAK) ReprisalFeedback.block(true);
        } else remove(p);
      }
      case PERFECT, PARRY, BLOCK -> {
        Contact previous = recoil.get(p);
        boolean weapon = !Loadout.shield(p.getItemInHand(
            msg.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
        // A packet can arrive late in the client tick. Never skip the start of a short catch.
        float offset = weapon ? mc.getTimer().getGameTimeDeltaPartialTick(true) : 0;
        if (previous != null && previous.weapon != weapon) previous = null;
        float carry = previous == null ? 0 : previous.displacement(p, offset);
        float parry = msg.cue() == Cue.PERFECT ? 1 : msg.cue() == Cue.PARRY ? .78f : 0;
        recoil.put(p, new Contact(p.tickCount, offset, weapon, parry, carry,
            previous == null ? 0 : previous.roll(p, offset)));
        if (mine) {
          response = msg.cue() == Cue.PERFECT ? 2 : msg.cue() == Cue.PARRY ? 1 : 0;
          pulseTime = System.currentTimeMillis();
          if (response == 0) ReprisalFeedback.block(false);
          // Impact is an additive impulse. Never replay the draw on contact.
        }
      }
      default -> {}
    }
  }

  private static final class Energy {
    static void debit(LocalPlayer p, int amount, boolean relative) {
      var stamina = com.alrex.parcool.api.stamina.AbstractLocalStamina.get(p);
      if (stamina != null && amount > 0) {
        stamina.consume(relative ? amount * stamina.max() / 10000d : amount);
        stamina.sync();
      }
    }
  }

  private static int requestedAt;
  private static long clip;
  private static boolean punchyRelease;
  private static String currentClip = "";

  static boolean requests(String name) {
    return raised() && name.equals(currentClip);
  }

  private static void stop() {
    if (clip != 0) BashPunchy.releaseGuard(clip, currentClip);
    clip = 0;
    currentClip = "";
  }

  private static void animate(LocalPlayer p, InteractionHand hand) {
    if (!ModList.get().isLoaded("punchy")) return;
    // A brief change of perspective should not restart the draw. The same
    // live guard can resume as soon as the hands are visible again.
    if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
    var profile = TwoHandGuard.profile(p, hand);
    var name = "iron_reprisal_guard_" + profile + "_" + (right(p, hand) ? "right" : "left");
    if (name.equals(currentClip)
        && clip != 0
        && ((p.tickCount >= requestedAt && p.tickCount - requestedAt < 3)
              || BashPunchy.owns(clip, hand))) return;
    stop();
    float lift = GuardMotion.lift(profile);
    Pose pose = poses.get(p);
    float age = Math.max(0, p.tickCount - pose.start) / 20f + lift * pose.initial;
    requestedAt = p.tickCount;
    currentClip = name;
    clip = BashPunchy.guard(name, hand, profile.equals("single"), age);
    punchyRelease = clip != 0;
  }

  static boolean right(Player p, InteractionHand hand) {
    return (p.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
  }

  static float shieldLift(Player p, boolean right, float partial) {
    var pose = current(p);
    float released = -1;
    if (pose == null) {
      var tail = lowering.get(p);
      if (tail == null) return 0;
      released = p.tickCount - tail.start + partial;
      if (released >= 4.6f) return 0;
      pose = tail.pose;
    }
    if (right(p, pose.hand) != right || !p.getItemInHand(pose.hand).is(net.minecraft.world.item.Items.SHIELD))
      return 0;
    return GuardTravel.weight(pose.initial, p.tickCount - pose.start + partial, 7.8f, released, "single");
  }

  static float shieldResponse(Player p, boolean right, float partial) {
    var contact = recoil.get(p);
    if (contact == null) return 0;
    var pose = current(p);
    float fade = 1;
    if (pose == null) {
      var release = lowering.get(p);
      if (release == null || p.swinging || p.isUsingItem() || BashClient.bashing(p)) return 0;
      pose = release.pose;
      if (Item.getId(p.getItemInHand(pose.hand).getItem()) != pose.item) return 0;
      fade = GuardTravel.shieldFade(p.tickCount - release.start + partial);
    }
    if (right(p, pose.hand) != right || !Loadout.shield(p.getItemInHand(pose.hand))) return 0;
    return fade * contact.displacement(p, partial);
  }

  static GuardMotion.Frame weaponFrame(Player p, float partial) {
    var pose = current(p);
    float time = p.tickCount + partial;
    float released = -1;
    if (pose == null) {
      Release release = lowering.get(p);
      if (release == null) return null;
      pose = release.pose;
      released = time - release.start;
      if (released < 0
          || released >= 6
          || !p.isAlive()
          || p.isSpectator()
          || p.swinging
          || p.isUsingItem()
          || Item.getId(p.getItemInHand(pose.hand).getItem()) != pose.item) {
        lowering.remove(p);
        recoil.remove(p);
        if (ModList.get().isLoaded("emf_compat_core")) BashClient.Emf.clear(p);
        return null;
      }
    }
    if (Loadout.shield(p.getItemInHand(pose.hand))) return null;
    Contact contact = recoil.get(p);
    return GuardMotion.sample(
        TwoHandGuard.profile(p, pose.hand),
        right(p, pose.hand),
        time - pose.start,
        pose.initial,
        released,
        contact == null ? 0 : contact.displacement(p, partial),
        contact == null ? 0 : contact.roll(p, partial));
  }

  public static void hand(
      AbstractClientPlayer p, InteractionHand hand, ItemStack shown, float partial, PoseStack stack) {
    if (clip != 0 || shown.isEmpty() || !shown.is(p.getItemInHand(hand).getItem())) return;
    if (Loadout.shield(shown)) {
      if (ModList.get().isLoaded("punchy") && BashPunchy.ownsHand(hand)) return;
      float reaction = shieldResponse(p, right(p, hand), partial);
      if (reaction != 0) {
        stack.translate(0, -.042f * reaction, .13f * reaction);
        stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-4 * reaction));
      }
      return;
    }
    var frame = weaponFrame(p, partial);
    if (frame == null
        || frame.right() != right(p, hand)
        || (lowering.containsKey(p) && ModList.get().isLoaded("punchy") && punchyRelease)) return;
    float sign = frame.right() ? 1 : -1;
    float f = frame.weight();
    // Rotate at the grip before vanilla applies its hand offset. A single
    // rotation between poses keeps the pommel low throughout the draw.
    stack.translate(.56f * sign, -.52f, -.72f);
    float reaction = frame.impact();
    stack.translate(-.14142136f * sign * f, .08f * f - .060f * reaction,
        .14142136f * f + .176f * reaction);
    stack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sign * 11 * frame.twist()));
    stack.mulPose(new org.joml.Quaternionf().slerp(
        sign > 0 ? RIGHT_BLOCK : LEFT_BLOCK, f));
    stack.translate(-.56f * sign, .52f, .72f);
  }

  private static final org.joml.Quaternionf RIGHT_BLOCK = classic(1), LEFT_BLOCK = classic(-1);

  private static org.joml.Quaternionf classic(float side) {
    float rad = net.minecraft.util.Mth.DEG_TO_RAD;
    return new org.joml.Quaternionf().rotationXYZ(-102.25f * rad, side * 13.365f * rad, side * 78.05f * rad);
  }

  static Runnable pose(Player p, HumanoidModel<?> model, float partial) {
    var frame = weaponFrame(p, partial);
    Runnable restore;
    if (frame != null) {
      boolean classic = !frame.dual() && !ModList.get().isLoaded("punchy");
      restore = classic ? GuardMotion.classic(model, frame) : GuardMotion.body(p, model, frame);
    } else {
      var pose = current(p);
      if (pose == null && lowering.containsKey(p)) pose = lowering.get(p).pose;
      if (pose == null) {
        GuardMotion.remember(p, model);
        return null;
      }
      if (!Loadout.shield(p.getItemInHand(pose.hand))) return null;
      boolean right = right(p, pose.hand);
      var arm = right ? model.rightArm : model.leftArm;
      var saved = arm.storePose();
      if (p.getItemInHand(pose.hand).is(Items.SHIELD)) {
        var release = lowering.get(p);
        float released = release == null ? -1 : p.tickCount - release.start + partial;
        float weight = GuardTravel.weight(pose.initial, p.tickCount - pose.start + partial,
            3.4f, released, "single");
        GuardMotion.shield(model, right, weight, released >= 0);
      }
      float hit = shieldResponse(p, right, partial);
      arm.xRot += .15f * hit;
      arm.z += 1.14f * hit;
      var sleeve =
          model instanceof PlayerModel<?> pm ? (right ? pm.rightSleeve : pm.leftSleeve) : null;
      var old = sleeve == null ? null : sleeve.storePose();
      if (sleeve != null) sleeve.copyFrom(arm);
      restore =
          () -> {
            arm.loadPose(saved);
            if (sleeve != null) sleeve.loadPose(old);
          };
    }
    if (ModList.get().isLoaded("emf_compat_core")) BashClient.Emf.save(p, model);
    return restore;
  }
}
