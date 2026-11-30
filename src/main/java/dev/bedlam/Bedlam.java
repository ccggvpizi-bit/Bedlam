package dev.bedlam;

import dev.bedlam.command.BedlamCommand;
import dev.bedlam.event.BedlamEvents;
import dev.bedlam.event.EventManager;
import dev.bedlam.event.Triggers;
import dev.bedlam.barracks.Barracks;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Shockwaves;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Bedlam implements ModInitializer {
    public static final String MOD_ID = "bedlam";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModEntities.register();
        BedlamEvents.registerAll();
        EventManager.init();
        Triggers.init();
        Shockwaves.init();
        Barracks.init();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> BedlamCommand.register(dispatcher));
        LOGGER.info("Bedlam загружен: {} ивентов", EventManager.ids().size());
    }
}
