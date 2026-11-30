package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

public class BenchMagmaFloorEvent extends BedlamEvent {
    private final Map<BlockPos, BlockState> originalStates = new LinkedHashMap<>();

    @Override
    public Component title() {
        return Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Берегите ноги!").withStyle(ChatFormatting.DARK_RED);
    }

    @Override
    public int durationTicks() {
        return 600;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 10 == 0) {
            ServerLevel level = ctx.level();
            for (ServerPlayer player : ctx.players()) {
                if (!player.onGround()) continue;
                BlockPos feetPos = new BlockPos((int) Math.floor(player.getX()), (int) Math.floor(player.getY() - 1), (int) Math.floor(player.getZ()));
                replaceBlocks(level, feetPos);
            }
        }

        if (age % 200 == 0) {
            for (ServerPlayer player : ctx.players()) {
                player.displayClientMessage(Component.literal("Осторожно: пол горячий!").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    private void replaceBlocks(ServerLevel level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz);
                BlockState state = level.getBlockState(pos);

                if (!state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0) {
                    originalStates.putIfAbsent(pos.immutable(), state);
                    level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (Map.Entry<BlockPos, BlockState> entry : originalStates.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        originalStates.clear();
    }
}
