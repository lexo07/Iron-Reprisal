package io.github.lexlavelock.ironreprisal.client;

import com.mojang.logging.LogUtils;
import io.github.lexlavelock.ironreprisal.ShieldProfiles.Weight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import punchy.api.PunchyApi;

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

  private static boolean installed;

  // Keep secondary motion on the rig so the item and both hands recoil together.
  private static void motion(PunchyApi.ArmPose arm) {
    if (!(arm.player() instanceof LocalPlayer p)) return;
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
    arm.turnView(-3 * drive + wave, side * (3 * drive + drift), side * (6 * drive + 1.3f * wave));
  }

  static long guard(String name, InteractionHand hand, boolean single, float age, float lift) {
    if (failed) return 0;
    try {
      boolean main = hand == InteractionHand.MAIN_HAND;
      if (!PunchyApi.isActive()
          || !PunchyApi.supports("play_clip")
          || !PunchyApi.clipExists(name)
          || !"punchy".equals(PunchyApi.handOwner(main))) return 0;
      if (!installed) {
        PunchyApi.armPose(ID, "final", BashPunchy::motion);
        installed = true;
      }
      return PunchyApi.playClip(
          ID,
          PunchyApi.ClipRequest.named(name)
              .hand(main)
              .priority(single ? PunchyApi.CLIP_USE : PunchyApi.CLIP_TWO_HANDED)
              .holdLastFrame()
              .startAt(Math.min(age, lift))
              .blendIn(Math.max(.10f, lift - age))
              .blendOut(single ? .225f : .265f)
              .protect(true));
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

  static boolean owns(long ticket, InteractionHand hand) {
    if (failed) return false;
    try {
      var clip = PunchyApi.state().clip("action");
      return clip != null
          && clip.ticket() == ticket
          && PunchyApi.isActive()
          && "punchy".equals(PunchyApi.handOwner(hand == InteractionHand.MAIN_HAND));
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
