package com.example.gunmod;

import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

public class GunMod implements ModInitializer {
    public static final String MOD_ID = "gunmod";

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModContent.init();
    }
}
