package dev.bedlam.raids;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class CarrierSystems {
    private static List<BlockPos> repairable;
    private static List<BlockPos> oldRepairs;

    // 1.37.0 used x=±6 corridors and different doors. Do not repair a new wall into an old room.
    private static List<BlockPos> legacyStructure(Map<BlockPos,net.minecraft.world.level.block.state.BlockState> hull){
        var old=new java.util.LinkedHashSet<BlockPos>();
        for(var pos:repairable){
            int x=Math.abs(pos.getX()),y=pos.getY(),z=pos.getZ();
            if(hull.get(pos).is(PARTS.get("pipe")) || y<=-7 || y>=0 ||
                    (y==-1 && (x<8 || z>=32)) ||
                    (z==-57 || z==52 || x==17-Math.max(0,z-37)/3-Math.max(0,-z-43)/4 || x==3&&z>22)
                    || (pos.getX()==-15||pos.getX()==-13)&&z>=-42&&z<=-7&&y>=-3)
                old.add(pos);
        }
        for(int s:new int[]{-1,1})for(int z=-47;z<=32;z++){
            if(z>=-20&&z<=-5)continue;
            for(int y=-5;y<=-2;y++){
                if(Math.floorMod(z,12)>2 || s<0&&z>=-36&&z<=-34)old.add(new BlockPos(6*s,y,z));
                if(Math.floorMod(z,12)==5)for(int x=7;x<=15;x++)old.add(new BlockPos(s*x,y,z));
            }
        }
        return List.copyOf(old);
    }
    static void tick(ServerLevel l,ServerSubLevel ship,CompoundTag p) {
        long time=l.getGameTime();
        if(time%5!=0)return;
        if(time%20==0)CarrierSecurity.tick(l,ship,p);
        CarrierDefense.tick(l,ship,p);
        var a=ship.getPlot().getCenterBlock();
        var pose=ship.logicalPose();
        if(time%20!=0)return;
        var center=a.offset(Kurogane.CORE);
        if(!l.hasChunkAt(center))return;
        CarrierMachine core=l.getBlockEntity(center) instanceof CarrierMachine c && c.reactor()?c:null;
        if(core!=null){
            core.marine=true;
            core.bias=p.hasUUID("owner")?p.getInt("bias"):2;
            if(!p.hasUUID("owner")){
                core.water.fill(new FluidStack(Fluids.WATER,4000),IFluidHandler.FluidAction.EXECUTE);
                if(core.rods<2)core.rods=2;
            }else if(p.getBoolean("hose") && l.getBlockState(a.offset(Kurogane.PUMP)).is(PARTS.get("pump")))
                core.hose(pump(l,ship,p,core,a));
            else { core.hose(0); p.putString("pumpStatus","Поднят"); }
        }
        if(p.getBoolean("outpost"))CarrierLogistics.oncePerSecond(l,ship,p,core);
        boolean broken=core==null||!core.intact();
        if(!broken){p.remove("deadline");p.remove("scram");}
        if(broken&&!p.getBoolean("scram")){
            if(!p.contains("deadline"))p.putLong("deadline",time+900);
            long left=(p.getLong("deadline")-time)/20;
            var world=pose.transformPosition(Vec3.atCenterOf(center));
            for(var user:l.players())if(user.distanceToSqr(world)<110*110)
                user.displayClientMessage(Component.literal("§cR-9 • Авария "+left+" с • Останови реактор у реле или восстанови оболочку"),true);
            if(left<=0){
                p.remove("deadline");p.putBoolean("scram",true);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER,world.x,world.y,world.z,7,5,4,5,0);
                l.explode(null,center.getX()+.5,center.getY()+.5,center.getZ()+.5,10,Level.ExplosionInteraction.TNT);
                return;
            }
        }
        if(p.getBoolean("offline") || time%40!=0 || !l.getBlockState(a.offset(p.getBoolean("living")?Kurogane.CONTROL:Kurogane.REPAIR)).is(PARTS.get("repair"))
                 )return;
        var storage=l.getBlockEntity(a.offset(Kurogane.HOLD));
        net.minecraft.world.Container box=storage instanceof CarrierMachine m?m.cargo:storage instanceof ChestBlockEntity chest?chest:null;
        if(p.getBoolean("outpost")){
            var secondary=CarrierLogistics.bin(l,a.offset(CarrierLogistics.SPARES));
            if(CarrierLogistics.slot(secondary,Items.IRON_INGOT)>=0)box=secondary;
        }
        if(box==null)return;
        var hull=SableRaidShips.blueprint();
        if(repairable==null)repairable=hull.entrySet().stream().filter(e->e.getValue().is(PARTS.get("armor"))
                ||e.getValue().is(PARTS.get("pipe"))).map(Map.Entry::getKey).toList();
        var plan=repairable;
        if(!p.getBoolean("bulkheads")){
            if(oldRepairs==null)oldRepairs=legacyStructure(hull);
            plan=oldRepairs;
        }
        int i=p.getInt("cursor");
        for(int j=0;j<512;j++){
            var rel=plan.get(i++%plan.size());
            if(!p.getBoolean("outpost") && (rel.getY()>0 && rel.getX()<=-6
                    || rel.getY()>=-5 && rel.getY()<=-2 && rel.getX()<=-8 && rel.getZ()==12))continue;
            var pos=a.offset(rel);
            if(!l.hasChunkAt(pos)||!l.isEmptyBlock(pos))continue;
            for(int slot=0;slot<box.getContainerSize();slot++)if(box.getItem(slot).is(Items.IRON_INGOT)){
                var state=hull.get(rel);
                    if(state==null||!state.is(PARTS.get("pipe")))state=PARTS.get("armor").defaultBlockState();
                    if(l.setBlockAndUpdate(pos,state))box.removeItem(slot,1);
                break;
            }
            break;
        }
        p.putInt("cursor",i%plan.size());
    }

    private static int pump(ServerLevel l,ServerSubLevel ship,CompoundTag p,CarrierMachine core,BlockPos a){
        p.putString("pumpStatus","Останови ход");
        var body=dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
        if(!body.isValid()||!FlightControl.canPump(p.getInt("flight"),p.getInt("speed"),body.getLinearVelocity().length()))return 0;
        p.putString("pumpStatus","Нет цистерны");
        int tanks=0;
        for(int s:new int[]{-1,1})for(int z=-24;z<=-18;z+=2)if(l.getBlockState(a.offset(10*s,-5,z)).is(PARTS.get("tank")))tanks++;
        if(tanks==0)return 0;
        Vec3 nozzle=ship.logicalPose().transformPosition(Vec3.atCenterOf(a.offset(0,-10,-12)));
        int sea=l.getSeaLevel()-1;
        p.putString("pumpStatus","Вне океана");
        if(nozzle.y<sea || nozzle.y-sea>96)return 0;
        BlockPos at=BlockPos.containing(nozzle.x,sea,nozzle.z);
        if(!l.hasChunkAt(at)||!l.getBiome(at).is(BiomeTags.IS_OCEAN))return 0;
        for(int i=0;i<8;i++)if(!l.getFluidState(at.below(i)).isSourceOfType(Fluids.WATER))return 0;
        for(int y=sea+1;y<nozzle.y;y++)if(!l.isEmptyBlock(at.atY(y)))return 0;
        l.sendParticles(ParticleTypes.SPLASH,nozzle.x,sea+1,nozzle.z,12,.5,.1,.5,.03);
        int amount=Math.min(8000,tanks*64000-core.water.getFluidAmount());
        if(amount>0)core.water.fill(new FluidStack(Fluids.WATER,amount),IFluidHandler.FluidAction.EXECUTE);
        p.putString("pumpStatus",amount>0?"Закачка":"Полный бак");
        return (int)Math.ceil(nozzle.y-sea);
    }
}

