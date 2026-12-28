package net.cutepiggy.client;

import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.entity.CutePiggyEntity;
import net.cutepiggy.network.TrustFill;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;

public final class PiggyClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(PiggyRenderer.BODY, () -> PiggyModel.layer(false));
        ModelLayerRegistry.registerModelLayer(PiggyRenderer.SADDLE, () -> PiggyModel.layer(true));
        EntityRendererProvider<CutePiggyEntity> renderer = PiggyRenderer::new;
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, CutePiggyMod.id("cute_piggy"), renderer);
        ClientPlayNetworking.registerGlobalReceiver(TrustFill.TYPE, (data, context) -> {
            if (context.player().level().getEntity(data.entity()) instanceof CutePiggyEntity pig)
                pig.setTrustFill(data.percent());
        });
    }
}
