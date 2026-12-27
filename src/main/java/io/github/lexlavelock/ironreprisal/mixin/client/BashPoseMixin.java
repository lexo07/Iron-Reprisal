package io.github.lexlavelock.ironreprisal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.lexlavelock.ironreprisal.client.BashClient;
import net.minecraft.client.model.*;
import io.github.lexlavelock.ironreprisal.client.StaggerPose;
import net.minecraft.world.entity.Mob;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class BashPoseMixin {
  @Shadow
  public abstract EntityModel<?> getModel();

  @Unique private Runnable iron$restore;
  @Unique private LivingEntity iron$owner;

  // After native guard/attack posing, before the main mesh, armor and hand layers.
  @Inject(
      method =
          "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z"))
  private void iron$bash(
      LivingEntity e,
      float yaw,
      float partial,
      PoseStack pose,
      MultiBufferSource buffer,
      int light,
      CallbackInfo ci) {
    if (e instanceof Player p && getModel() instanceof HumanoidModel<?> m && iron$restore == null) {
      iron$restore = BashClient.pose(p, m, partial);
      // Snapshot the visible arm here. The held-item layer may replace it with
      // an animated item bone after the player model has already been drawn.
      io.github.lexlavelock.ironreprisal.client.HeldHandoff.arm(p, m, pose);
      if (iron$restore != null) iron$owner = e;
    } else if (e instanceof Mob mob && iron$restore == null) {
      iron$restore = StaggerPose.pose(mob, getModel(), partial);
      if (iron$restore != null) iron$owner = e;
    }
  }

  @Inject(
      method =
          "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at = @At("RETURN"))
  private void iron$restoreModel(
      LivingEntity e,
      float yaw,
      float partial,
      PoseStack pose,
      MultiBufferSource buffer,
      int light,
      CallbackInfo ci) {
    if (iron$owner == e && iron$restore != null) {
      iron$restore.run();
      iron$restore = null;
      iron$owner = null;
    }
  }
}
