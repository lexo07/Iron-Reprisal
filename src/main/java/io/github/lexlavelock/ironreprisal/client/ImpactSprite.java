package io.github.lexlavelock.ironreprisal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;

/** Each effect has its own six frames of white light followed by six heat masks. */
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
    if (palette == null) {
      // Alpha blending needs the wider heat mask behind the white edge.
      float left = 1 - progress;
      setSprite(Contact.sprite(index + 6));
      setColor(1, .50f + left * .31f, .17f + left * .45f);
      super.render(out, camera, partial);
      setSprite(Contact.sprite(index));
      setColor(1, 1, .97f);
      super.render(out, camera, partial);
    } else {
      // The additive impact pass draws white first, followed by its configured tint.
      setSprite(Contact.sprite(index));
      setColor(1, 1, 1);
      super.render(out, camera, partial);
      int rgb = palette.applyAsInt(progress);
      if (rgb == 0xffffff) return;
      setSprite(Contact.sprite(index + 6));
      setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
      super.render(out, camera, partial);
    }
  }
}
