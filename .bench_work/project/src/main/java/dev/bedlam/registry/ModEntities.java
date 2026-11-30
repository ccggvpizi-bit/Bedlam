package dev.bedlam.registry;

import dev.bedlam.Bedlam;
import dev.bedlam.entity.ChaosFrog;
import dev.bedlam.entity.Demon;
import dev.bedlam.entity.Goblin;
import dev.bedlam.entity.LivingBlock;
import dev.bedlam.entity.Ufo;
import dev.bedlam.entity.WaterElemental;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {}

    public static final EntityType<ChaosFrog> CHAOS_FROG = register("chaos_frog",
            EntityType.Builder.of(ChaosFrog::new, MobCategory.MONSTER)
                    .sized(0.7F, 0.5F)
                    .clientTrackingRange(8));

    public static final EntityType<Goblin> GOBLIN = register("goblin",
            EntityType.Builder.of(Goblin::new, MobCategory.CREATURE)
                    .sized(0.5F, 1.1F)
                    .clientTrackingRange(8));

    public static final EntityType<WaterElemental> WATER_ELEMENTAL = register("water_elemental",
            EntityType.Builder.of(WaterElemental::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.9F)
                    .clientTrackingRange(8));

    public static final EntityType<LivingBlock> LIVING_BLOCK = register("living_block",
            EntityType.Builder.of(LivingBlock::new, MobCategory.CREATURE)
                    .sized(0.7F, 1.05F)
                    .clientTrackingRange(8));

    public static final EntityType<Ufo> UFO = register("ufo",
            EntityType.Builder.of(Ufo::new, MobCategory.MISC)
                    .sized(3.6F, 1.2F)
                    .fireImmune()
                    .clientTrackingRange(16));

    public static final EntityType<Demon> DEMON = register("demon",
            EntityType.Builder.of(Demon::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .fireImmune()
                    .clientTrackingRange(10));

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceLocation id = Bedlam.id(name);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, id, builder.build(id.toString()));
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(CHAOS_FROG, ChaosFrog.createAttributes());
        FabricDefaultAttributeRegistry.register(GOBLIN, Goblin.createAttributes());
        FabricDefaultAttributeRegistry.register(WATER_ELEMENTAL, WaterElemental.createAttributes());
        FabricDefaultAttributeRegistry.register(LIVING_BLOCK, LivingBlock.createAttributes());
        FabricDefaultAttributeRegistry.register(UFO, Ufo.createAttributes());
        FabricDefaultAttributeRegistry.register(DEMON, Demon.createAttributes());
    }
}
