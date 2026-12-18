package dev.bedlam.raids;

import dev.bedlam.Bedlam;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="bedlam",bus=EventBusSubscriber.Bus.MOD)
public final class CarrierLink {
    record Panel(CompoundTag data) implements CustomPacketPayload {
        static final Type<Panel> TYPE=new Type<>(Bedlam.id("carrier_panel"));
        public Type<Panel> type(){return TYPE;}
    }
    record Touch(int token,int key) implements CustomPacketPayload {
        static final Type<Touch> TYPE=new Type<>(Bedlam.id("carrier_touch"));
        public Type<Touch> type(){return TYPE;}
    }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("1");
        registrar.playToClient(Panel.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Panel>of(
                (buf,p)->buf.writeNbt(p.data()),buf->new Panel(buf.readNbt())),
                (p,ctx)->ctx.enqueueWork(()->CarrierScreen.show(p.data())));
        registrar.playToServer(Touch.TYPE,StreamCodec.<RegistryFriendlyByteBuf,Touch>of(
                (buf,p)->buf.writeInt(p.token()).writeInt(p.key()),buf->new Touch(buf.readInt(),buf.readInt())),
                (p,ctx)->ctx.enqueueWork(()->{
                    if(ctx.player() instanceof ServerPlayer player && net.neoforged.fml.ModList.get().isLoaded("sable"))
                        CarrierTerminal.touch(player,p.token(),p.key());
                }));
    }
    static void send(ServerPlayer player,CompoundTag data){PacketDistributor.sendToPlayer(player,new Panel(data));}
}

