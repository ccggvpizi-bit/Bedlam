package dev.bedlam.raids;

import dev.bedlam.item.ModItems;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static dev.bedlam.raids.CarrierParts.PARTS;

@EventBusSubscriber(modid="bedlam")
public final class CarrierControls {
    static final java.util.List<String> LEGENDS=java.util.List.of("repair_sign","security_sign","bridge_sign","arms","bio","food","shop","radio","farm","mess","rest","gym","air","sos","map","med","data","core","fuel","bay","ops","bunk");
    @SubscribeEvent
    public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        CarrierTerminal.active.clear();
    }
    @SubscribeEvent
    public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)CarrierTerminal.active.remove(player);
    }
    @SubscribeEvent
    public static void onBlast(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event){
        if(!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)||!ModList.get().isLoaded("sable"))return;
        event.getAffectedBlocks().removeIf(pos->{
            if(!level.hasChunkAt(pos))return false;
            var block=level.getBlockState(pos).getBlock();
            return (block==PARTS.get("repair")||block==PARTS.get("helm")||block==PARTS.get("server")
                    ||block==PARTS.get("override")||block==PARTS.get("engineering")||block==PARTS.get("breaker"))
                    &&CarrierSecurity.carrier(level,pos)!=null;
        });
    }
    @SubscribeEvent
    public static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event){
        if(event.getPlayer() instanceof ServerPlayer player && ModList.get().isLoaded("sable")
                && CarrierSecurity.protectedBlock(player,event.getPos()))event.setCanceled(true);
    }
    @SubscribeEvent
    public static void onMine(PlayerInteractEvent.LeftClickBlock event){
        if(event.getEntity() instanceof ServerPlayer player && ModList.get().isLoaded("sable")
                && CarrierSecurity.protectedBlock(player,event.getPos())){
            event.setCanceled(true);
            if(player.tickCount%10==0)say(player,"Защита корпуса • используй бортовые системы");
        }
    }
    @SubscribeEvent
    public static void captainDrop(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        var mob=event.getEntity();
        if(!mob.getPersistentData().hasUUID("kuroCaptain"))return;
        var stack=CarrierParts.card.getDefaultInstance();
        var tag=new net.minecraft.nbt.CompoundTag();
        tag.putUUID("serial",mob.getPersistentData().getUUID("kuroCaptain"));
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(tag));
        event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),stack));
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND) return;
        var level=event.getLevel();
        BlockPos pos=event.getPos();
        var block=level.getBlockState(pos).getBlock();
        if(event.getEntity() instanceof ServerPlayer user && PARTS.containsValue(block) && ModList.get().isLoaded("sable")){
            var vessel=CarrierSecurity.carrier(user.serverLevel(),pos);
            if(vessel!=null&&!CarrierSecurity.near(user,vessel,pos)){event.setCanceled(true);return;}
        }
        for(String id:LEGENDS){
            if(block!=PARTS.get(id))continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if(event.getEntity() instanceof ServerPlayer player){
                var data=new net.minecraft.nbt.CompoundTag();
                data.putString("title","Куроганэ • нижняя палуба");
                data.putString("plan",id);
                if(ModList.get().isLoaded("sable"))CarrierTerminal.attachPlan(player,pos,id,data);
                CarrierLink.send(player,data);
            }
            return;
        }
        if(CarrierMachine.storage(block)){
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if(event.getEntity() instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof CarrierMachine m && m.cargo!=null && !player.isSpectator() && m.cargo.stillValid(player))
                player.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,u)->net.minecraft.world.inventory.ChestMenu.threeRows(id,inv,m.cargo),block.getName()));
            return;
        }
        if (block!=PARTS.get("sofa") && block!=PARTS.get("seat") && !CarrierTerminal.accepts(block) && block!=PARTS.get("helm") && block!=PARTS.get("breaker") && block!=PARTS.get("r9")) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        var held=player.getMainHandItem();
        if (level.getBlockEntity(pos) instanceof CarrierMachine core && core.reactor()) {
            if (held.is(ModItems.URANIUM_ROD) && core.rods<4) {
                held.consume(1,player);
                core.rods++;
                core.setChanged();
            } else if (!core.marine && held.is(Items.WATER_BUCKET) && core.water.getSpace()>=1000) {
                core.water.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE);
                if (!player.isCreative()) player.setItemInHand(InteractionHand.MAIN_HAND,Items.BUCKET.getDefaultInstance());
            }
            say(player,(core.intact() ? "R-9" : "Нарушена оболочка R-9")+" • Стержни "+core.rods+
                    " • Заряд "+core.charge+" • Вода "+core.water.getFluidAmount()+" • H₂ "+core.fuel.getFluidAmount());
        } else if (ModList.get().isLoaded("sable")) control(player,pos);
    }

    private static void control(ServerPlayer player,BlockPos pos) {
        if (!(Sable.HELPER.getContaining(player.serverLevel(),pos) instanceof ServerSubLevel ship)) return;
        var data=ship.getUserDataTag();
        if (data==null) return;
        var pilot=data.getCompound("bedlam_raid_ship");
        if (!pilot.getBoolean("kurogane")) return;
        var relative=pos.subtract(ship.getPlot().getCenterBlock());
        if (pilot.getBoolean("mk2")) {
            if(player.level().getBlockState(pos).is(PARTS.get("seat")) || player.level().getBlockState(pos).is(PARTS.get("sofa")))BridgeSeat.sit(player,ship,pos);
            else CarrierTerminal.open(player,ship,pilot,pos);
            return;
        }
        if (pilot.hasUUID("owner") && !pilot.getUUID("owner").equals(player.getUUID())) {
            say(player,"Доступ закрыт. Капитан — "+pilot.getString("captain"));
            return;
        }
        if (relative.equals(Kurogane.BREAKER)) {
            pilot.putLong("unlocked",player.level().getGameTime()+2400);
            say(player,"Защита отключена на 120 секунд. Используйте ключ-карту на мостике.");
            return;
        }
        if (!relative.equals(Kurogane.HELM)) return;
        if (!pilot.hasUUID("owner")) {
            if (pilot.getLong("unlocked")<=player.level().getGameTime()
                    || !player.getMainHandItem().is(ModItems.ARASAKA_KEYCARD)) {
                say(player,"Отключите защиту рядом с реактором и предъявите ключ-карту Арасаки.");
                return;
            }
            pilot.putUUID("owner",player.getUUID());
            pilot.putString("captain",player.getGameProfile().getName());
            pilot.putInt("speed",0);
            pilot.putDouble("altitude",ship.logicalPose().position().y);
            var forward=ship.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,1));
            pilot.putDouble("heading",Math.atan2(forward.x,forward.z));
            ship.setName("Куроганэ • "+pilot.getString("captain"));
            say(player,"Куроганэ захвачен. ПКМ — курс по взгляду, Shift + ПКМ — скорость.");
            return;
        }
        if (player.isShiftKeyDown()) pilot.putInt("speed",(pilot.getInt("speed")+2)%10);
        else {
            pilot.putDouble("heading",Math.toRadians(-player.getYRot()));
            if (Math.abs(player.getXRot())>35) pilot.putDouble("altitude",
                    net.minecraft.util.Mth.clamp(pilot.getDouble("altitude")-Math.signum(player.getXRot())*8,64,290));
        }
        say(player,"Скорость "+pilot.getInt("speed")+" • Высота "+Math.round(pilot.getDouble("altitude")));
    }

    private static void say(ServerPlayer player,String message) {
        player.displayClientMessage(Component.literal(message),true);
    }
}
