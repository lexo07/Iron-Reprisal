package io.github.lexlavelock.ironreprisal.client;

import com.mojang.logging.LogUtils;
import io.github.lexlavelock.ironreprisal.Loadout;
import io.github.lexlavelock.ironreprisal.ShieldProfiles.Weight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import punchy.api.PunchyApi;
import punchy.client.animation.PunchyAnimationManager;
import punchy.client.api.ClipEvents;

// Only linked on a client with Punchy. No separate tick clock or hand renderer.
final class BashPunchy {
  private static final String ID = "iron_reprisal";
  private static boolean failed;

  private static void fallback(Throwable failure) {
    if (!failed)
      LogUtils.getLogger()
          .warn(
              "Iron Reprisal could not play a Punchy clip. Using the base hand animation.",
              failure);
    failed = true;
  }

  static void install() {
    try {
      PunchyApi.armPose(ID, "final", BashPunchy::motion);
      PunchyApi.filterClips(ID, request -> {
        String name = request.clip();
        if (name == null || "third_person".equals(request.layer())) return true;
        // A queued start can arrive after a quick release or a hotbar change.
        if (name.startsWith("iron_reprisal_guard_")) return Hands.requests(name);
        if (!"use_shield".equals(name)) return true;
        var player = Minecraft.getInstance().player;
        if (player == null || !(request.stack() instanceof ItemStack stack) || !Loadout.shield(stack))
          return true;
        return !player.getCooldowns().isOnCooldown(stack.getItem());
      });
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
    }
  }

  static void releaseGuard(long ticket, String name) {
    release(ticket, name, name.startsWith("iron_reprisal_guard_single_") ? .225f : .265f);
  }

  static void releaseBash(long ticket, boolean interrupted) {
    if (interrupted) release(ticket, "iron_reprisal_bash_", .085f);
    else stop(ticket);
  }

  private static void release(long ticket, String prefix, float seconds) {
    if (ticket == 0 || prefix.isEmpty()) return;
    try {
      var player = PunchyAnimationManager.POSE_HANDLER;
      var playing = player.getCurrentClip();
      // The normal stop waits for the clip to finish. Only interrupt the
      // exact live playback, never an attack that has taken its place.
      if (playing != null && playing.getName().startsWith(prefix) && player.isPlaying()
          && ClipEvents.ticketOfPlayback(player.getPlaybackId()) == ticket) {
        player.stopImmediateWithSmoothBlendOut(seconds);
        return;
      }
    } catch (LinkageError | RuntimeException ignored) {
      // Other Punchy versions can still stop by ticket through the API.
    }
    stop(ticket);
  }

  // Keep secondary motion on the rig so the item and both hands recoil together.
  private static void motion(PunchyApi.ArmPose arm) {
    if (!(arm.player() instanceof LocalPlayer p)) return;
    float catchShield = Hands.shieldResponse(p, !arm.leftArm(), arm.partialTick());
    if (catchShield != 0) {
      arm.moveView(0, -.042f * catchShield, .13f * catchShield);
      arm.turnView(-4 * catchShield, (arm.leftArm() ? -4 : 4) * catchShield, 0);
      return;
    }
    var frame = Hands.weaponFrame(p, arm.partialTick());
    if (frame == null || (!frame.dual() && arm.leftArm() == frame.right())) return;
    if (frame.style().equals("cross") && SwordGrip.active(p)) return;
    float side = frame.right() ? 1 : -1;
    float drive = frame.impact();
    float wave = frame.breath();
    float give = Math.max(0, drive);
    float drift = frame.drift();
    if (frame.dual()) {
      float load = frame.arc(), brake = frame.settle();
      arm.moveView(side * (.045f * load - .016f * brake),
          -.10f * load + .046f * brake, .075f * load - .036f * brake);
      arm.turnView(5 * load - 2 * brake, 0, side * (6 * load - 3 * brake));
    }
    arm.moveView(
        side * (.012f * drift + .034f * drive),
        .017f * wave - .033f * drive - .04f * give - .04f * frame.drop(),
        .010f * drift + .155f * drive - .03f * give);
    float twist = frame.twist();
    arm.turnView(-3 * twist + wave, side * (3 * twist + drift), side * (6 * twist + 1.3f * wave));
  }

  static long guard(String name, InteractionHand hand, boolean single, float age) {
    if (failed) return 0;
    try {
      boolean main = hand == InteractionHand.MAIN_HAND;
      if (!PunchyApi.isActive()
          || !PunchyApi.supports("play_clip")
          || !PunchyApi.clipExists(name)
          || !"punchy".equals(PunchyApi.handOwner(main))) return 0;
      return PunchyApi.playClip(
          ID,
          PunchyApi.ClipRequest.named(name)
              .hand(main)
              .priority(single ? PunchyApi.CLIP_USE : PunchyApi.CLIP_TWO_HANDED)
              .holdLastFrame()
              .startAt(age)
              // The clip already contains anticipation. A second full-length blend
              // would compress most of the visible raise into the contact tick.
              .blendIn(age == 0 ? .055f : .095f)
              .blendOut(single ? .225f : .265f)
              // The guard must yield to hand_out on a slot change. Protecting
              // the held pose lets the next item appear on the raised arm.
              .protect(false));
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
      return 0;
    }
  }

  static long start(Player player, InteractionHand hand, Weight weight, int age) {
    boolean tower = weight.tower();
    if (failed) return 0;
    try {
      boolean main = hand == InteractionHand.MAIN_HAND;
      if (!net.neoforged.fml.ModList.get().isLoaded("punchy")
          || !PunchyApi.isActive()
          || !PunchyApi.supports("play_clip")
          || !"punchy".equals(PunchyApi.handOwner(main))) return 0;
      boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == main;
      String name =
          "iron_reprisal_bash_"
              + weight.name().toLowerCase(java.util.Locale.ROOT)
              + "_"
              + (right ? "right" : "left");
      if (!PunchyApi.clipExists(name)) return 0;
      // Beat the held block's use priority, taking only the shield arm.
      return PunchyApi.playClip(
          ID,
          PunchyApi.ClipRequest.named(name)
              .hand(main)
              .priority(PunchyApi.CLIP_TWO_HANDED)
              .protect(true)
              .speed(1f)
              .startAt(age / 20f)
              .blendIn(age == 0 ? .055f : .015f)
              .blendOut(tower ? .105f : .085f)
              .kick(true));
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
      return 0;
    }
  }

  static boolean ownsHand(InteractionHand hand) {
    if (failed) return false;
    try {
      return PunchyApi.isActive()
          && "punchy".equals(PunchyApi.handOwner(hand == InteractionHand.MAIN_HAND));
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
      return false;
    }
  }

  static boolean owns(long ticket, InteractionHand hand) {
    if (failed) return false;
    try {
      var clip = PunchyApi.state().clip("action");
      return clip != null && clip.ticket() == ticket && ownsHand(hand);
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
      return false;
    }
  }

  static void stop(long ticket) {
    try {
      PunchyApi.stopClip(ID, ticket);
    } catch (LinkageError | RuntimeException ex) {
      fallback(ex);
    }
  }
}
