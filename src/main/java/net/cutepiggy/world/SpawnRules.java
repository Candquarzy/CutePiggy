package net.cutepiggy.world;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import net.cutepiggy.CutePiggyMod;
import net.minecraft.server.packs.resources.ResourceManager;

public record SpawnRules(int normal, int cherry, int min, int max) {
    private static final SpawnRules DEFAULT = new SpawnRules(20, 200, 1, 2);
    private static final Codec<SpawnRules> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.intRange(0, 1000).fieldOf("normal_percent").forGetter(SpawnRules::normal),
            Codec.intRange(0, 1000).fieldOf("cherry_percent").forGetter(SpawnRules::cherry),
            Codec.intRange(1, 16).fieldOf("min_group").forGetter(SpawnRules::min),
            Codec.intRange(1, 16).fieldOf("max_group").forGetter(SpawnRules::max)
    ).apply(b, SpawnRules::new));
    private static volatile SpawnRules current = DEFAULT;

    public static void load(ResourceManager manager) {
        var path = CutePiggyMod.id("neoforge/biome_modifier/piggy_spawns.json");
        try (var reader = manager.openAsReader(path)) {
            var rules = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).result()
                    .filter(r -> r.min <= r.max).orElseThrow(() -> new IllegalArgumentException("Invalid spawn rules"));
            current = rules;
            System.getLogger("cute_piggy").log(System.Logger.Level.INFO, "Loaded " + rules + " from " + manager.getResourceOrThrow(path).sourcePackId());
        } catch (IOException | RuntimeException e) {
            current = DEFAULT;
            System.getLogger("cute_piggy").log(System.Logger.Level.WARNING, "Using defaults for " + path, e);
        }
    }

    static SpawnRules current() { return current; }
}
