package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ColliderConfigPayload(int protocolVersion, boolean enabled, float rootScale, boolean deformable) implements CustomPacketPayload {
    public static final int PROTOCOL_VERSION = 1;
    public static final Type<ColliderConfigPayload> TYPE = new Type<>(FlexiCollision.id("collider_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ColliderConfigPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ColliderConfigPayload::protocolVersion,
            ByteBufCodecs.BOOL, ColliderConfigPayload::enabled,
            ByteBufCodecs.FLOAT, ColliderConfigPayload::rootScale,
            ByteBufCodecs.BOOL, ColliderConfigPayload::deformable,
            ColliderConfigPayload::new);

    @Override public Type<ColliderConfigPayload> type() { return TYPE; }
}
