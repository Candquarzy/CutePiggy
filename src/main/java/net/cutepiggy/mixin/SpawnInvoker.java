package net.cutepiggy.mixin;

import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SpawnPlacements.class)
public interface SpawnInvoker {
    @Invoker("register")
    static <T extends Mob> void register(EntityType<T> type, SpawnPlacements.Type placement,
            Heightmap.Types height, SpawnPlacements.SpawnPredicate<T> predicate) {
        throw new AssertionError();
    }
}
