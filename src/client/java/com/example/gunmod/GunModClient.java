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
    private static int pendingCam = -1, pendingTicks = 0, fade = 99;
    private static net.minecraft.entity.Entity camEntity;

    /** Камера дрона: знайти сутність і крутити її разом із мишею гравця (щокадру). */
    private static void syncCam() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        if (pendingCam >= 0) {
            net.minecraft.entity.Entity e = mc.world.getEntityById(pendingCam);
            if (e != null) {
                camEntity = e;
                pendingCam = -1;
                mc.setCameraEntity(e);
            } else if (--pendingTicks <= 0) {
                pendingCam = -1;
                droneActive = false;
            }
        }
        if (droneActive && camEntity != null && !camEntity.isRemoved()) {
            float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
            camEntity.setYaw(yaw);
            camEntity.setPitch(pitch);
            camEntity.prevYaw = yaw;
            camEntity.prevPitch = pitch;
        } else if (droneActive && camEntity != null) {
            camEntity = null;
            mc.setCameraEntity(mc.player);
            droneActive = false;
        }
    }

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
            fade = 0;
            if (payload.entityIdPlusOne() > 0) {
                pendingCam = payload.entityIdPlusOne() - 1;
                pendingTicks = 60;
                droneActive = true;
            } else {
                pendingCam = -1;
                camEntity = null;
                mc.setCameraEntity(mc.player);
                droneActive = false;
            }
        });
        // анімація підключення: затемнення, що розсіюється
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tc) -> {
            syncCam();
            MinecraftClient mc = MinecraftClient.getInstance();
            if (fade < 24) {
                float k = 1f - fade / 24f;
                int al = (int) (255 * k * k);
                ctx.fill(0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), al << 24);
                if (fade < 14 && droneActive)
                    ctx.drawCenteredTextWithShadow(mc.textRenderer, net.minecraft.text.Text.literal("Підключення до дрона..."),
                        ctx.getScaledWindowWidth() / 2, ctx.getScaledWindowHeight() / 2 - 4, 0xFFFFFF | (al << 24));
            }
        });

        reloadKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.gunmod.reload", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.gunmod"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            if (fade < 99) fade++;
            syncCam();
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
