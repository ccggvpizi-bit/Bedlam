package dev.bedlam.event.impl;

import com.google.common.collect.LinkedHashMultimap;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.LinkedHashMap;
import java.util.Map;

public class BenchMagmaFloorEvent extends BedlamEvent {
    private final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
    
    @Override
    public Component title() {
        return Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно с ногами!").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 600;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 10 != 0) {
            return;
        }
        
        ServerLevel level = ctx.level();
        for (ServerPlayer player : ctx.players()) {
            if (!player.onGround()) {
                continue;
            }
            
            BlockPos playerPos = player.blockPosition();
            BlockPos basePos = playerPos.below();
            
            // Check the block directly below player's feet
            checkAndReplaceBlock(level, basePos);
            
            // Check 8 horizontal neighbors
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    BlockPos pos = basePos.offset(x, 0, z);
                    checkAndReplaceBlock(level, pos);
                }
            }
        }
    }

    private void checkAndReplaceBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        
        if (state.isAir() || 
            !state.getFluidState().isEmpty() ||
            state.hasBlockEntity() ||
            state.getDestroySpeed(level, pos) < 0) {
            return;
        }
        
        originalBlocks.putIfAbsent(pos.immutable(), state);
        level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            level.setBlock(pos, state, 3);
        }
        originalBlocks.clear();
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        super.onTick(ctx, age);
        
        if (age % 200 == 0) {
            for (ServerPlayer player : ctx.players()) {
                player.displayClientMessage(Component.literal("ПОЛ — ЭТО ЛАВА!").withStyle(ChatFormatting.RED), true);
            }
        }
    }
}
