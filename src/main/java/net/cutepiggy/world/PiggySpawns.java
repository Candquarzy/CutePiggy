package net.cutepiggy.world;

import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.init.ModEntities;
import net.fabricmc.fabric.api.biome.v1.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;

public final class PiggySpawns {
    public static void register() {
        BiomeModifications.create(CutePiggyMod.id("relative_pig_spawns")).add(
                ModificationPhase.POST_PROCESSING, BiomeSelectors.all(), (selection, context) -> {
            int weight = 0;
            for (var entry : selection.getBiome().getMobSettings().getMobs(MobCategory.CREATURE).unwrap()) {
                if (entry.type == ModEntities.CUTE_PIGGY) return;
                if (entry.type == EntityType.PIG) weight += entry.getWeight().asInt();
            }
            float ratio = selection.getBiomeKey().equals(Biomes.CHERRY_GROVE) ? 2F : .2F;
            if (weight > 0) context.getSpawnSettings().addSpawn(MobCategory.CREATURE, new SpawnerData(ModEntities.CUTE_PIGGY,
                    Math.max(1, Math.round(weight * ratio)), 1, 2));
        });
    }
}
