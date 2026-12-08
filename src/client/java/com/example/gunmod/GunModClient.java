package com.example.gunmod;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

public class GunModClient implements ClientModInitializer {
    private static KeyBinding reloadKey;

    @Override
    public void onInitializeClient() {
        HandledScreens.register(ModContent.GUN_BENCH_HANDLER, GunBenchScreen::new);

        // ПКМ планшетом - відкрити меню планшета
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient && player.getStackInHand(hand).isOf(ModContent.TABLET)) {
                MinecraftClient.getInstance().setScreen(new TabletScreen());
                return net.minecraft.util.ActionResult.SUCCESS;
            }
            return net.minecraft.util.ActionResult.PASS;
        });

        reloadKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.gunmod.reload", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.gunmod"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            boolean gun = client.player.getMainHandStack().getItem() instanceof GunItem;
            while (reloadKey.wasPressed()) {
                if (gun && client.currentScreen == null) ClientPlayNetworking.send(new GunControls.ReloadPayload());
            }
            // приціл: утримування лівої кнопки - звужує поле зору (локально, ефект уповільнення)
            if (gun && client.currentScreen == null && client.options.attackKey.isPressed()) {
                GunSpecs.Spec sp = ((GunItem) client.player.getMainHandStack().getItem()).spec();
                boolean heavy = sp.kind() == GunSpecs.Kind.LAUNCHER || sp.kind() == GunSpecs.Kind.DISPOSABLE
                    || sp.weight() > 8;
                client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 3, heavy ? 5 : 3,
                    true, false, false));
            }
        });
    }
}
