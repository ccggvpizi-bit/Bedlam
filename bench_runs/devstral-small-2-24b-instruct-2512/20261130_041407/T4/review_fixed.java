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
        return Component.literal("Будьте осторожны!").withStyle(ChatFormatting.DARK_RED);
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
                BlockPos feetPos = player.blockPosition().below();
                replaceBlock(level, feetPos);
                replaceBlock(level, feetPos.north());
                replaceBlock(level, feetPos.south());
                replaceBlock(level, feetPos.east());
                replaceBlock(level, feetPos.west());
                replaceBlock(level, feetPos.north().east());
                replaceBlock(level, feetPos.north().west());
                replaceBlock(level, feetPos.south().east());
                replaceBlock(level, feetPos.south().west());
            }
        }

        if (age % 200 == 0) {
            Component warning = Component.literal("Пол превращается в лаву!").withStyle(ChatFormatting.RED);
            for (ServerPlayer player : ctx.players()) {
                player.displayClientMessage(warning, true);
            }
        }
    }

    private void replaceBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) return;
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (destroySpeed < 0) return;

        originalStates.putIfAbsent(pos.immutable(), state);
        level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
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
