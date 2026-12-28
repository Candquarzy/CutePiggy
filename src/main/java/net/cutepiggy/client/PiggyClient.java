package net.cutepiggy.client;

import net.cutepiggy.CutePiggyMod;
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

        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
                .registerReloadListener(new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
                    public net.minecraft.resources.ResourceLocation getFabricId() { return CutePiggyMod.id("heart"); }
                    public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
                        TrustHeart.reload(manager);
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(TrustFill.TYPE, (client, handler, buf, sender) -> {
            int entity = buf.readVarInt(), percent = buf.readVarInt();
            client.execute(() -> {
                if (client.level != null && client.level.getEntity(entity) instanceof CutePiggyEntity pig)
                    pig.setTrustFill(percent);
            });
        });
    }
}
