package net.cutepiggy.client;

import net.cutepiggy.entity.CutePiggyEntity;
import net.cutepiggy.init.ModEntities;
import net.cutepiggy.network.TrustFill;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class PiggyClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(PiggyRenderer.BODY, () -> PiggyModel.layer(false));
        EntityModelLayerRegistry.registerModelLayer(PiggyRenderer.SADDLE, () -> PiggyModel.layer(true));
        EntityRendererProvider<CutePiggyEntity> renderer = PiggyRenderer::new;
        EntityRendererRegistry.register(ModEntities.CUTE_PIGGY, renderer);
        ClientPlayNetworking.registerGlobalReceiver(TrustFill.TYPE, (data, context) -> {
            if (context.player().level().getEntity(data.entity()) instanceof CutePiggyEntity pig)
                pig.setTrustFill(data.percent());
        });
    }
}
