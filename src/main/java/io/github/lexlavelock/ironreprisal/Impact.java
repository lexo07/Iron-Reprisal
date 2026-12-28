package io.github.lexlavelock.ironreprisal;

import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class Impact {
  private static final DeferredRegister<ParticleType<?>> TYPES =
      DeferredRegister.create(Registries.PARTICLE_TYPE, IronReprisal.ID);
  public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLARE =
      TYPES.register("contact", () -> new SimpleParticleType(false));
  private static final DeferredRegister<SoundEvent> SOUNDS =
      DeferredRegister.create(Registries.SOUND_EVENT, IronReprisal.ID);

  public enum Voice {
    BLOCK("block"),
    PARRY("parry"),
    PERFECT("perfect_tool"),
    SHIELD("perfect_shield"),
    FALL("fall_parry"),
    METAL("metal"),
    WOOD("wood"),
    STONE("stone"),
    MAGIC("magic"),
    RAISE_WOOD("windup_wood"),
    RAISE_METAL("windup_metal"),
    RAISE_STONE("windup_stone"),
    RAISE_MAGIC("windup_magic"),
    SWEEP("sweep"),
    BREAK("guard_break");
    public final String id;
    private final DeferredHolder<SoundEvent, SoundEvent> sound;

    Voice(String id) {
      this.id = id;
      this.sound =
          SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(IronReprisal.key(id)));
    }

    public SoundEvent event() {
      return sound.get();
    }
  }

  static void register(IEventBus bus) {
    Voice.values();
    SOUNDS.register(bus);
    TYPES.register(bus);
  }

  // A count of zero transmits one directional particle. Its speed encodes the effect tier.
  static void burst(ServerPlayer actor, Vec3 pos, int tier) {
    if (!Rules.particles.get()) return;
    Vec3 axis = actor.getLookAngle();
    actor
        .serverLevel()
        .sendParticles(FLARE.get(), pos.x, pos.y, pos.z, 0, axis.x, axis.y, axis.z, tier);
  }

  static void guard(ServerPlayer p, GuardNetwork.Cue cue, boolean shield, boolean fall) {
    boolean perfect = cue == GuardNetwork.Cue.PERFECT;
    boolean block = cue == GuardNetwork.Cue.BLOCK;
    Vec3 pos =
        fall
            ? p.position().add(0, .18, 0)
            : p.getEyePosition().add(p.getLookAngle().scale(1.04)).add(0, -.25, 0);
    // Metal meets the raised edge above the grip. Keep the sound source
    // and the shield and landing contacts in their original positions.
    Vec3 edge = shield || fall ? pos : pos.add(0, .13, 0);
    burst(p, edge, perfect ? 3 : block ? 1 : 2);
    if (!Rules.sounds.get()) return;
    Voice voice =
        fall
            ? Voice.FALL
            : block ? Voice.BLOCK : !perfect ? Voice.PARRY : shield ? Voice.SHIELD : Voice.PERFECT;
    float volume = Rules.volume.get() * .01f * (perfect ? 1.3f : .65f);
    p.level().playSound(null, pos.x, pos.y, pos.z, voice.event(), SoundSource.PLAYERS, volume, 1);
  }
}
