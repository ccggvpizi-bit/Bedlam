package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Shockwaves;
import dev.bedlam.util.Spawns;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Гига-астероид: за 10 секунд на землю падает глыба размером с гору (набор огромных block_display),
 * потом взрыв, ударная волна и огромный кратер, выложенный горячей породой (с редкими сокровищами).
 */
public class GigaAsteroidEvent extends BedlamEvent {
    private static final int FALL_TICKS = 200;
    private static final int CRATER_R = 22;
    private static final double DRIFT_X = 0.20;
    private static final double DRIFT_Z = 0.10;

    // блок, смещение центра (x,y,z), размер (x,y,z)
    private static final Object[][] BOXES = {
            {"minecraft:blackstone", 0, 0, 0, 34, 28, 32},
            {"minecraft:tuff", 6, -8, 4, 26, 30, 28},
            {"minecraft:basalt", -7, 4, -6, 28, 26, 30},
            {"minecraft:blackstone", 10, 8, -10, 20, 18, 20},
            {"minecraft:deepslate", -12, -4, 9, 18, 20, 18},
            {"minecraft:magma_block", 0, -14, 0, 20, 10, 20}};

    private BlockPos impact;
    private double fallPerTick;
    private int digY;           // текущий слой копания кратера (сверху вниз)
    private int digEnd;
    private boolean landed;
    private boolean digging;

    @Override
    public Component title() {
        return Component.literal("ГИГА-АСТЕРОИД").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Размером с гору. Падает сюда.").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return FALL_TICKS + 20 * 25;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        for (int i = 0; i < 15 && impact == null; i++) {
            impact = Spawns.surfaceAround(level, anchor.blockPosition(), 55, 85);
        }
        if (impact == null) {
            return false;
        }
        double landingY = impact.getY() + 12;
        double startY = Math.min(impact.getY() + 190, 300);
        fallPerTick = (startY - landingY) / FALL_TICKS;
        double sx = impact.getX() + 0.5 - DRIFT_X * FALL_TICKS;
        double sz = impact.getZ() + 0.5 - DRIFT_Z * FALL_TICKS;

        for (Object[] b : BOXES) {
            String cmd = String.format(Locale.ROOT,
                    "summon minecraft:block_display %.2f %.2f %.2f {Tags:[\"bedlam_ast\"],view_range:6f,"
                            + "brightness:{sky:15,block:15},block_state:{Name:\"%s\"},"
                            + "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
                            + "scale:[%df,%df,%df],translation:[%.1ff,%.1ff,%.1ff]}}",
                    sx + (int) b[1], startY + (int) b[2], sz + (int) b[3], b[0],
                    (int) b[4], (int) b[5], (int) b[6],
                    -(int) b[4] / 2.0, -(int) b[5] / 2.0, -(int) b[6] / 2.0);
            command(ctx, cmd);
        }
        Component msg = Component.literal("Падение в точке %d %d %d — бегите!".formatted(
                impact.getX(), impact.getY(), impact.getZ())).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : players) {
            p.sendSystemMessage(msg);
        }
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        if (age < FALL_TICKS) {
            command(ctx, String.format(Locale.ROOT,
                    "execute as @e[type=minecraft:block_display,tag=bedlam_ast] at @s run tp @s ~%.3f ~%.3f ~%.3f",
                    DRIFT_X, -fallPerTick, DRIFT_Z));
            if (age % 20 == 0) {
                int left = (FALL_TICKS - age) / 20;
                for (ServerPlayer p : ctx.players()) {
                    p.displayClientMessage(Component.literal("Падение через " + left + " с").withStyle(ChatFormatting.RED), true);
                    level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.AMBIENT, 2.0F, 0.5F);
                }
            }
            return;
        }
        if (!landed) {
            landed = true;
            land(ctx);
        }
        if (digging) {
            digSlices(level, 6);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        command(ctx, "kill @e[type=minecraft:block_display,tag=bedlam_ast]");
        if (impact != null && digging) {
            digSlices(ctx.level(), 1000); // достроить кратер, если не успели
        }
    }

    // ------------------------------------------------------------------ удар

    private void land(EventContext ctx) {
        ServerLevel level = ctx.level();
        command(ctx, "kill @e[type=minecraft:block_display,tag=bedlam_ast]");
        double cx = impact.getX() + 0.5;
        double cy = impact.getY() + 2;
        double cz = impact.getZ() + 0.5;

        level.explode(null, cx, cy, cz, 8.0F, Level.ExplosionInteraction.NONE);
        level.explode(null, cx, cy + 6, cz, 10.0F, Level.ExplosionInteraction.NONE);

        // огромная ударная волна: кольцо пыли, отбрасывание, урон, срыв листвы и травы
        Shockwaves.spawn(level, cx, cy, cz, 150, 3.0, 16.0F, 3.4, true);

        for (ServerPlayer p : ctx.players()) {
            level.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, cx, cy + 8, cz, 6, 10, 3, 10, 0.0);
            level.sendParticles(p, ParticleTypes.LARGE_SMOKE, true, cx, cy + 10, cz, 120, 14, 8, 14, 0.05);
            double dx = p.getX() - cx;
            double dz = p.getZ() - cz;
            if (dx * dx + dz * dz < 160.0 * 160.0) {
                Fx.give(p, "nausea", 160, 0);
            }
        }
        digY = impact.getY() - 6 + CRATER_R;
        digEnd = impact.getY() - 6 - CRATER_R;
        digging = true;
    }

    /** Копает кратер по горизонтальным слоям сверху вниз и обкладывает чашу горячей породой. */
    private void digSlices(ServerLevel level, int slices) {
        int cx = impact.getX();
        int cz = impact.getZ();
        int cy = impact.getY() - 6;
        RandomSource r = level.getRandom();
        for (int s = 0; s < slices && digY >= digEnd; s++, digY--) {
            int dy = digY - cy;
            int outer = CRATER_R + 2;
            for (int dx = -outer; dx <= outer; dx++) {
                for (int dz = -outer; dz <= outer; dz++) {
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > outer * outer) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(cx + dx, digY, cz + dz);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState st = level.getBlockState(pos);
                    if (st.isAir() || st.is(Blocks.BEDROCK)) {
                        continue;
                    }
                    if (d2 <= CRATER_R * CRATER_R) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    } else if (digY <= cy + 2 && st.getFluidState().isEmpty()) {
                        level.setBlock(pos, lining(r), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }

    private static BlockState lining(RandomSource r) {
        double x = r.nextDouble();
        Block b;
        if (x < 0.003) b = Blocks.ANCIENT_DEBRIS;
        else if (x < 0.009) b = Blocks.DEEPSLATE_DIAMOND_ORE;
        else if (x < 0.05) b = Blocks.GILDED_BLACKSTONE;
        else if (x < 0.30) b = Blocks.MAGMA_BLOCK;
        else if (x < 0.65) b = Blocks.BLACKSTONE;
        else if (x < 0.85) b = Blocks.BASALT;
        else b = Blocks.OBSIDIAN;
        return b.defaultBlockState();
    }

    private void command(EventContext ctx, String cmd) {
        CommandSourceStack src = ctx.server().createCommandSourceStack().withLevel(ctx.level()).withSuppressedOutput();
        ctx.server().getCommands().performPrefixedCommand(src, cmd);
    }
}
