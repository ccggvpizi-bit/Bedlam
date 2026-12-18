package dev.bedlam.raids;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class CarrierDefense {
    static void tick(ServerLevel l,ServerSubLevel ship,CompoundTag p){
        long now=l.getGameTime();
        var a=ship.getPlot().getCenterBlock();
        var pose=ship.logicalPose();
        Vec3 center=pose.transformPosition(Vec3.atCenterOf(a));
        ServerPlayer target=null;
        double nearest=96*96;
        if(!p.hasUUID("owner"))for(var player:l.players()){
            if(player.isCreative()||player.isSpectator()||!player.isAlive())continue;
            double distance=player.distanceToSqr(center);
            if(distance>nearest)continue;
            p.putLong("alert",now+300);
            Vec3 local=pose.transformPositionInverse(player.position()).subtract(Vec3.atCenterOf(a));
            if(Math.abs(local.x)<23 && Math.abs(local.z)<65 && local.y<18 && local.y>-13)continue;
            target=player;nearest=distance;
        }
        int tier=p.getBoolean("living")?CarrierSecurity.level(p,now):2;
        boolean alert=tier>=1&&!p.hasUUID("owner")&&now<p.getLong("alert");
        if(tier>=2 && target!=null && now%(tier==3?20:40)==0){
            for(int side:new int[]{-1,1})for(int z:new int[]{-48,18,33}){
                if(z>0 && now<p.getLong("sectorUntil"))continue;
                var pos=a.offset(side*12,2,z);
                if(!l.getBlockState(pos).is(CarrierParts.PARTS.get("turret")))continue;
                Vec3 muzzle=pose.transformPosition(Vec3.atCenterOf(pos).add(0,1.1,0));
                if(muzzle.distanceToSqr(target.position())<64*64 && l.getBlockEntity(pos) instanceof CarrierMachine gun){
                    var aim=pose.transformNormalInverse(target.getEyePosition().subtract(muzzle));
                    gun.aim=(float)Math.atan2(aim.x,aim.z);
                    gun.elevation=-(float)Math.atan2(aim.y,aim.horizontalDistance());
                    if(shoot(l,muzzle,target))gun.shot=now;
                    gun.sync(true);
                }
            }
        }
        for(int i=0;i<4;i++){
            String id="wing"+i;
            var pad=a.offset(-12,1,-40+11*i);
            Vec3 start=pose.transformPosition(Vec3.atBottomCenterOf(pad));
            Interceptor drone=p.hasUUID(id)&&l.getEntity(p.getUUID(id)) instanceof Interceptor d?d:null;
            boolean base=p.getBoolean("outpost");
            if(drone==null){
                if(base){
                    if(p.hasUUID(id)){
                        if(now-p.getLong("seen"+i)<220)continue;
                        p.remove(id);
                        p.remove("hp"+i);
                    }
                    boolean ready=(!p.contains("hp"+i)||p.getFloat("hp"+i)>=16)
                            && !p.getBoolean("ground"+i) && now>=p.getLong("nextLaunch");
                    boolean manual=p.hasUUID("owner")&&p.getBoolean("roll"+i);
                    if(!taxi(l,a,i,manual || alert&&ready) || manual || !clear(l,pad))continue;
                }
                if(!alert || now<p.getLong("nextLaunch") || !l.getBlockState(pad).is(CarrierParts.PARTS.get("interceptor")))continue;
                drone=new Interceptor(Interceptor.TYPE,l);
                drone.moveTo(start.x,start.y+.5,start.z,0,-45);
                if(base&&p.contains("hp"+i))drone.setHealth(p.getFloat("hp"+i));
                if(!l.setBlockAndUpdate(pad,Blocks.AIR.defaultBlockState()))continue;
                if(!l.addFreshEntity(drone)){
                    l.setBlockAndUpdate(pad,CarrierParts.PARTS.get("interceptor").defaultBlockState());
                    continue;
                }
                p.putUUID(id,drone.getUUID());
                p.putLong("nextLaunch",now+60);
            }
            if(!drone.isAlive())continue;
            if(base)p.putLong("seen"+i,now);
            drone.lastOrder=now;
            double angle=now*.017+i*Math.PI*.5;
            if(!alert || base&&p.getBoolean("ground"+i)){
                drone.destination=drone.distanceToSqr(start)<225?start.add(0,.35,0):start.add(0,10,0);
                if(drone.distanceToSqr(start)<4 && l.isEmptyBlock(pad) && (!base||clear(l,pad))
                        && l.setBlockAndUpdate(pad,CarrierParts.PARTS.get("interceptor").defaultBlockState())){
                    if(base)p.putFloat("hp"+i,drone.getHealth());
                    drone.discard();p.remove(id);
                }
            }else if(drone.tickCount<45)drone.destination=start.add(0,22,0);
            else if(target==null)drone.destination=center.add(Math.cos(angle)*38,24,Math.sin(angle)*53);
            else {
                drone.destination=target.position().add(12*Math.cos(angle),9,12*Math.sin(angle));
                if(now%(tier==3?40:60)==i*10 && drone.distanceToSqr(target)<40*40)shoot(l,drone.getEyePosition(),target);
            }
        }
    }


    // One block per five ticks. Only the single parked block is moved.
    private static boolean taxi(ServerLevel l,BlockPos a,int i,boolean launch){
        int z=-40+11*i;
        var fighter=CarrierParts.PARTS.get("interceptor");
        int x=0;
        for(int test=-12;test<=-8;test++){
            BlockPos here=a.offset(test,1,z);
            if(!l.hasChunkAt(here))return false;
            if(l.getBlockState(here).is(fighter)){
                if(x!=0)return false;
                x=test;
            }
        }
        if(x==0)return false;
        int goal=launch?-12:-8;
        if(x==goal)return launch;
        int next=x+Integer.signum(goal-x);
        var from=a.offset(x,1,z);
        var to=a.offset(next,1,z);
        if(!l.getBlockState(to.below()).is(CarrierParts.PARTS.get("rail")))return false;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=0;dy<=1;dy++){
            var cell=to.offset(dx,dy,dz);
            if(!l.hasChunkAt(cell)||!cell.equals(from)&&!l.isEmptyBlock(cell))return false;
        }
        if(!l.setBlock(from,Blocks.AIR.defaultBlockState(),2))return false;
        if(!l.setBlock(to,fighter.defaultBlockState(),2))l.setBlock(from,fighter.defaultBlockState(),2);
        return false;
    }

    private static boolean clear(ServerLevel l,BlockPos pad){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int h=0;h<=12;h++){
            var cell=pad.offset(x,h,z);
            if(!l.hasChunkAt(cell)||!cell.equals(pad)&&!l.isEmptyBlock(cell))return false;
        }
        return true;
    }

    private static boolean shoot(ServerLevel l,Vec3 from,ServerPlayer target){
        var to=target.getEyePosition();
        if(l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,target)).getType()!=HitResult.Type.MISS)return false;
        var delta=to.subtract(from);
        var arrow=new Arrow(l,from.x,from.y,from.z,Items.ARROW.getDefaultInstance(),null);
        arrow.setBaseDamage(1.6);
        arrow.setNoGravity(true);
        arrow.shoot(delta.x,delta.y,delta.z,3.2f,1);
        l.addFreshEntity(arrow);
        l.sendParticles(ParticleTypes.FLAME,from.x,from.y,from.z,6,.12,.12,.12,.06);
        l.playSound(null,from.x,from.y,from.z,net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST,
                net.minecraft.sounds.SoundSource.HOSTILE,1,.65f);
        return true;
    }
}

