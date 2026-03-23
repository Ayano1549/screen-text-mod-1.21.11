package com.screentext.fabric.network;

import com.screentext.storage.TextStorage;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public class SyncPacket {

    public record SyncPayload(
        String text, int color, float scale, boolean bg,
        String pos, long timerEnd, boolean countdown,
        boolean swRunning, long swStart
    ) implements CustomPacketPayload {

        public static final Type<SyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("screentextmod", "sync"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.text()); buf.writeInt(p.color()); buf.writeFloat(p.scale());
                buf.writeBoolean(p.bg()); buf.writeUtf(p.pos()); buf.writeLong(p.timerEnd());
                buf.writeBoolean(p.countdown()); buf.writeBoolean(p.swRunning()); buf.writeLong(p.swStart());
            },
            buf -> new SyncPayload(
                buf.readUtf(), buf.readInt(), buf.readFloat(), buf.readBoolean(),
                buf.readUtf(), buf.readLong(), buf.readBoolean(), buf.readBoolean(), buf.readLong()
            )
        );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void sendToPlayer(ServerPlayer player) {
        ServerPlayNetworking.send(player, new SyncPayload(
            TextStorage.displayText, TextStorage.textColor, TextStorage.textScale,
            TextStorage.showBackground, TextStorage.position.name(),
            TextStorage.timerEndMs, TextStorage.showCountdown,
            TextStorage.stopwatchRunning, TextStorage.stopwatchStartMs
        ));
    }
}
