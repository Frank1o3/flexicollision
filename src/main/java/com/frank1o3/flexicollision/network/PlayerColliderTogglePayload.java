package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** Server-owned per-player switch for the custom movement and hit-test path. */
public record PlayerColliderTogglePayload(UUID playerId, boolean enabled) implements CustomPacketPayload {
    public static final Type<PlayerColliderTogglePayload> TYPE =
            new Type<>(FlexiCollision.id("player_collider_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerColliderTogglePayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, PlayerColliderTogglePayload::playerId,
            net.minecraft.network.codec.ByteBufCodecs.BOOL, PlayerColliderTogglePayload::enabled,
            PlayerColliderTogglePayload::new);

    @Override public Type<PlayerColliderTogglePayload> type() { return TYPE; }
}
