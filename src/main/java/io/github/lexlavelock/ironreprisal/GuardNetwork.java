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
    SPEND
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

  static void register(RegisterPayloadHandlersEvent event) {
    var r = event.registrar("1");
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
