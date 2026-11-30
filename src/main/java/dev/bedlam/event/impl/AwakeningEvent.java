package dev.bedlam.event.impl;

import dev.bedlam.entity.LivingBlock;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Оживление: случайные блоки вокруг игроков обзаводятся ручками, ножками и именем и просыпаются.
 * Кто-то добрый и идёт за игроком, кто-то злой. По окончании ивента все оставшиеся засыпают.
 */
public class AwakeningEvent extends BedlamEvent {
    private static final Set<Block> ALLOWED = Set.of(
            Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.DIRT, Blocks.COARSE_DIRT,
            Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.GRAVEL, Blocks.CLAY, Blocks.SNOW_BLOCK,
            Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.CRAFTING_TABLE, Blocks.FURNACE,
            Blocks.PUMPKIN, Blocks.MELON, Blocks.HAY_BLOCK, Blocks.DEEPSLATE, Blocks.ANDESITE,
            Blocks.GRANITE, Blocks.DIORITE);

    private static final String[] NAMES = {
            "Борис Булыжник", "Гравий Иваныч", "Дубовый Дима", "Печка Петровна", "Верстак Валера",
            "Тыква Тоня", "Дёрн Дмитрич", "Песчаный Паша", "Каменюка Костя", "Арбузик Аркадий",
            "Глина Галя", "Сено Семёныч", "Гранит Гоша", "Андезит Андрей"};

    private final List<LivingBlock> awake = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ОЖИВЛЕНИЕ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Блоки проснулись. Не все — добрые.").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 20 * 75;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        boolean wakingTime = age < durationTicks() - 20 * 15;
        if (wakingTime && age % 25 == 0) {
            for (ServerPlayer p : ctx.players()) {
                awaken(ctx, p);
            }
        }
        awake.removeIf(b -> !b.isAlive());
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (LivingBlock b : new ArrayList<>(awake)) {
            b.fallAsleep(); // снова становятся блоками
        }
        awake.clear();
    }

    private void awaken(EventContext ctx, ServerPlayer p) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (int tries = 0; tries < 25; tries++) {
            BlockPos q = p.blockPosition().offset(r.nextInt(41) - 20, r.nextInt(7) - 3, r.nextInt(41) - 20);
            if (!level.hasChunkAt(q)) {
                continue;
            }
            BlockState s = level.getBlockState(q);
            if (!ALLOWED.contains(s.getBlock()) || !level.getBlockState(q.above()).isAir()) {
                continue;
            }
            level.removeBlock(q, false);
            LivingBlock lb = Spawns.spawn(level, ModEntities.LIVING_BLOCK, q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            if (lb == null) {
                return;
            }
            lb.setup(s, r.nextBoolean(), NAMES[r.nextInt(NAMES.length)]);
            awake.add(lb);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, lb.getX(), lb.getY() + 0.6, lb.getZ(), 10, 0.3, 0.4, 0.3, 0.0);
            level.playSound(null, q, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.NEUTRAL, 0.6F, 1.4F);
            return;
        }
    }
}
