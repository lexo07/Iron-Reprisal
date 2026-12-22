package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

  private record Pose(InteractionHand hand, int item, int start, long seq) {}

  private record Release(Pose pose, float start) {}

  private static final Map<Player, Release> lowering = new WeakHashMap<>();
  private static final Map<Player, Pose> poses = new WeakHashMap<>();

  private record Contact(int tick, Cue cue) {}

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
    if (ModList.get().isLoaded("punchy")) event.enqueueWork(() -> SwordGrip.install());
  }

  private static void raise(LocalPlayer p) {
    if (active != 0 || locked || !valid(p)) return;
    var hand = Loadout.choose(p);
    if (hand == null) return;
    var stack = p.getItemInHand(hand);
    if (Loadout.shield(stack) && !p.isUsingItem()) p.startUsingItem(hand);
    active = ++next;
    owner = p;
    var tail = lowering.remove(p);
    int item = Item.getId(stack.getItem());
    // A second press during recovery should reverse the current travel. Starting
    // at the first key here would pull the blade down a second time.
    resumeGrip =
        tail != null
            && tail.pose.hand == hand
            && tail.pose.item == item
            && p.tickCount - tail.start < 5;
    recoil.remove(p);
    poses.put(p, new Pose(hand, item, p.tickCount, active));
    BashClient.guardInput(active);
    if (!Loadout.shield(stack)) animate(p, hand);
    PacketDistributor.sendToServer(
        new Input(active, true, hand == InteractionHand.OFF_HAND, Item.getId(stack.getItem())));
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
    if (pose != null && !Loadout.shield(p.getItemInHand(pose.hand))) {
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
          lowering.remove(p);
          recoil.remove(p);
          poses.put(
              p,
              new Pose(
                  msg.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                  msg.value(),
                  p.tickCount,
                  msg.seq()));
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
        recoil.put(p, new Contact(p.tickCount, msg.cue()));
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

  private static boolean resumeGrip;
  private static int requestedAt;
  private static long clip;
  private static boolean punchyRelease;
  private static String currentClip = "";

  private static void stop() {
    if (clip != 0) BashPunchy.stop(clip);
    clip = 0;
    currentClip = "";
  }

  private static void animate(LocalPlayer p, InteractionHand hand) {
    if (!ModList.get().isLoaded("punchy")
        || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
      stop();
      return;
    }
    var profile = TwoHandGuard.profile(p, hand);
    var name = "iron_reprisal_guard_" + profile + "_" + (right(p, hand) ? "right" : "left");
    if (name.equals(currentClip)
        && clip != 0
        && ((p.tickCount >= requestedAt && p.tickCount - requestedAt < 3)
              || BashPunchy.owns(clip, hand))) return;
    stop();
    float lift = GuardMotion.lift(profile);
    float age = resumeGrip ? lift : Math.max(0, p.tickCount - poses.get(p).start) / 20f;
    requestedAt = p.tickCount;
    clip = BashPunchy.guard(name, hand, profile.equals("single"), age, lift);
    punchyRelease = clip != 0;
    currentClip = name;
  }

  private static boolean right(Player p, InteractionHand hand) {
    return (p.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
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
        released,
        contact == null ? 100 : time - contact.tick,
        contact == null ? Cue.BLOCK : contact.cue);
  }

  public static void hand(
      AbstractClientPlayer p, InteractionHand hand, float partial, PoseStack stack) {
    if (clip != 0) return;
    var frame = weaponFrame(p, partial);
    if (frame == null
        || frame.right() != right(p, hand)
        || (lowering.containsKey(p) && ModList.get().isLoaded("punchy") && punchyRelease)) return;
    float sign = frame.right() ? 1 : -1;
    float f = frame.weight();
    // Vanilla applies this hand offset after the hook. Rotate around the hand,
    // not the camera, or the blade swings above the viewport during a parry.
    float hit = frame.impact();
    stack.translate(
        sign * (.56f - .34f * f + .02f * frame.drift() + .03f * hit),
        -.52f + .29f * f + .016f * frame.breath() - .05f * hit - .04f * frame.drop(),
        -.72f + .11f * hit);
    stack.mulPose(Axis.ZP.rotationDegrees(sign * (67 * f + 5 * frame.impact())));
    stack.mulPose(Axis.XP.rotationDegrees(-18 * f));
    stack.mulPose(Axis.YP.rotationDegrees(sign * (34 * f - 4 * hit)));
    stack.translate(-sign * .56f, .52f, .72f);
  }

  static Runnable pose(Player p, HumanoidModel<?> model, float partial) {
    var frame = weaponFrame(p, partial);
    Runnable restore;
    if (frame != null) {
      restore = GuardMotion.body(p, model, frame);
    } else {
      var pose = current(p);
      if (pose == null) {
        GuardMotion.remember(p, model);
        return null;
      }
      if (!Loadout.shield(p.getItemInHand(pose.hand))) return null;
      boolean right = right(p, pose.hand);
      var arm = right ? model.rightArm : model.leftArm;
      var saved = arm.storePose();
      var contact = recoil.get(p);
      float time = contact == null ? 100 : p.tickCount + partial - contact.tick;
      if (time >= 0 && time < 5)
        arm.xRot += .31f * (float) (Math.sin(time * .94) * Math.exp(-.52 * time));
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
