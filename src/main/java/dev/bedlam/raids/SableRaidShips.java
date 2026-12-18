package dev.bedlam.raids;

import dev.bedlam.Bedlam;
import dev.bedlam.registry.ModEntities;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.neoforged.fml.ModList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class SableRaidShips {
    private static final String SHIP_DATA = "bedlam_raid_ship";
    private static final double PATROL_RADIUS = 42.0;
    private static final int BLOCK_UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<RaidShipType, Map<BlockPos, BlockState>> HULLS =
            new java.util.EnumMap<>(RaidShipType.class);

    static Map<BlockPos,BlockState> blueprint(){
        return HULLS.computeIfAbsent(RaidShipType.ARASAKA,RaidShipHull::build);
    }

    static boolean hasAero() {
        return ModList.get().isLoaded("aeronautics") && ModList.get().isLoaded("create");
    }

    private SableRaidShips() {}

    static boolean isOnShip(ServerLevel level, ServerPlayer player) {
        return Sable.HELPER.getContaining(level, player.blockPosition()) != null;
    }

    static boolean hullChunksLoaded(ServerLevel level, int x, int z, RaidShipType type) {
        int y = level.getMinBuildHeight();
        return level.hasChunksAt(new BlockPos(x - type.beam - 2, y, z - type.lengthRadius),
                new BlockPos(x + type.beam + 2, y, z + type.lengthRadius));
    }

    static boolean launch(ServerLevel level, BlockPos origin, RaidShipType type) {
        // New structure types must opt into assembly explicitly.
        if (type != RaidShipType.ARASAKA && type != RaidShipType.COURIER && type != RaidShipType.PIRATE) return false;
        if (!hasAero() || SubLevelContainer.getContainer(level) == null || !hullChunksLoaded(level, origin.getX(), origin.getZ(), type)
                || Sable.HELPER.getContaining(level, origin) != null) return false;

        BlockPos min = origin.offset(-type.beam - 2, -9, -type.lengthRadius);
        BlockPos max = origin.offset(type.beam + 2, 14, type.lengthRadius);
        if (!level.isInWorldBounds(min) || !level.isInWorldBounds(max)
                || !level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)
                || !level.getEntities(null, AABB.encapsulatingFullBlocks(min, max)).isEmpty()) return false;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!level.getBlockState(pos).isAir()) return false;
        }

        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        ServerSubLevel ship;
        try {
            for (var entry : HULLS.computeIfAbsent(type, RaidShipHull::build).entrySet()) {
                BlockPos pos = origin.offset(entry.getKey());
                if (level.setBlock(pos, entry.getValue(), BLOCK_UPDATE)) placed.put(pos, entry.getValue());
                else throw new IllegalStateException("Could not place ship block at " + pos);
            }
            if(type!=RaidShipType.ARASAKA && level.getBlockEntity(origin.offset(RaidShipHull.CARGO)) instanceof ChestBlockEntity chest){
                chest.setLootTable(type.cargo, level.random.nextLong());
            }
            ship = SubLevelAssemblyHelper.assembleBlocks(level, origin, placed.keySet(), new BoundingBox3i(min, max));
        } catch (RuntimeException exception) {
            // Assembly owns any blocks already moved into a plot. Only remove matching blocks at the launch site.
            placed.forEach((pos, state) -> {
                if (level.getBlockState(pos).equals(state)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), BLOCK_UPDATE);
            });
            Bedlam.LOGGER.error("Could not assemble {} at {}", type.title, origin, exception);
            return false;
        }

        CompoundTag flight = new CompoundTag();
        flight.putString("type", type.name());
        flight.putBoolean("aero", true);
        if (type == RaidShipType.ARASAKA) {
            flight.putBoolean("kurogane", true);
            flight.putBoolean("mk2",true);
            flight.putBoolean("bulkheads",true);
            flight.putBoolean("outpost",true);
            flight.putBoolean("living",true);
            CarrierLogistics.supply(level,ship.getPlot().getCenterBlock(),flight);
            if (level.getBlockEntity(ship.getPlot().getCenterBlock().offset(Kurogane.HOLD)) instanceof CarrierMachine storage) {
                    var chest=storage.cargo;
                    chest.setItem(0, net.minecraft.world.item.Items.IRON_INGOT.getDefaultInstance().copyWithCount(32));
                    chest.setItem(1, dev.bedlam.item.ModItems.URANIUM_ROD.getDefaultInstance());
                    chest.setItem(2, dev.bedlam.item.ModItems.ARASAKA_CORE_SHARD.getDefaultInstance());
            }
            flight.putUUID("serial",java.util.UUID.randomUUID());
            if (level.getBlockEntity(ship.getPlot().getCenterBlock().offset(Kurogane.CORE)) instanceof CarrierMachine core) {
                core.marine=true;
                core.rods = 4;
                core.water.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,512000),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                core.setChanged();
            }
        }
        flight.putDouble("center_x", origin.getX() + 0.5 - PATROL_RADIUS);
        flight.putDouble("center_z", origin.getZ() + 0.5);
        flight.putDouble("altitude", ship.logicalPose().position().y());
        flight.putLong("launched", level.getGameTime());
        CompoundTag data = ship.getUserDataTag();
        if (data == null) data = new CompoundTag();
        data.put(SHIP_DATA, flight);
        ship.setUserDataTag(data);
        ship.setName(type.title);
        populate(level, ship.getPlot().getCenterBlock(), type,flight);
        if(type==RaidShipType.ARASAKA) {
            var captain=ModEntities.ANDROID.spawn(level,ship.getPlot().getCenterBlock().offset(10,7,-11),MobSpawnType.STRUCTURE);
            if(captain!=null){
                captain.setPersistenceRequired();
                if((Mob)captain instanceof dev.bedlam.entity.AndroidEntity android)
                    android.setVariant(dev.bedlam.entity.AndroidEntity.VARIANT_MONOWIRE);
                captain.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(160);
                captain.setHealth(160);
                captain.setCustomName(net.minecraft.network.chat.Component.literal("Капитан • Куроганэ"));
                captain.getPersistentData().putUUID("kuroCaptain",flight.getUUID("serial"));
                captain.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.Items.NETHERITE_HELMET.getDefaultInstance());
                captain.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD,0);
            }
        }
        return true;
    }

    private static void populate(ServerLevel level, BlockPos plotAnchor, RaidShipType type, CompoundTag flight) {
        EntityType<? extends Mob> crew = switch (type) {
            case PIRATE -> EntityType.PILLAGER;
            case COURIER -> ModEntities.ENDER_COURIER;
            case ARASAKA -> ModEntities.ANDROID;
        };
        if (type == RaidShipType.ARASAKA) {
            for (int side : new int[]{-1, 1}) for (int z : new int[]{-22, -6, 14}) {
                crew.spawn(level, plotAnchor.offset(side * 4, 1, z), MobSpawnType.STRUCTURE);
                if(crew.spawn(level,plotAnchor.offset(side*5,-5,z),MobSpawnType.STRUCTURE) instanceof dev.bedlam.entity.AndroidEntity android){
                    android.setVariant(z==-6?android.VARIANT_MEDIC:z==14?android.VARIANT_RIOT:android.VARIANT_MANTIS);
                    android.setPersistenceRequired();
                    flight.putUUID("guard"+side+"_"+z,android.getUUID());
                }
            }
            return;
        }
        for (int z : new int[]{-6, -8}) {
            BlockPos seat = plotAnchor.offset(1, 1, z);
            crew.spawn(level, seat, MobSpawnType.STRUCTURE);
        }
    }

    static void tickFlight(ServerLevel level) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        for (ServerSubLevel ship : container.getAllSubLevels()) {
            CompoundTag data = ship.getUserDataTag();
            if (ship.isRemoved() || ship.getSplitFromPose() != null
                    || data == null || !data.contains(SHIP_DATA, CompoundTag.TAG_COMPOUND)) continue;
            CompoundTag pilot = data.getCompound(SHIP_DATA);
            RaidShipType type = switch (pilot.getString("type")) {
                case "PIRATE" -> RaidShipType.PIRATE;
                case "COURIER" -> RaidShipType.COURIER;
                case "ARASAKA" -> RaidShipType.ARASAKA;
                default -> null;
            };
            if (type != null) fly(level, ship, pilot, type);
        }
    }

    private static void fly(ServerLevel level, ServerSubLevel ship, CompoundTag pilot, RaidShipType type) {
        if (pilot.getBoolean("kurogane")) {
            if(pilot.getBoolean("mk2")) CarrierSystems.tick(level,ship,pilot);
            CarrierFlight.steer(level,ship,pilot);
            return;
        }
        if (pilot.getBoolean("aero")) {
            if (hasAero() && level.getGameTime() % 5 == 0) AeroDrive.steer(level, ship, pilot, type);
            return;
        }
        // Only pre-1.35 hulls lack physical engines.
        if (!level.getBlockState(ship.getPlot().getCenterBlock().offset(RaidShipHull.ENGINE)).is(type.engine())) return;
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (!body.isValid()) return;

        var pose = ship.logicalPose();
        var pos = pose.position();
        double seconds = (level.getGameTime() - pilot.getLong("launched")) / 20.0;
        double dx = pos.x() - pilot.getDouble("center_x");
        double dz = pos.z() - pilot.getDouble("center_z");
        double radius = Math.max(1.0, Math.hypot(dx, dz));
        double correction = Mth.clamp((radius - PATROL_RADIUS) * 0.12, -1.5, 1.5);
        double speed = type.cruiseSpeed(seconds);
        double desiredX = (-dz * speed - dx * correction) / radius;
        double desiredZ = (dx * speed - dz * correction) / radius;
        double altitude = pilot.getDouble("altitude") + type.altitudeOffset(seconds);
        BlockPos ahead = BlockPos.containing(pos.x() + desiredX * 5.0, pos.y(), pos.z() + desiredZ * 5.0);
        if (!level.getWorldBorder().isWithinBounds(ahead) || !level.hasChunkAt(ahead)) {
            desiredX = 0.0;
            desiredZ = 0.0;
        } else {
            double terrain = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ahead.getX(), ahead.getZ());
            altitude = Math.min(level.getMaxBuildHeight() - 15.0, Math.max(altitude, terrain + 18.0));
        }
        double desiredY = Mth.clamp((altitude - pos.y()) * 1.1, -3.0, 3.0);

        var velocity = body.getLinearVelocity();
        Vector3d linear = new Vector3d(
                Mth.clamp((desiredX - velocity.x()) * 0.16, -0.35, 0.35),
                Mth.clamp((desiredY - velocity.y()) * 0.22, -0.45, 0.65),
                Mth.clamp((desiredZ - velocity.z()) * 0.16, -0.35, 0.35))
                .fma(-0.05, DimensionPhysicsData.getGravity(level, pos));

        double yaw = Math.atan2(-dz, dx);
        Quaterniond error = new Quaterniond().rotationY(yaw).mul(new Quaterniond(pose.orientation()).conjugate());
        double sign = error.w < 0.0 ? -1.0 : 1.0;
        var spin = body.getAngularVelocity();
        Vector3d angular = new Vector3d(error.x, error.y, error.z).mul(1.1 * sign)
                .sub(spin.x() * 0.28, spin.y() * 0.28, spin.z() * 0.28);
        if (angular.lengthSquared() > 0.12) angular.normalize(0.35);
        body.addLinearAndAngularVelocity(linear, angular);
    }
}
