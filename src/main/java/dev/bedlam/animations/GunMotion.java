package dev.bedlam.animations;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GunMotion(int entityId, int recoil, int reloadLeft, int reloadTotal)
        implements CustomPacketPayload {
    public static final Type<GunMotion> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("bedlam", "gun_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GunMotion> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GunMotion::entityId,
            ByteBufCodecs.VAR_INT, GunMotion::recoil,
            ByteBufCodecs.VAR_INT, GunMotion::reloadLeft,
            ByteBufCodecs.VAR_INT, GunMotion::reloadTotal,
            GunMotion::new);

    @Override
    public Type<GunMotion> type() {
        return TYPE;
    }
}
