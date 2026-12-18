package dev.bedlam.raids;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class CarrierMachine extends BlockEntity {
    final FluidTank water = tank(512000, Fluids.WATER);
    final FluidTank fuel = tank(8000, CarrierParts.hydrogen);
    boolean marine;
    int bias;
    int hoseLength;
    void hose(int blocks){
        if(hoseLength==blocks)return;
        hoseLength=blocks;
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    int rods;
    int charge;
    double demand;
    long orderUntil;

    net.minecraft.world.item.ItemStack sample=net.minecraft.world.item.ItemStack.EMPTY;
    static boolean storage(net.minecraft.world.level.block.Block b){
        return java.util.List.of("gunwall","prosthesis","cooler","toolbox","stove","cross","emergency","stores","cargo").stream().anyMatch(id->PARTS.get(id)==b);
    }
    private boolean display(){
        return getBlockState().is(PARTS.get("gunwall"))||getBlockState().is(PARTS.get("prosthesis"));
    }
    final net.minecraft.world.SimpleContainer cargo;
    CarrierMachine(BlockPos pos, BlockState state) {
        super(CarrierParts.machines, pos, state);
        cargo=storage(state.getBlock()) ? new net.minecraft.world.SimpleContainer(27){
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player user){
                return level!=null && level.getBlockEntity(worldPosition)==CarrierMachine.this
                    && (user.canInteractWithBlock(worldPosition,4) ||
                        ModList.get().isLoaded("sable") && CarrierMachine.this.inRange(user));
            }
        }:null;
        if(cargo!=null)cargo.addListener(c->{
            setChanged();
            if(level!=null&&!level.isClientSide&&display())
                level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        });
    }

    private boolean inRange(net.minecraft.world.entity.player.Player user){
        if(level!=user.level())return false;
        var ship=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,worldPosition);
        return ship!=null && user.distanceToSqr(ship.logicalPose().transformPosition(
                net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)))<49;
    }

    private FluidTank tank(int capacity, net.minecraft.world.level.material.Fluid fluid) {
        return new FluidTank(capacity, stack -> stack.getFluid() == fluid) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
    }

    float aim, elevation;
    float vector,burn;
    private int lastAngle,lastBurn;
    private void updateJet(){
        int angle=Math.round(vector*100), power=Math.round(burn*20);
        if(angle==lastAngle && power==lastBurn)return;
        lastAngle=angle;
        lastBurn=power;
        active=power>0;
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    long shot;
    boolean active;
    boolean turret(){return getBlockState().is(PARTS.get("turret"));}

    void sync(boolean on){
        if(active==on && !turret())return;
        active=on;
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup){
        var t=new CompoundTag();
        if(cargo!=null&&display())for(int i=0;i<cargo.getContainerSize();i++){
            var stack=cargo.getItem(i);
            if(!stack.isEmpty()){t.put("sample",stack.save(lookup));break;}
        }
        t.putBoolean("running",active);t.putInt("hose",hoseLength);
        t.putFloat("vector",vector);t.putFloat("burn",burn);
        t.putFloat("aim",aim);t.putFloat("pitch",elevation);t.putLong("shot",shot);
        return t;
    }
    @Override public void onDataPacket(net.minecraft.network.Connection conn,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,HolderLookup.Provider lookup){
        handleUpdateTag(packet.getTag(),lookup);
    }
    @Override public void handleUpdateTag(CompoundTag t,HolderLookup.Provider lookup){
        if(cargo!=null){
            sample=net.minecraft.world.item.ItemStack.parseOptional(lookup,t.getCompound("sample"));
            return;
        }
        active=t.getBoolean("running");hoseLength=t.getInt("hose");
        vector=t.getFloat("vector");burn=t.getFloat("burn");
        aim=t.getFloat("aim"); elevation=t.getFloat("pitch"); shot=t.getLong("shot");
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    boolean reactor() { return getBlockState().is(PARTS.get("r9")); }

    void tick() {
        if(cargo!=null)return;
        if (!(level instanceof ServerLevel server)) return;
        if (reactor()) {
            if (server.getGameTime() % 10 == 0) {
                boolean ready=intact();
                if(ready)generate();
                sync(ready && (charge>0||rods>0) && !water.isEmpty());
            }
        } else if (!turret() && ModList.get().isLoaded("sable")) {
            CarrierFlight.fire(server, this);
            if(server.getGameTime()%5==0)updateJet();
        }
    }

    boolean intact() {
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
            if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != 2) continue;
            if (x == 0 && y == 0 && z == 2) continue;
            if (x == 0 && z == 0 && y == -2) continue;
            if (!level.getBlockState(worldPosition.offset(x,y,z)).is(PARTS.get("shield"))) return false;
        }
        return true;
    }

    private void generate() {
        int amount = Math.min(120, Math.min(water.getFluidAmount(), fuel.getSpace()));
        if (amount > 0 && (charge > 0 || rods > 0)) {
            if (charge == 0) { rods--; charge = 64000; }
            amount = Math.min(amount, charge);
            water.drain(amount, EXECUTE);
            fuel.fill(new FluidStack(CarrierParts.hydrogen, amount), EXECUTE);
            charge -= amount;
            setChanged();
        }
        if (fuel.isEmpty()) return;
        // A bounded manifold distributes fuel only across intact connected pipes.
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var engines = new ArrayList<CarrierMachine>();
        queue.add(worldPosition.below());
        while (!queue.isEmpty() && seen.size() < 4096) {
            BlockPos pos = queue.removeFirst();
            if (!seen.add(pos) || !level.hasChunkAt(pos)) continue;
            if (level.getBlockState(pos).is(PARTS.get("pipe"))) {
                for (Direction side : Direction.values()) queue.add(pos.relative(side));
            } else if (level.getBlockEntity(pos) instanceof CarrierMachine machine && !machine.reactor() && !machine.turret() && machine.cargo==null
                    && machine.fuel.getFluidAmount() < 300) engines.add(machine);
        }
        if (engines.isEmpty()) return;
        int share = Math.min(40, fuel.getFluidAmount() / engines.size());
        for (CarrierMachine machine : engines) {
            int allocation=share;
            if(marine)allocation=machine.getBlockState().is(PARTS.get("vt60"))
                    ? share*(4-Math.max(0,bias))/4 : share*(bias+2)/4;
            if (allocation>0) fuel.drain(machine.fuel.fill(new FluidStack(CarrierParts.hydrogen, allocation), EXECUTE), EXECUTE);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if(cargo!=null){tag.put("stores",cargo.createTag(lookup));return;}
        tag.put("water", water.writeToNBT(lookup, new CompoundTag()));
        tag.put("fuel", fuel.writeToNBT(lookup, new CompoundTag()));
        tag.putBoolean("marine", marine);
        tag.putInt("rods", rods);
        tag.putInt("charge", charge);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        if(cargo!=null){cargo.fromTag(tag.getList("stores",10),lookup);return;}
        water.readFromNBT(lookup, tag.getCompound("water"));
        fuel.readFromNBT(lookup, tag.getCompound("fuel"));
        marine = tag.getBoolean("marine");
        rods = tag.getInt("rods");
        charge = tag.getInt("charge");
    }
}
