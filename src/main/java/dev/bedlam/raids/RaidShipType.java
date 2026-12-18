package dev.bedlam.raids;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

enum RaidShipType {
    PIRATE("Пиратский парусник", 13, 4, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS,
            Blocks.STRIPPED_DARK_OAK_LOG, Blocks.RED_WOOL, Blocks.BLACK_WOOL, BuiltInLootTables.SHIPWRECK_TREASURE),
    COURIER("Парусник Эндер-курьеров", 22, 14, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.PURPUR_BLOCK,
            Blocks.OBSIDIAN, Blocks.PURPLE_STAINED_GLASS, Blocks.CRYING_OBSIDIAN, BuiltInLootTables.END_CITY_TREASURE),
    ARASAKA("Куроганэ", 60, 19, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE,
            Blocks.POLISHED_BLACKSTONE, Blocks.RED_CONCRETE, Blocks.IRON_BLOCK, BuiltInLootTables.BASTION_TREASURE);

    final String title;
    final int lengthRadius;
    final int beam;
    final Block hull;
    final Block deck;
    final Block frame;
    final Block accent;
    final Block trim;
    final ResourceKey<LootTable> cargo;

    RaidShipType(String title, int lengthRadius, int beam, Block hull, Block deck,
                Block frame, Block accent, Block trim, ResourceKey<LootTable> cargo) {
        this.title = title;
        this.lengthRadius = lengthRadius;
        this.beam = beam;
        this.hull = hull;
        this.deck = deck;
        this.frame = frame;
        this.accent = accent;
        this.trim = trim;
        this.cargo = cargo;
    }

    double cruiseSpeed(double seconds) {
        return switch (this) {
            case PIRATE -> 2.45 + 0.65 * Math.sin(seconds * 0.75);
            case COURIER -> 1.65 + 4.0 * Math.pow((1.0 + Math.cos(seconds * 1.15)) * 0.5, 6);
            case ARASAKA -> 3.4;
        };
    }

    double altitudeOffset(double seconds) {
        return switch (this) {
            case PIRATE -> 1.35 * Math.sin(seconds * 0.4);
            case COURIER -> 0.42 * Math.sin(seconds * 1.15);
            case ARASAKA -> 0.0;
        };
    }

    Block engine() {
        return switch (this) {
            case PIRATE -> Blocks.LODESTONE;
            case COURIER -> Blocks.AMETHYST_BLOCK;
            case ARASAKA -> Blocks.REDSTONE_BLOCK;
        };
    }
}
