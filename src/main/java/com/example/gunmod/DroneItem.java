package com.example.gunmod;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;

/** Дрон-предмет: ПКМ по блоку - поставити дрон на землю. */
public class DroneItem extends Item {
    private final String type;

    public DroneItem(Settings settings, String type) {
        super(settings);
        this.type = type;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        if (ctx.getPlayer() == null) return ActionResult.PASS;
        if (!ctx.getWorld().isClient) {
            Drones.place((ServerWorld) ctx.getWorld(), ctx.getPlayer(), ctx.getStack(), type,
                ctx.getBlockPos().offset(ctx.getSide()));
        }
        return ActionResult.SUCCESS;
    }
}
