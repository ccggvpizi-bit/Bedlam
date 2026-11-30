package dev.bedlam.entity;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/** Бежит за ближайшим игроком, если тот дальше 6 блоков и условие active выполнено. */
public class FollowPlayerGoal extends Goal {
    private final PathfinderMob mob;
    private final BooleanSupplier active;
    private Player target;

    public FollowPlayerGoal(PathfinderMob mob, BooleanSupplier active) {
        this.mob = mob;
        this.active = active;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!this.active.getAsBoolean()) {
            return false;
        }
        this.target = this.mob.level().getNearestPlayer(this.mob, 32.0);
        return this.target != null && this.mob.distanceToSqr(this.target) > 36.0;
    }

    @Override
    public boolean canContinueToUse() {
        return this.active.getAsBoolean() && this.target != null && this.target.isAlive()
                && this.mob.distanceToSqr(this.target) > 9.0;
    }

    @Override
    public void start() {
        this.mob.getNavigation().moveTo(this.target, 1.2);
    }

    @Override
    public void tick() {
        if (this.mob.tickCount % 10 == 0) {
            this.mob.getNavigation().moveTo(this.target, 1.2);
        }
    }

    @Override
    public void stop() {
        this.target = null;
        this.mob.getNavigation().stop();
    }
}
