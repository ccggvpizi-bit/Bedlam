package dev.bedlam.raids;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid="bedlam", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class HydrogenClient {
    @SubscribeEvent
    public static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(CarrierParts.machines,CarrierRenderer::new);
        event.registerEntityRenderer(BridgeSeat.TYPE,net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(Interceptor.TYPE,InterceptorRenderer::new);
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() {
                return ResourceLocation.withDefaultNamespace("block/water_still");
            }
            @Override public ResourceLocation getFlowingTexture() {
                return ResourceLocation.withDefaultNamespace("block/water_flow");
            }
            @Override public int getTintColor() { return 0xFF80E4FF; }
        }, CarrierParts.gas);
    }
}
