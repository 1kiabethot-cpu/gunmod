package com.example.gunmod;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;

public final class ModContent {
    public static final Block GUN_BENCH = registerBlock("gun_bench", GunBenchBlock::new);

    public static final Item GUN_BENCH_ITEM = registerItem("gun_bench",
        s -> new BlockItem(GUN_BENCH, s.useBlockPrefixedTranslationKey()), new Item.Settings());

    public static final Item MAGAZINE = registerItem("magazine", Item::new,
        new Item.Settings().maxCount(16));

    public static final Item SHELL_RED = registerItem("shell_red", Item::new, new Item.Settings());
    public static final Item SHELL_GREEN = registerItem("shell_green", Item::new, new Item.Settings());
    public static final Item SHELL_FIRE = registerItem("shell_fire", Item::new, new Item.Settings());

    public static final Item AK = registerItem("ak", AutomaticRifleItem::new,
        new Item.Settings()
            .maxCount(1)
            .maxDamage(AutomaticRifleItem.MAG_SIZE)
            .component(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(),
                    List.of(GunColors.PAINT[0], GunColors.METAL[0]))));

    public static final Item SHOTGUN = registerItem("shotgun", ShotgunItem::new,
        new Item.Settings()
            .maxCount(1)
            .maxDamage(ShotgunItem.MAG)
            .component(DataComponentTypes.DAMAGE, ShotgunItem.MAG) // спочатку порожній
            .component(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(),
                    List.of(0xC27A52, 0x6E7F96))));

    public static final Item AMMO_ROCKET = registerItem("ammo_rocket", Item::new,
        new Item.Settings().maxCount(16));

    public static final Item TABLET = registerItem("tablet", Item::new, new Item.Settings().maxCount(1));
    public static final Map<String, Item> DRONES = new LinkedHashMap<>();
    static {
        for (String d : new String[] {"drone_sun_octa", "drone_octopus", "drone_sting", "drone_merops"}) {
            DRONES.put(d, registerItem(d, st -> new DroneItem(st, d), new Item.Settings().maxCount(1)));
        }
    }

    public static final Map<String, Item> GUNS = new LinkedHashMap<>();
    static {
        for (GunSpecs.Spec sp : GunSpecs.ALL) {
            GUNS.put(sp.id(), registerItem(sp.id(), st -> new GunItem(st, sp),
                new Item.Settings()
                    .maxCount(1)
                    .maxDamage(sp.capacity())
                    .component(DataComponentTypes.DAMAGE,
                        sp.kind() == GunSpecs.Kind.DISPOSABLE ? 0 : sp.capacity())));
        }
    }

    public static final ScreenHandlerType<GunBenchScreenHandler> GUN_BENCH_HANDLER =
        Registry.register(Registries.SCREEN_HANDLER, GunMod.id("gun_bench"),
            new ScreenHandlerType<>(GunBenchScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

    private static Block registerBlock(String name, Function<AbstractBlock.Settings, Block> factory) {
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, GunMod.id(name));
        Block block = factory.apply(AbstractBlock.Settings.create()
            .strength(2.5f).sounds(BlockSoundGroup.WOOD).registryKey(key));
        return Registry.register(Registries.BLOCK, key, block);
    }

    private static Item registerItem(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, GunMod.id(name));
        return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
    }

    public static void init() {
        Turrets.init();
        GunControls.init();
        Drones.init();
        Registry.register(Registries.ITEM_GROUP,
            RegistryKey.of(RegistryKeys.ITEM_GROUP, GunMod.id("gunmod")),
            FabricItemGroup.builder()
                .icon(() -> new ItemStack(AK))
                .displayName(Text.translatable("itemGroup.gunmod"))
                .entries((ctx, entries) -> {
                    entries.add(AK);
                    entries.add(MAGAZINE);
                    entries.add(SHOTGUN);
                    entries.add(SHELL_RED);
                    entries.add(SHELL_GREEN);
                    entries.add(SHELL_FIRE);
                    entries.add(TABLET);
                    for (Item dr : DRONES.values()) entries.add(dr);
                    entries.add(AMMO_ROCKET);
                    for (Item gun : GUNS.values()) entries.add(gun);
                    entries.add(GUN_BENCH_ITEM);
                })
                .build());
    }

    private ModContent() {}
}
