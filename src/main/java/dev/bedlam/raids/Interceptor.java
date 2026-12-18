package dev.bedlam.raids;

import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Interceptor extends PathfinderMob {
    static EntityType<Interceptor> TYPE;
    Vec3 destination;
    long lastOrder;

    Interceptor(EntityType<? extends Interceptor> type, Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    @Override public void tick(){
        super.tick();
        if(level().isClientSide || !isAlive())return;
        if(lastOrder==0)lastOrder=level().getGameTime();
        if(level().getGameTime()-lastOrder>200){discard();return;}
        if(destination==null)return;
        Vec3 delta=destination.subtract(position());
        Vec3 motion=getDeltaMovement().lerp(delta.normalize().scale(Math.min(1.15,delta.length()*.15)),.24);
        setDeltaMovement(motion);
        setYRot((float)Math.toDegrees(Math.atan2(-motion.x,motion.z)));
        setXRot((float)Math.toDegrees(Math.atan2(-motion.y,motion.horizontalDistance())));
        hasImpulse=true;
    }
}

