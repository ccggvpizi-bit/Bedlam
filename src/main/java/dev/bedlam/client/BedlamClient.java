package dev.bedlam.client;

import dev.bedlam.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class BedlamClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(ChaosFrogModel.LAYER, ChaosFrogModel::createBodyLayer);
        EntityRendererRegistry.register(ModEntities.CHAOS_FROG, ChaosFrogRenderer::new);
        EntityRendererRegistry.register(ModEntities.GOBLIN, GoblinRenderer::new);
        EntityRendererRegistry.register(ModEntities.WATER_ELEMENTAL, WaterElementalRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(LivingBlockRenderer.LAYER, LivingBlockRenderer::createLayer);
        EntityRendererRegistry.register(ModEntities.LIVING_BLOCK, LivingBlockRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(UfoModel.LAYER, UfoModel::createBodyLayer);
        EntityRendererRegistry.register(ModEntities.UFO, UfoRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(DemonModel.LAYER, DemonModel::createBodyLayer);
        EntityRendererRegistry.register(ModEntities.DEMON, DemonRenderer::new);
    }
}
