package dev.bedlam.event.impl;

import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/** Бартеры торгового табора. Всё за золото. Меняй и добавляй свободно. */
final class TraderCampTrades {
    private TraderCampTrades() {}

    private static MerchantOffer offer(Item cost, int costCount, ItemStack result, int maxUses) {
        return new MerchantOffer(new ItemCost(cost, costCount), result, maxUses, 0, 0.0F);
    }

    /** Еда и лягушачий свет. */
    static List<MerchantOffer> foodAndFrogs() {
        return List.of(
                offer(Items.GOLD_INGOT, 3, new ItemStack(Items.GOLDEN_CARROT, 16), 6),
                offer(Items.GOLD_INGOT, 6, new ItemStack(Items.OCHRE_FROGLIGHT, 2), 4),
                offer(Items.GOLD_INGOT, 6, new ItemStack(Items.PEARLESCENT_FROGLIGHT, 2), 4),
                offer(Items.GOLD_INGOT, 4, new ItemStack(Items.SLIME_BLOCK, 3), 5));
    }

    /** Приключенческое. */
    static List<MerchantOffer> adventure() {
        return List.of(
                offer(Items.GOLD_INGOT, 6, new ItemStack(Items.ENDER_PEARL, 4), 5),
                offer(Items.GOLD_INGOT, 12, new ItemStack(Items.TOTEM_OF_UNDYING), 1),
                offer(Items.GOLD_INGOT, 8, new ItemStack(Items.SADDLE), 2),
                offer(Items.GOLD_INGOT, 5, new ItemStack(Items.NAME_TAG), 3));
    }

    /** Дорого-богато. */
    static List<MerchantOffer> riches() {
        return List.of(
                offer(Items.GOLD_INGOT, 24, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), 1),
                offer(Items.GOLD_INGOT, 16, new ItemStack(Items.DIAMOND, 3), 3),
                offer(Items.GOLD_BLOCK, 8, new ItemStack(Items.NETHERITE_INGOT), 1),
                offer(Items.GOLD_BLOCK, 7, new ItemStack(Items.ELYTRA), 1));
    }
}
