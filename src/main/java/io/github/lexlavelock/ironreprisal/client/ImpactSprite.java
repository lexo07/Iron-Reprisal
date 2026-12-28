package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;

/** The alert, stun and contact particles all use lit, depth-tested pixels. */
abstract class ImpactSprite extends TextureSheetParticle {
  ImpactSprite(ClientLevel level, double x, double y, double z) {
    super(level, x, y, z);
  }

  @Override public ParticleRenderType getRenderType() {
    return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
  }

  @Override protected int getLightColor(float partial) {
    return 0xf000f0;
  }

  final void frame(VertexConsumer out, Camera camera, float partial, int index,
      float progress, java.util.function.DoubleToIntFunction palette) {
    setSprite(Contact.sprite(index));
    if (palette == null) {
      setColor(1, 1-.23f*progress, .97f-.59f*progress);
    } else {
      int rgb = palette.applyAsInt(progress);
      setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }
    super.render(out, camera, partial);
  }
}
