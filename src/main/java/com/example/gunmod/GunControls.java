package com.example.gunmod;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;

/** Керування: R - перезарядка (пакет від клієнта), ліва кнопка з пушкою не ламає блоки (це приціл на клієнті). */
public final class GunControls {
    public record ReloadPayload() implements CustomPayload {
        public static final CustomPayload.Id<ReloadPayload> ID = new CustomPayload.Id<>(GunMod.id("reload"));
        public static final PacketCodec<RegistryByteBuf, ReloadPayload> CODEC = PacketCodec.unit(new ReloadPayload());

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(ReloadPayload.ID, ReloadPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReloadPayload.ID, (payload, context) -> {
            ServerPlayerEntity p = context.player();
            ItemStack s = p.getMainHandStack();
            if (s.getItem() instanceof GunItem g) g.reloadByKey(p, s);
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) ->
            player.getMainHandStack().getItem() instanceof GunItem ? ActionResult.FAIL : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            player.getMainHandStack().getItem() instanceof GunItem ? ActionResult.FAIL : ActionResult.PASS);
    }

    private GunControls() {}
}
