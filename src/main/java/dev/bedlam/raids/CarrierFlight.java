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
        if (!level.getBlockState(anchor.offset(Kurogane.HELM)).is(PARTS.get("helm"))) speed=0;
        double yaw = Math.atan2(Math.sin(course-heading),Math.cos(course-heading));
        double turn = Mth.clamp(yaw*1.6-spin.y*8,-1,1);
        double lift = (pilot.getDouble("altitude")-pose.position().y)*0.12-vel.y*0.4;
        boolean gyro = level.getBlockState(anchor.offset(4,-5,0)).is(PARTS.get("gyro"))
                || level.getBlockState(anchor.offset(-4,-5,0)).is(PARTS.get("gyro"));
        for (Kurogane.Jet jet:pilot.getBoolean("mk2") ? Kurogane.JETS : Kurogane.LEGACY) {
            if (!(level.getBlockEntity(anchor.offset(jet.pos())) instanceof CarrierMachine machine)
                    || !machine.getBlockState().is(PARTS.get(jet.model()))) continue;
            int x = Integer.signum(jet.pos().getX()), z = Integer.signum(jet.pos().getZ());
            double stabilization = gyro ? x*(-up.x*4-spin.z*2)+z*(-up.z*4+spin.x*2) : 0;
            double power = switch(jet.exhaust()) {
                case NORTH -> (speed-vel.z)*0.55 - x*turn;
                case SOUTH -> (vel.z-speed)*0.55 + x*turn;
                case DOWN -> lift+stabilization;
                case WEST, EAST -> -x*(turn*z-vel.x*0.3);
                default -> 0;
            };
            // Reversible lift jets can counter buoyancy during descent.
            if (pilot.getBoolean("mk2") && pilot.hasUUID("owner")) {
                int bias=pilot.getInt("bias");
                power = Mth.clamp(power,-1,1) * (jet.exhaust()==Direction.DOWN ? 1-Math.max(0,bias)*0.15 : (bias+2)*0.25);
            }
            machine.demand = Mth.clamp(power,jet.exhaust()==Direction.DOWN ? -1 : 0,1);
            // Rotate the exhaust and its reaction impulse by the same angle in ship coordinates.
            double target=jet.exhaust()==Direction.DOWN ? Mth.clamp(vel.x*.06,-.12,.12) : -.14*turn;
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
