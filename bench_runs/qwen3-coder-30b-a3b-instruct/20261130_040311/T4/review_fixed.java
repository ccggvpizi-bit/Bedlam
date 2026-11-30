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
import net.minecraft.world.level.material.FluidState;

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
        for (ServerPlayer p : ctx.players()) {
            if (!p.onGround()) {
                continue;
            }
            
            BlockPos playerPos = p.blockPosition();
            // Check 9 blocks: center and 8 neighbors at the same Y level as player's feet
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = playerPos.offset(dx, 0, dz);
                    
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                        continue;
                    }
                    
                    // Check destroy speed
                    float speed = state.getDestroySpeed(level, pos);
                    if (speed < 0) {
                        continue;
                    }
                    
                    // Store original block
                    BlockPos immutablePos = pos.immutable();
                    originalBlocks.putIfAbsent(immutablePos, state);
                    
                    // Change to magma block
                    level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                }
            }
        }
        
        if (age % 200 == 0) {
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("ПОЛ — ЭТО ЛАВА").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            }
        }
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
}
