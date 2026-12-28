package net.cutepiggy.init;

import net.cutepiggy.CutePiggyMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
    private static final ResourceKey<Item> EGG = ResourceKey.create(Registries.ITEM, CutePiggyMod.id("cute_piggy_spawn_egg"));
    private static final ResourceKey<Item> SEAL = ResourceKey.create(Registries.ITEM, CutePiggyMod.id("piggy_seal"));
    public static final Item SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, EGG,
            new SpawnEggItem(ModEntities.CUTE_PIGGY, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final Item PIGGY_SEAL = Registry.register(BuiltInRegistries.ITEM, SEAL,
            new Item(new Item.Properties().stacksTo(1)));

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("spawn_eggs"))).register(out -> out.accept(SPAWN_EGG));
        ItemGroupEvents.modifyEntriesEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("tools_and_utilities"))).register(out -> out.accept(PIGGY_SEAL));
    }
}
