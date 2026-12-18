package dev.bedlam.raids;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class CarrierSecurity {
    static final String[] LEVEL={"Низкая","Средняя","Высокая","Критическая"};
    static final long PERIOD=1200;
    static ServerSubLevel carrier(ServerLevel l,BlockPos pos){
        if(!l.hasChunkAt(pos)||!(Sable.HELPER.getContaining(l,pos) instanceof ServerSubLevel ship)||ship.isRemoved())return null;
        var tag=ship.getUserDataTag();
        return tag!=null&&tag.getCompound("bedlam_raid_ship").getBoolean("kurogane")?ship:null;
    }

    static boolean near(ServerPlayer player,ServerSubLevel ship,BlockPos pos){
        if(ship==null||ship.getLevel()!=player.level()||ship.isRemoved()||!player.isAlive()||player.isSpectator())return false;
        Vec3 local=Vec3.atCenterOf(pos);
        return player.distanceToSqr(ship.logicalPose().transformPosition(local))<36 ||
                player.distanceToSqr(local)<36;
    }

    static boolean protectedBlock(ServerPlayer player,BlockPos pos){
        if(player.isCreative())return false;
        var l=player.serverLevel();
        var ship=carrier(l,pos);
        if(ship==null)return false;
        var block=l.getBlockState(pos).getBlock();
        boolean own=PARTS.containsValue(block)||block==dev.bedlam.registry.ModBlocks.AUTODOC_STATION
                ||block==dev.bedlam.registry.ModBlocks.WEAPON_WORKBENCH||block==dev.bedlam.registry.ModBlocks.AMMO_WORKBENCH
                ||block==net.minecraft.world.level.block.Blocks.SPRUCE_TRAPDOOR
                ||net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString().equals("aeronautics:levitite");
        return OutpostRules.protectedPart(true,own,false);
    }

    static int stage(CompoundTag p){
        return OutpostRules.stage(p.hasUUID("owner"),p.getBoolean("offline"),p.getBoolean("hacked"));
    }
    static int level(CompoundTag p,long now){
        return p.hasUUID("owner")||now<p.getLong("quietUntil")?0:Math.clamp(p.getInt("alarm"),0,3);
    }
    static void escalate(CompoundTag p,long now,boolean mistake){
        if(!p.getBoolean("living")||p.hasUUID("owner")||now<p.getLong("quietUntil"))return;
        if(!p.contains("nextAlarm"))p.putLong("nextAlarm",now+PERIOD);
        boolean due=now>=p.getLong("nextAlarm");
        int before=level(p,now);
        int next=OutpostRules.escalate(before,mistake,due);
        if(next!=before){
            p.putInt("alarm",next);
            p.putLong("nextAlarm",now+PERIOD);
        }
    }

    static void describe(CompoundTag p,long now,CompoundTag d){
        if(!p.getBoolean("living"))return;
        int stage=stage(p),tier=level(p,now);
        d.putInt("stage",stage);
        d.putString("goal",switch(stage){
            case 1->"1/3  BAY 04 • отключи REPAIR CONTROL";
            case 2->"2/3  DATA • взломай сервер";
            case 3->"3/3  OPS • захвати мостик";
            default->"Борт под контролем • "+p.getString("captain");
        });
        d.putInt("alarm",tier);
        boolean quiet=p.getLong("quietUntil")>now;
        long remaining=(Math.max(0,p.getLong(quiet?"quietUntil":"nextAlarm")-now)+19)/20;
        d.putString("security",stage==4?"Оборона снята":quiet?"Подавление":LEVEL[tier]);
        d.putInt("seconds",stage==4||tier==3?0:(int)remaining);
        d.putBoolean("offline",p.getBoolean("offline"));
        d.putBoolean("hacked",p.getBoolean("hacked"));
        d.putBoolean("gate",p.getBoolean("gate"));
        d.putBoolean("sector",p.getLong("sectorUntil")>now);
    }

    static void tick(ServerLevel l,ServerSubLevel ship,CompoundTag p){
        if(!p.getBoolean("living"))return;
        long now=l.getGameTime();
        var a=ship.getPlot().getCenterBlock();
        var center=Vec3.atCenterOf(a);
        boolean inside=false;
        for(var user:l.players()){
            if(user.isSpectator()||user.isCreative()||!user.isAlive())continue;
            var rel=ship.logicalPose().transformPositionInverse(user.position()).subtract(center);
            if(Math.abs(rel.x)>20||Math.abs(rel.z)>61||rel.y< -10||rel.y>15)continue;
            inside=true;
            if(!p.hasUUID("owner")){
                escalate(p,now,false);
                if(level(p,now)>0)for(int side:new int[]{-1,1})for(int z:new int[]{-22,-6,14}){
                    String key="guard"+side+"_"+z;
                    if(p.hasUUID(key)&&l.getEntity(p.getUUID(key)) instanceof net.minecraft.world.entity.Mob guard
                            && guard.isAlive() && guard.getTarget()==null && guard.distanceToSqr(user)<32*32)
                        guard.setTarget(user);
                }
                if(now%100==0){
                    CompoundTag d=new CompoundTag();
                    describe(p,now,d);
                    user.displayClientMessage(Component.literal("§b"+d.getString("goal")+"  §6"+d.getString("security")+
                            (d.getInt("seconds")>0?" • "+d.getInt("seconds")+" с":"")),true);
                }
            }
        }
        if(!inside&&p.contains("nextAlarm")&&!p.hasUUID("owner"))
            p.putLong("nextAlarm",Math.min(now+PERIOD,p.getLong("nextAlarm")+20));
        boolean seal=level(p,now)>=1 && now>=p.getLong("sectorUntil");
        if(seal)for(var user:l.players()){
            var rel=ship.logicalPose().transformPositionInverse(user.position()).subtract(center);
            if(Math.abs(rel.x-4)<1 && rel.z>20 && rel.z<23 && rel.y> -8 && rel.y< -2){
                seal=false;
                break;
            }
        }
        boolean closed=false;
        for(int z=21;z<=22;z++)for(int y=-5;y<=-3;y++){
            var pos=a.offset(4,y,z);
            if(!l.hasChunkAt(pos))continue;
            var state=l.getBlockState(pos);
            if(!state.is(PARTS.get("shutter")))continue;
            if(state.getValue(BlockStateProperties.OPEN)==seal){

                l.setBlock(pos,state.setValue(BlockStateProperties.OPEN,!seal),2);
            }
            if(seal)closed=true;
        }
        p.putBoolean("gate",closed);
    }
}
