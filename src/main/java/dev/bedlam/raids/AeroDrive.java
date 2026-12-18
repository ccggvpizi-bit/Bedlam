package dev.bedlam.raids;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector3d;

final class AeroDrive {
    private AeroDrive() {}

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    private static int[] stations(RaidShipType type) {
        return switch (type) {
            case PIRATE -> new int[]{-3, 3};
            case COURIER -> new int[]{-5, -2, 2, 5};
            case ARASAKA -> new int[]{-8, -5, -2, 2, 5, 8};
        };
    }

    static void install(Map<BlockPos, BlockState> blocks, RaidShipType type) {
        BlockState lift = block("aeronautics:levitite");
        BlockState motor = block("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.NORTH);
        BlockState prop = block("aeronautics:andesite_propeller").setValue(BlockStateProperties.FACING, Direction.NORTH);
        // Keep the buoyancy chambers inside the hull, below the walking surface.
        for (BlockPos pos : java.util.List.copyOf(blocks.keySet())) {
            if (pos.getY() != 0) continue;
            blocks.put(pos.below(), lift);
            if (blocks.containsKey(pos.below(2)) && !pos.below(2).equals(RaidShipHull.ENGINE)) {
                blocks.put(pos.below(2), lift);
            }
        }
        int stern = 1 - type.lengthRadius;
        for (int x : stations(type)) {
            for (int z = stern + 1; z <= -5; z++) {
                blocks.put(new BlockPos(x, -1, z), lift);
                blocks.put(new BlockPos(x, 0, z), type.frame.defaultBlockState());
            }
            blocks.put(new BlockPos(x, -1, stern), motor);
            blocks.put(new BlockPos(x, -1, stern - 1), prop);
        }
    }

    static void steer(ServerLevel level, ServerSubLevel ship, CompoundTag pilot, RaidShipType type) {
        BlockPos anchor = ship.getPlot().getCenterBlock();
        boolean running = level.getBlockState(anchor.offset(RaidShipHull.ENGINE)).is(type.engine());
        var pose = ship.logicalPose();
        var body = RigidBodyHandle.of(ship);
        if (!body.isValid()) return;

        double dx = pose.position().x - pilot.getDouble("center_x");
        double dz = pose.position().z - pilot.getDouble("center_z");
        double radius = Math.max(1.0, Math.hypot(dx, dz));
        double correction = Mth.clamp((radius - 42.0) / 22.0, -1.0, 1.0);
        double course = Math.atan2(-dz - correction * dx, dx - correction * dz);
        Vector3d forward = pose.orientation().transform(new Vector3d(0, 0, 1));
        double error = course - Math.atan2(forward.x, forward.z);
        error = Math.atan2(Math.sin(error), Math.cos(error));
        double seconds = (level.getGameTime() - pilot.getLong("launched")) / 20.0;
        double speed = body.getLinearVelocity().dot(forward);
        double target = type.cruiseSpeed(seconds);
        double throttle = Mth.clamp(24 * target + 40 * (target - speed), -120, 210);
        double turn = Mth.clamp(error * 120 - body.getAngularVelocity().y() * 200, -135, 135);
        BlockPos ahead = BlockPos.containing(pose.position().x + forward.x * 32, pose.position().y,
                pose.position().z + forward.z * 32);
        if (!level.hasChunkAt(ahead) || !level.getWorldBorder().isWithinBounds(ahead)) throttle = 0;
        for (int x : stations(type)) {
            BlockPos motorPos = anchor.offset(x, -1, 1 - type.lengthRadius);
            if (level.getBlockEntity(motorPos) instanceof CreativeMotorBlockEntity motor && motor.generatedSpeed != null) {
                int rpm = running ? (int) Math.round(Mth.clamp(throttle - Math.signum(x) * turn, -256, 256)) : 0;
                if (motor.generatedSpeed.getValue() != rpm) motor.generatedSpeed.setValue(rpm);
            }
        }
    }
}
