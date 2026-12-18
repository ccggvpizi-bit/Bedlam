package dev.bedlam.animations.client;

import dev.bedlam.client.ClientCodexState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = "bedlam", value = Dist.CLIENT)
public final class CeilingCamera {
    private static LocalPlayer previousPlayer;
    private static float previous;
    private static float current;

    private CeilingCamera() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (previousPlayer != client.player) {
            previousPlayer = client.player;
            previous = 0F;
            current = 0F;
        }
        if (client.isPaused()) return;
        previous = current;
        boolean inverted = client.player != null && client.player.isAlive() && !client.player.isSpectator()
                && ClientCodexState.ceilingInverted;
        current = inverted ? Math.min(1F, current + 0.1F) : Math.max(0F, current - 0.1F);
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || event.getCamera().getEntity() != client.player
                || !client.options.getCameraType().isFirstPerson()) return;
        float progress = Mth.lerp((float) event.getPartialTick(), previous, current);
        float eased = progress * progress * (3F - 2F * progress);
        event.setRoll(event.getRoll() + 180F * eased);
    }
}
