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
            for (var entry : context.getMobSpawnSettings().getMobs(MobCategory.CREATURE)) {
                if (entry.value().type() == ModEntities.CUTE_PIGGY) return;
                if (entry.value().type() == EntityType.PIG) weight += entry.weight();
            }
            float ratio = selection.getBiomeKey().equals(Biomes.CHERRY_GROVE) ? 2F : .2F;
            if (weight > 0) context.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,
                    new SpawnerData(ModEntities.CUTE_PIGGY, 1, 2), Math.max(1, Math.round(weight * ratio)));
        });
    }
}
