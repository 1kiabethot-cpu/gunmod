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
    private static KeyBinding reloadKey, droneExitKey;
    public static boolean droneActive = false;

    @Override
    public void onInitializeClient() {
        HandledScreens.register(ModContent.GUN_BENCH_HANDLER, GunBenchScreen::new);

        // ПКМ планшетом - відкрити меню планшета
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient && player.getStackInHand(hand).isOf(ModContent.TABLET)) {
                if (!droneActive) MinecraftClient.getInstance().setScreen(new TabletScreen());
                return net.minecraft.util.ActionResult.SUCCESS;
            }
            return net.minecraft.util.ActionResult.PASS;
        });

        droneExitKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.gunmod.drone_exit", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.gunmod"));
        ClientPlayNetworking.registerGlobalReceiver(Drones.ListData.ID, (payload, context) -> TabletScreen.setList(payload.data()));
        ClientPlayNetworking.registerGlobalReceiver(Drones.Cam.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (mc.world == null || mc.player == null) return;
            if (payload.entityIdPlusOne() > 0 && mc.world.getEntityById(payload.entityIdPlusOne() - 1) != null) {
                mc.setCameraEntity(mc.world.getEntityById(payload.entityIdPlusOne() - 1));
                droneActive = true;
            } else {
                mc.setCameraEntity(mc.player);
                droneActive = false;
            }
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
            if (droneActive) {
                if (client.player == null || client.world == null) droneActive = false;
                else {
                    int m = 0;
                    if (client.options.forwardKey.isPressed()) m |= 1;
                    if (client.options.backKey.isPressed()) m |= 2;
                    if (client.options.leftKey.isPressed()) m |= 4;
                    if (client.options.rightKey.isPressed()) m |= 8;
                    if (client.options.jumpKey.isPressed()) m |= 16;
                    if (client.options.sneakKey.isPressed()) m |= 32;
                    ClientPlayNetworking.send(new Drones.Keys(m));
                }
            }
            while (droneExitKey.wasPressed()) {
                if (droneActive) ClientPlayNetworking.send(new Drones.Exit());
            }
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
