package net.cutepiggy.init;

import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.entity.CutePiggyEntity;
import net.cutepiggy.mixin.SpawnInvoker;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ModEntities {
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, CutePiggyMod.id("cute_piggy"));
    public static final EntityType<CutePiggyEntity> CUTE_PIGGY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, KEY, EntityType.Builder.of(CutePiggyEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 0.9F).passengerAttachments(14.14F / 16F).clientTrackingRange(10).build(CutePiggyMod.id("cute_piggy").toString()));

    public static void register() {
        FabricDefaultAttributeRegistry.register(CUTE_PIGGY, Pig.createAttributes());
        SpawnInvoker.register(CUTE_PIGGY, SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules);
    }
}
