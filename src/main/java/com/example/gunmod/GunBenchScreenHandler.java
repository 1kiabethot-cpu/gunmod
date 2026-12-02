package com.example.gunmod;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;

public class GunBenchScreenHandler extends ScreenHandler {
    public static final int PAINT_COUNT = GunColors.PAINT.length;
    public static final int METAL_COUNT = GunColors.METAL.length;

    public GunBenchScreenHandler(int syncId, PlayerInventory inventory) {
        super(ModContent.GUN_BENCH_HANDLER, syncId);
    }

    private static boolean isGun(ItemStack s) {
        return s.getItem() instanceof AutomaticRifleItem || s.getItem() instanceof ShotgunItem;
    }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        ItemStack gun = player.getMainHandStack();
        if (!isGun(gun)) return false;

        int[] cols = readColors(gun);
        if (id >= 0 && id < PAINT_COUNT) {
            cols[0] = GunColors.PAINT[id];
        } else if (id >= PAINT_COUNT && id < PAINT_COUNT + METAL_COUNT) {
            cols[1] = GunColors.METAL[id - PAINT_COUNT];
        } else {
            return false;
        }
        gun.set(DataComponentTypes.CUSTOM_MODEL_DATA,
            new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(cols[0], cols[1])));
        return true;
    }

    public static int[] readColors(ItemStack gun) {
        int[] cols = {GunColors.PAINT[0], GunColors.METAL[0]};
        CustomModelDataComponent c = gun.get(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (c != null && c.colors().size() >= 2) {
            cols[0] = c.colors().get(0);
            cols[1] = c.colors().get(1);
        }
        return cols;
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }
}
