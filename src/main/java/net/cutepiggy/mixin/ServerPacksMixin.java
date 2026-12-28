package net.cutepiggy.mixin;

import net.cutepiggy.world.SpawnRules;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Load the active world packs before Fabric finalizes biome modifications at constructor return. */
@Mixin(value = MinecraftServer.class, priority = 1100)
abstract class ServerPacksMixin {
    @Inject(method = "<init>", at = @At("RETURN"), order = 900)
    private void cutePiggyLoadRules(CallbackInfo ci) {
        SpawnRules.load(((MinecraftServer) (Object) this).getResourceManager());
    }
}
