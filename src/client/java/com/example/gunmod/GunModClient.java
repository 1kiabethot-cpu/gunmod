package com.example.gunmod;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screen.ingame.HandledScreens;

public class GunModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HandledScreens.register(ModContent.GUN_BENCH_HANDLER, GunBenchScreen::new);
    }
}
