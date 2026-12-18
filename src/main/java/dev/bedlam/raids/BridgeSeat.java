package dev.bedlam.raids;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class BridgeSeat extends Entity {
    static EntityType<BridgeSeat> TYPE;
    private ServerSubLevel ship;
    private BlockPos seat;
    BridgeSeat(EntityType<?> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    static void sit(ServerPlayer user,ServerSubLevel ship,BlockPos pos){
        if(user.isPassenger())return;
        BridgeSeat e=new BridgeSeat(TYPE,user.level());
        e.ship=ship;e.seat=pos.immutable();
        e.follow();
        if(!user.level().getEntitiesOfClass(BridgeSeat.class,e.getBoundingBox().inflate(.2)).isEmpty())return;
        if(user.level().addFreshEntity(e)&&!user.startRiding(e,true))e.discard();
    }
    private void follow(){setPos(ship.logicalPose().transformPosition(Vec3.atCenterOf(seat).add(0,-.12,0)));}
    @Override public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(!isVehicle()||ship==null||ship.isRemoved()||(!level().getBlockState(seat).is(CarrierParts.PARTS.get("seat")) && !level().getBlockState(seat).is(CarrierParts.PARTS.get("sofa"))))discard();
        else follow();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){}
    @Override protected void readAdditionalSaveData(CompoundTag data){}
    @Override protected void addAdditionalSaveData(CompoundTag data){}
}

