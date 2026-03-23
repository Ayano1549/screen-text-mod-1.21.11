package com.screentext.fabric.network;

import com.screentext.storage.TextStorage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

@Environment(EnvType.CLIENT)
public class SyncPacketClient {
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SyncPacket.SyncPayload.TYPE,
            (payload, context) -> context.client().execute(() -> {
                TextStorage.displayText      = payload.text();
                TextStorage.textColor        = payload.color();
                TextStorage.textScale        = payload.scale();
                TextStorage.showBackground   = payload.bg();
                TextStorage.position         = TextStorage.Position.valueOf(payload.pos());
                TextStorage.timerEndMs       = payload.timerEnd();
                TextStorage.showCountdown    = payload.countdown();
                TextStorage.stopwatchRunning = payload.swRunning();
                TextStorage.stopwatchStartMs = payload.swStart();
            }));
    }
}
