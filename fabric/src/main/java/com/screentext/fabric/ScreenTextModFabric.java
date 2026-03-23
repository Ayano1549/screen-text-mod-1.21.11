package com.screentext.fabric;

import com.screentext.ScreenTextMod;
import net.fabricmc.api.ModInitializer;

public class ScreenTextModFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ScreenTextMod.init();
    }
}
