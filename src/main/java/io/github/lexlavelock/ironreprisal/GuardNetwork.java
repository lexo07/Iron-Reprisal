package io.github.lexlavelock.ironreprisal;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class GuardNetwork {
  public record Input(long seq, boolean down, boolean off, int item)
      implements CustomPacketPayload {
    public static final Type<Input> TYPE = new Type<>(IronReprisal.key("input"));

    public Type<Input> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeVarLong(p.seq);
              b.writeBoolean(p.down);
              b.writeBoolean(p.off);
              b.writeVarInt(p.item);
            },
            b -> new Input(b.readVarLong(), b.readBoolean(), b.readBoolean(), b.readVarInt()));
  }

  public enum Cue {
    RAISE,
    LOWER,
    REJECT,
    BLOCK,
    PARRY,
    PERFECT,
    BREAK,
    SPEND,
    DRAIN,
    HIT,
    KILL,
    HURT
  }

  public record Signal(int entity, UUID owner, long seq, Cue cue, boolean off, int value)
      implements CustomPacketPayload {
    public static final Type<Signal> TYPE = new Type<>(IronReprisal.key("signal"));

    public Type<Signal> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Signal> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeVarInt(p.entity);
              b.writeUUID(p.owner);
              b.writeVarLong(p.seq);
              b.writeEnum(p.cue);
              b.writeBoolean(p.off);
              b.writeVarInt(p.value);
            },
            b ->
                new Signal(
                    b.readVarInt(),
                    b.readUUID(),
                    b.readVarLong(),
                    b.readEnum(Cue.class),
                    b.readBoolean(),
                    b.readVarInt()));
  }

  public static Signal signal(ServerPlayer p, long seq, Cue cue, boolean off, int value) {
    return new Signal(p.getId(), p.getUUID(), seq, cue, off, value);
  }

  /** One prediction per committed mob swing. A zero duration withdraws it. */
  public record Windup(int entity, UUID actor, long start, int ticks) implements CustomPacketPayload {
    public static final Type<Windup> TYPE = new Type<>(IronReprisal.key("windup"));
    public Type<Windup> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Windup> CODEC =
        StreamCodec.of(
            (b, w) -> {
              b.writeVarInt(w.entity);
              b.writeUUID(w.actor);
              b.writeVarLong(w.start);
              b.writeVarInt(w.ticks);
            },
            b -> new Windup(b.readVarInt(), b.readUUID(), b.readVarLong(), b.readVarInt()));
  }

  /** Private HUD state. Never broadcast the defender's stamina to other players. */
  public record Meter(int stamina, int blocks, int lockTicks) implements CustomPacketPayload {
    static final Type<Meter> TYPE = new Type<>(IronReprisal.key("guard_meter"));
    public Type<Meter> type() {
      return TYPE;
    }

    static final StreamCodec<RegistryFriendlyByteBuf, Meter> CODEC =
        StreamCodec.of(
            (b, m) -> {
              b.writeByte(m.stamina);
              b.writeByte(m.blocks);
              b.writeVarInt(m.lockTicks);
            },
            b -> new Meter(b.readUnsignedByte(), b.readUnsignedByte(), b.readVarInt()));
  }

  static void register(RegisterPayloadHandlersEvent event) {
    var r = event.registrar("2");
    r.playToClient(
        Windup.TYPE, Windup.CODEC,
        (msg, ctx) -> ctx.enqueueWork(
            () -> io.github.lexlavelock.ironreprisal.client.AttackGlint.receive(msg)));
    r.playToClient(
        Meter.TYPE, Meter.CODEC,
        (msg, ctx) -> ctx.enqueueWork(
            () -> io.github.lexlavelock.ironreprisal.client.CombatReticle.sync(msg)));
    r.playToServer(
        Input.TYPE,
        Input.CODEC,
        (msg, ctx) ->
            ctx.enqueueWork(
                () -> {
                  if (ctx.player() instanceof ServerPlayer p) Defense.input(p, msg);
                }));
    r.playToClient(
        Signal.TYPE,
        Signal.CODEC,
        (msg, ctx) ->
            ctx.enqueueWork(() -> io.github.lexlavelock.ironreprisal.client.Hands.receive(msg)));
  }
}
