package dev.bedlam.raids;

import dev.bedlam.event.EventManager;
import dev.bedlam.event.impl.SkyRaidersEvent;
import dev.bedlam.item.ModItems;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.weapon.WeaponKind;
import dev.bedlam.weapon.WeaponModKind;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import static dev.bedlam.raids.CarrierParts.PARTS;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

final class CarrierLogistics {
    static final BlockPos RADIO=new BlockPos(12,-5,-3), FARM=new BlockPos(8,-5,-41),
            ISSUE=new BlockPos(10,-5,24), SPARES=new BlockPos(9,-5,44);
    static int bay(BlockPos pos){
        for(int i=0;i<4;i++)if(pos.equals(new BlockPos(-8,1,-36+11*i)))return i;
        return -1;
    }

    static SimpleContainer bin(ServerLevel l,BlockPos pos){
        return l.hasChunkAt(pos)&&l.getBlockState(pos).is(PARTS.get("stores"))&&
                l.getBlockEntity(pos) instanceof CarrierMachine machine ? machine.cargo:null;
    }

    private static void stock(ServerLevel l,BlockPos a,int x,int z,Item item,int count){
        SimpleContainer box=bin(l,a.offset(x,-5,z));
        if(box!=null&&item!=null)box.addItem(new ItemStack(item,count));
    }

    // Only called on initial assembly, never on a level load or repair.
    static void supply(ServerLevel l,BlockPos a,CompoundTag p){
        var sidearm=ModItems.weaponItem(WeaponKind.GLOCK19);
        if(sidearm!=null)p.put("sidearm",sidearm.getDefaultInstance().save(l.registryAccess()));
        stock(l,a,9,24,ModItems.AMMO_PISTOL,16);
        stock(l,a,12,24,ModItems.weaponModItem(WeaponModKind.RED_DOT),1);
        stock(l,a,12,24,ModItems.CLEANING_KIT,1);
        stock(l,a,-10,25,ModItems.BIONIC_SCRAP,3);
        stock(l,a,-10,25,ModItems.BIONIC_ARMS,1);
        stock(l,a,-15,1,ModItems.IMMUNOBLOCKER,1);
        stock(l,a,-15,1,ModItems.ANTIRAD_INJECTOR,1);
        stock(l,a,-10,36,Items.BREAD,5);
        stock(l,a,-10,39,Items.COOKED_BEEF,3);
        stock(l,a,-10,42,ModItems.IMMUNOBLOCKER,1);
        stock(l,a,-8,-46,Items.BAKED_POTATO,4);
        stock(l,a,-11,48,ModItems.ANTIRAD_INJECTOR,1);
        stock(l,a,9,44,Items.IRON_INGOT,12);
        stock(l,a,9,44,ModItems.NANO_REPAIR_KIT,1);
        stock(l,a,7,-41,Items.WHEAT_SEEDS,8);
        for(int i=0;i<4;i++){
            var parts=bin(l,a.offset(-7,1,-36+11*i));
            if(parts!=null)parts.addItem(new ItemStack(Items.IRON_INGOT,2));
        }
    }

    static int slot(SimpleContainer box,Item item){
        if(box!=null)for(int i=0;i<box.getContainerSize();i++)if(box.getItem(i).is(item))return i;
        return -1;
    }

    static void oncePerSecond(ServerLevel l,ServerSubLevel ship,CompoundTag p,CarrierMachine core){
        var a=ship.getPlot().getCenterBlock();
        radio(l,ship,p,a);
        if(!p.getBoolean("irrigate"))return;
        if(!l.hasChunksAt(a.offset(7,-5,-43),a.offset(10,-2,-41))||!l.getBlockState(a.offset(FARM)).is(PARTS.get("grow")) || core==null ||
                !l.getBlockState(a.offset(7,-5,-43)).is(PARTS.get("tank")) ||
                !l.getBlockState(a.offset(10,-5,-41)).is(PARTS.get("greens")) ||
                !l.getBlockState(a.offset(10,-2,-41)).is(PARTS.get("lamp"))){
            p.putString("cropStatus","Проверь узлы");return;
        }
        var box=bin(l,a.offset(7,-5,-41));
        int seed=slot(box,Items.WHEAT_SEEDS);
        ItemStack crop=new ItemStack(Items.WHEAT);
        var step=OutpostRules.advance(p.getInt("growth"),seed>=0,core.water.getFluidAmount(),
                box!=null && box.canAddItem(crop));
        p.putString("cropStatus",step.status());
        if(step.harvest()){
            box.removeItem(seed,1);
            core.water.drain(OutpostRules.WATER,EXECUTE);
            box.addItem(crop);
        }
        p.putInt("growth",step.seconds());
    }

    static boolean linked(ServerLevel l,BlockPos a,CompoundTag p){
        return !p.getBoolean("silent") && l.hasChunkAt(a.offset(RADIO)) && l.hasChunkAt(a.offset(11,11,-12))
                && l.getBlockState(a.offset(RADIO)).is(PARTS.get("link"))
                && l.getBlockState(a.offset(11,11,-12)).is(PARTS.get("aerial"));
    }
    private static void radio(ServerLevel l,ServerSubLevel ship,CompoundTag p,BlockPos a){
        long now=l.getGameTime();
        if(!OutpostRules.request(p.hasUUID("owner"),p.getBoolean("called"),linked(l,a,p),
                EventManager.isEnabled() && EventManager.currentEvent() instanceof SkyRaidersEvent,now<p.getLong("alert"))){
            p.remove("dispatch");return;
        }
        var near=ship.logicalPose().transformPosition(Vec3.atCenterOf(a));
        if(l.players().stream().noneMatch(u->u.isAlive()&&!u.isSpectator()&&!u.isCreative()&&u.distanceToSqr(near)<80*80)){
            p.remove("dispatch");return;
        }
        if(!p.contains("dispatch"))p.putLong("dispatch",now+400);
        if(now<p.getLong("dispatch"))return;
        for(int x:new int[]{-3,3}){
            var landing=a.offset(x,6,-30);
            if(!l.hasChunkAt(landing)||!l.isEmptyBlock(landing)||!l.isEmptyBlock(landing.above())
                    ||l.isEmptyBlock(landing.below()))continue;
            var guard=ModEntities.ANDROID.spawn(l,landing,MobSpawnType.EVENT);
            if(guard!=null)p.putBoolean("called",true);
        }
        if(p.getBoolean("called"))p.remove("dispatch");
        else p.putLong("dispatch",now+1200);
    }
}
