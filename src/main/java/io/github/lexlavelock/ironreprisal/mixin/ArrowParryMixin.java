package io.github.lexlavelock.ironreprisal.mixin;

import io.github.lexlavelock.ironreprisal.Defense;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public abstract class ArrowParryMixin {
  // Vanilla restores fire ticks, then reverses and slows any arrow whose damage
  // was canceled. A successful parry already gave this arrow its new velocity.
  @Inject(method = "onHitEntity", cancellable = true, at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;deflect("
          + "Lnet/minecraft/world/entity/projectile/ProjectileDeflection;"
          + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Z)Z"))
  private void iron$keepParryDirection(EntityHitResult hit, CallbackInfo ci) {
    if (hit.getEntity() instanceof ServerPlayer p
        && Defense.consumeArrowReturn(p, (AbstractArrow) (Object) this)) ci.cancel();
  }
}
