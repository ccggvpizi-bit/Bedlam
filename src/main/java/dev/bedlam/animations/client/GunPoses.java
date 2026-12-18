package dev.bedlam.animations.client;

import dev.bedlam.animations.GunMotion;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class GunPoses {
    private static final WeakHashMap<AbstractClientPlayer, State> POSES = new WeakHashMap<>();

    private GunPoses() {}

    public static void receive(GunMotion motion) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(motion.entityId()) instanceof AbstractClientPlayer player)) {
            return;
        }
        State state = POSES.computeIfAbsent(player, ignored -> new State());
        ItemStack weapon = player.getMainHandItem();
        state.weapon = weapon.getItem();
        if (motion.recoil() > 0) {
            state.shotAt = player.tickCount;
            state.recoil = Mth.clamp(motion.recoil() / 100F, 0.18F, 0.65F);
            return;
        }

        state.reloadAt = player.tickCount;
        state.reloadLeft = motion.reloadLeft();
        state.reloadTotal = motion.reloadTotal();
    }

    public static float recoil(AbstractClientPlayer player, float age) {
        State state = current(player);
        if (state == null) return 0F;
        return state.recoil * (1F - Mth.clamp((age - state.shotAt) / 6F, 0F, 1F));
    }

    public static float reload(AbstractClientPlayer player, float age) {
        State state = current(player);
        if (state == null || state.reloadLeft <= 0 || state.reloadTotal <= 0) return 0F;
        float remaining = state.reloadLeft - Math.max(0F, age - state.reloadAt);
        if (remaining <= 0F) return 0F;
        float progress = 1F - Mth.clamp(remaining / state.reloadTotal, 0F, 1F);
        return Mth.sin(progress * Mth.PI);
    }

    private static State current(AbstractClientPlayer player) {
        State state = POSES.get(player);
        if (state != null && state.weapon != player.getMainHandItem().getItem()) {
            POSES.remove(player);
            return null;
        }
        return state;
    }

    private static final class State {
        private net.minecraft.world.item.Item weapon;
        private int shotAt;
        private float recoil;
        private int reloadAt;
        private int reloadLeft;
        private int reloadTotal;
    }
}
