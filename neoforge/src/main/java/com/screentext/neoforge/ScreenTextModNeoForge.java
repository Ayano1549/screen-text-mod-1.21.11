package com.screentext.neoforge;

import com.screentext.ScreenTextMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ScreenTextMod.MOD_ID)
public class ScreenTextModNeoForge {
    public ScreenTextModNeoForge(IEventBus modEventBus) {
        ScreenTextMod.init();
        NeoForge.EVENT_BUS.register(ScreenTextClientNeoForge.class);
    }
}
