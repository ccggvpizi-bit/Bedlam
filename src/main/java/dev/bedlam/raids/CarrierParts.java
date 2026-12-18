package dev.bedlam.raids;

import dev.bedlam.Bedlam;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "bedlam", bus = EventBusSubscriber.Bus.MOD)
public final class CarrierParts {
    static final Map<String, Block> PARTS = new LinkedHashMap<>();
    static BlockEntityType<CarrierMachine> machines;
    static Item card;
    static FluidType gas;
    static BaseFlowingFluid hydrogen, flowing;

    @SubscribeEvent
    public static void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(Interceptor.TYPE,net.minecraft.world.entity.Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,32).build());
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE,Bedlam.id("bridge_seat"),()->BridgeSeat.TYPE=
                net.minecraft.world.entity.EntityType.Builder.of(BridgeSeat::new,net.minecraft.world.entity.MobCategory.MISC)
                    .sized(.3f,.2f).noSave().noSummon().clientTrackingRange(8).updateInterval(1).build("bedlam:bridge_seat"));
        event.register(Registries.ENTITY_TYPE,Bedlam.id("interceptor"),()->Interceptor.TYPE=
                net.minecraft.world.entity.EntityType.Builder.of(Interceptor::new,net.minecraft.world.entity.MobCategory.MISC)
                    .sized(2.2f,1f).clientTrackingRange(10).updateInterval(2).build("bedlam:interceptor"));
        event.register(NeoForgeRegistries.Keys.FLUID_TYPES, Bedlam.id("hydrogen"),
                () -> gas = new FluidType(FluidType.Properties.create().density(71).viscosity(13)) {});
        event.register(Registries.FLUID, helper -> {
            var properties = new BaseFlowingFluid.Properties(() -> gas, () -> hydrogen, () -> flowing);
            helper.register(Bedlam.id("hydrogen"), hydrogen = new BaseFlowingFluid.Source(properties));
            helper.register(Bedlam.id("flowing_hydrogen"), flowing = new BaseFlowingFluid.Flowing(properties));
        });
        event.register(Registries.BLOCK, helper -> {
            for (String name : new String[]{"repair_sign","security_sign","bridge_sign","override","shutter","arms","bio","food","shop","radio","farm","mess","rest","gym","air","sos","link","grow","service","issue","gunwall","prosthesis","greens","cooler","table","stove","berth","sofa","target","hoist","rail","hatch","cross","toolbox","aerial","screen","emergency","stores","steps","cargo","med","data","core","bay","ops","fuel","bunk","map","trim","turret_head","rim","plasma","lamp","bed","locker","console","rack","tank","seat","engineering","pump","server","repair","turret","interceptor","armor","deck","stripe","vent","beacon","window","pipe","shield",
                    "r9","helm","breaker","h900","vt60","m12","rev30","gyro"}) {
                var props = BlockBehaviour.Properties.of().strength(name.equals("armor")?18F:7F, 12F).sound(SoundType.METAL);
                if (java.util.Set.of("repair_sign","security_sign","bridge_sign","arms","bio","food","shop","radio","farm","mess","rest","gym","air","sos","greens","screen","med","data","core","bay","ops","fuel","bunk","map","trim","lamp","plasma","r9","beacon").contains(name)) props.lightLevel(state -> 15);
                if(name.endsWith("_sign")||name.equals("override"))props.lightLevel(state->10);
                if (java.util.Set.of("console","engineering","server","pump","repair","helm","bed","rack").contains(name)) props.lightLevel(state -> 7);
                if (!java.util.Set.of("armor","stripe","deck","vent","rim","plasma","beacon").contains(name)) props.noOcclusion();
                if (name.equals("interceptor") || name.equals("seat") || name.equals("sofa")) props.noCollission();
                Block block = switch (name) {
                    case "steps" -> new StairBlock(Blocks.IRON_BLOCK.defaultBlockState(),props){};
                    case "shutter" -> new Shutter(props);
                    case "repair_sign","security_sign","bridge_sign","override","arms","bio","food","shop","radio","farm","mess","rest","gym","air","sos","med","data","core","bay","ops","fuel","bunk","link","grow","service","issue","console","seat","engineering","pump","helm","repair","server","breaker" -> new Station(props);
                    case "gunwall","prosthesis","cooler","toolbox","stove","cross","emergency","stores","cargo","h900","vt60","m12","rev30","r9","turret" -> new MachineBlock(props);
                    default -> new Block(props);
                };
                PARTS.put(name, block);
                helper.register(Bedlam.id("kuro_" + name), block);
            }
        });
        event.register(Registries.ITEM, helper -> {
            helper.register(Bedlam.id("captain_card"),card=new Item(new Item.Properties().stacksTo(1)));
            PARTS.forEach((name, block) -> helper.register(Bedlam.id("kuro_" + name), new BlockItem(block, new Item.Properties())));
            for (String name : new String[]{"h900","vt60","m12","rev30"})
                helper.register(Bedlam.id("unfinished_" + name), new Item(new Item.Properties().stacksTo(1)));
        });
        event.register(Registries.BLOCK_ENTITY_TYPE, Bedlam.id("kuro_machine"), () -> machines =
                BlockEntityType.Builder.of(CarrierMachine::new, PARTS.values().stream()
                        .filter(MachineBlock.class::isInstance).toArray(Block[]::new)).build(null));
    }

    @SubscribeEvent
    public static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, machines, (machine, side) ->
                machine.cargo!=null||machine.turret()?null:machine.reactor() && side != net.minecraft.core.Direction.DOWN ? (machine.marine ? null : machine.water) : machine.fuel);
    }

    static final class Shutter extends Block {
        Shutter(BlockBehaviour.Properties props){
            super(props.dynamicShape());
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN,true));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.OPEN);
        }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
                net.minecraft.world.level.BlockGetter l,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext ctx){
            return state.getValue(BlockStateProperties.OPEN)?net.minecraft.world.phys.shapes.Shapes.empty():Block.box(6,0,0,10,16,16);
        }
    }

    static final class Station extends Block {
        Station(BlockBehaviour.Properties p){
            super(p);
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.SOUTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
                net.minecraft.world.level.BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext ctx){
            if(CarrierControls.LEGENDS.stream().noneMatch(n->PARTS.get(n)==this))
                return super.getShape(state,level,pos,ctx);
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==net.minecraft.core.Direction.Axis.X
                    ? Block.box(5.8,2,0,10.2,16,16):Block.box(0,2,5.8,16,16,10.2);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,c.getHorizontalDirection().getOpposite());
        }
    }

    static final class MachineBlock extends Block implements EntityBlock {
        MachineBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(BlockStateProperties.FACING, context.getClickedFace());
        }

        @Override
        protected void onRemove(BlockState state,net.minecraft.world.level.Level level,BlockPos pos,BlockState next,boolean moving){
            if(!state.is(next.getBlock()) && !moving && !level.isClientSide && level.getBlockEntity(pos) instanceof CarrierMachine m && m.cargo!=null)
                net.minecraft.world.Containers.dropContents(level,pos,m.cargo);
            super.onRemove(state,level,pos,next,moving);
        }
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CarrierMachine(pos, state);
        }

        @Override
        public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
                net.minecraft.world.level.Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide || type != machines ? null :
                    (world, pos, block, entity) -> ((CarrierMachine) entity).tick();
        }
    }
}
