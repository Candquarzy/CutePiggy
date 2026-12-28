package net.cutepiggy.init;

import net.cutepiggy.CutePiggyMod;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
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
            new SpawnEggItem(new Item.Properties().setId(EGG).spawns(ModEntities.CUTE_PIGGY).dispensed(net.minecraft.core.dispenser.DispenseBehaviorIds.SPAWN_EGG)));
    public static final Item PIGGY_SEAL = Registry.register(BuiltInRegistries.ITEM, SEAL,
            new Item(new Item.Properties().setId(SEAL).stacksTo(1).useCooldown(10F)));

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                net.minecraft.resources.Identifier.withDefaultNamespace("spawn_eggs"))).register(out -> out.accept(SPAWN_EGG));
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                net.minecraft.resources.Identifier.withDefaultNamespace("tools_and_utilities"))).register(out -> out.accept(PIGGY_SEAL));
    }
}
