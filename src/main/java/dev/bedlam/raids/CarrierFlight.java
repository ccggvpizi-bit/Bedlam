package dev.bedlam.raids;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.joml.Vector3d;
import static dev.bedlam.raids.CarrierParts.PARTS;

final class CarrierFlight {
    static void steer(ServerLevel level, ServerSubLevel ship, CompoundTag pilot) {
        BlockPos anchor = ship.getPlot().getCenterBlock();
        var body = RigidBodyHandle.of(ship);
        if (!body.isValid()) return;
        var pose = ship.logicalPose();
        var vel = pose.orientation().transformInverse(new Vector3d(body.getLinearVelocity()));
        var spin = pose.orientation().transformInverse(new Vector3d(body.getAngularVelocity()));
        var up = pose.orientation().transformInverse(new Vector3d(0,1,0));
        var forward = pose.orientation().transform(new Vector3d(0,0,1));
        double heading = Math.atan2(forward.x,forward.z);
        double course = Math.atan2(pilot.getDouble("center_z")-pose.position().z,
                pose.position().x-pilot.getDouble("center_x"));
        double speed = 3;
        if (pilot.hasUUID("owner")) {
            course = pilot.getDouble("heading");
            speed = pilot.getInt("speed");
        }
        var tracker=ship.getMassTracker();
        if(tracker==null||tracker.isInvalid())return;
        double mass=tracker.getMass();
        double drive=pilot.hasUUID("owner")?FlightControl.limit(pilot.getInt("bias"),false)/100.0:1;
        double brake=0,main=0,rollArm=0,pitchArm=0;
        for(var jet:Kurogane.JETS){
            var pos=anchor.offset(jet.pos());
            if(!level.hasChunkAt(pos)||!(level.getBlockEntity(pos) instanceof CarrierMachine motor)
                    ||!motor.getBlockState().is(PARTS.get(jet.model()))||motor.fuel.isEmpty()
                    ||!level.getBlockState(pos.relative(jet.exhaust())).isAir())continue;
            switch(jet.exhaust()){
                case SOUTH -> brake+=4500*drive;
                case NORTH -> main+=9000*drive;
                case DOWN -> {
                    rollArm+=Math.abs(jet.pos().getX());
                    pitchArm+=Math.abs(jet.pos().getZ());
                }
            }
        }
        double lateral=0;
        int mode=pilot.getInt("flight");
        boolean helm=level.getBlockState(anchor.offset(Kurogane.HELM)).is(PARTS.get("helm"));
        if(pilot.hasUUID("owner")&&mode!=0&&helm){
            var order=FlightControl.guide(FlightControl.CARRIER,mode==2,
                    pilot.getDouble("destX")-pose.position().x,pilot.getDouble("destZ")-pose.position().z,
                    heading,Math.hypot(vel.x,vel.z),mass,brake);
            if(mode==1){
                course=order.course();
                if(order.arrived()){
                    pilot.putInt("flight",2);
                    pilot.putDouble("heading",heading);
                }
            }
            speed=order.forward();
            lateral=order.lateral();
        }
        if(!helm)speed=0;
        pilot.putString("warning",!helm?"Нет штурвала":drive==0?"Подай H₂ на тягу":main==0?"Нет тяги":brake==0?"Нет реверса":"");
        double yawRate=spin.y;
        double lift = FlightControl.vertical(pilot.getDouble("altitude")-pose.position().y,body.getLinearVelocity().y());
        int gyros=0;
        for(int side:new int[]{-4,4})if(level.getBlockState(anchor.offset(side,-5,0)).is(PARTS.get("gyro")))gyros++;
        double gain=gyros*.5*switch(pilot.getInt("gyroMode")){case 1->1.35;case 2->.65;default->1;};
        if(level.getGameTime()%20==0){
            int cost=(int)Math.ceil(8*gain);
            boolean on=cost>0 && level.getBlockEntity(anchor.offset(Kurogane.CORE)) instanceof CarrierMachine core
                    && core.active && core.charge>=cost && !pilot.getBoolean("scram");
            if(on && level.getBlockEntity(anchor.offset(Kurogane.CORE)) instanceof CarrierMachine source){
                source.charge-=cost;
                source.setChanged();
            }
            pilot.putBoolean("gyroOn",on);
        }
        if(!pilot.getBoolean("gyroOn"))gain=0;
        double turn=FlightControl.yaw(FlightControl.CARRIER,course,heading,yawRate*(.65+.35*gain),1);
        var inertia=tracker.getInertiaTensor();
        double roll=FlightControl.stabilize(up.x,spin.z,inertia.m22(),rollArm,12000,gain);
        double pitch=FlightControl.stabilize(up.z,-spin.x,inertia.m00(),pitchArm,12000,gain);
        for (Kurogane.Jet jet:pilot.getBoolean("mk2") ? Kurogane.JETS : Kurogane.LEGACY) {
            if (!level.hasChunkAt(anchor.offset(jet.pos())) || !(level.getBlockEntity(anchor.offset(jet.pos())) instanceof CarrierMachine machine)
                    || !machine.getBlockState().is(PARTS.get(jet.model()))) continue;
            int x = Integer.signum(jet.pos().getX()), z = Integer.signum(jet.pos().getZ());
            double stabilization = x*roll+z*pitch;
            double power = switch(jet.exhaust()) {
                case NORTH -> FlightControl.throttle(speed-vel.z,mass,main) - x*turn;
                case SOUTH -> FlightControl.throttle(vel.z-speed,mass,brake) + x*turn;
                case DOWN -> FlightControl.mixLift(lift,stabilization);
                case WEST, EAST -> -x*(turn*z+(lateral-vel.x)*0.3);
                default -> 0;
            };
            // Reversible lift jets can counter buoyancy during descent.
            if (pilot.getBoolean("mk2") && pilot.hasUUID("owner")) {
                int bias=pilot.getInt("bias");
                power = Mth.clamp(power,-1,1) * (jet.exhaust()==Direction.DOWN ? FlightControl.liftCommand(bias)/100.0 : drive);
            }
            double requested=Mth.clamp(power,jet.exhaust()==Direction.DOWN ? -1 : 0,1);
            machine.demand+=Math.clamp(requested-machine.demand,-.07,.07);
            // Rotate the exhaust and its reaction impulse by the same angle in ship coordinates.
            double target=jet.exhaust()==Direction.DOWN ? Mth.clamp(vel.x*.06*Math.signum(machine.demand),-.12,.12) : -.14*turn;
            machine.vector+=(float)((target-machine.vector)*.18);
            machine.orderUntil = level.getGameTime()+3;
        }
    }

    static void fire(ServerLevel level, CarrierMachine engine) {
        BlockPos pos = engine.getBlockPos();
        double power = engine.orderUntil >= level.getGameTime() ? engine.demand : level.getBestNeighborSignal(pos)/15.0;
        engine.burn=0;
        if (power==0 || engine.fuel.isEmpty()) return;
        if (!(Sable.HELPER.getContaining(level,pos) instanceof ServerSubLevel ship)) return;
        var body = RigidBodyHandle.of(ship);
        if (!body.isValid()) return;
        Direction exhaust = engine.getBlockState().getValue(BlockStateProperties.FACING);
        if (!level.getBlockState(pos.relative(exhaust)).isAir()) return;
        if (level.getGameTime()%5==0) engine.fuel.drain((int)Math.ceil(2*Math.abs(power)), IFluidHandler.FluidAction.EXECUTE);
        double thrust = engine.getBlockState().is(PARTS.get("h900")) ? 9000 :
                engine.getBlockState().is(PARTS.get("vt60")) ? 12000 : 4500;
        Vector3d point = new Vector3d(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5);
        Vector3d impulse = new Vector3d(exhaust.getStepX(),exhaust.getStepY(),exhaust.getStepZ())
                .mul(-thrust*power/20.0);
        engine.burn=(float)Math.abs(power);
        if(exhaust==Direction.DOWN)impulse.rotateZ(engine.vector);
        else impulse.rotateY(engine.vector);
        body.applyImpulseAtPoint(point,impulse);
    }
}
