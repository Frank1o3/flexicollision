package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** Client pose snapshot used by server-side movement and remote client hitboxes. */
public record PlayerPartPosePayload(UUID playerId, int partMask, float[] values) implements CustomPacketPayload {
    public static final Type<PlayerPartPosePayload> TYPE = new Type<>(FlexiCollision.id("part_pose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPartPosePayload> CODEC = StreamCodec.of(
            PlayerPartPosePayload::encode, PlayerPartPosePayload::decode);

    public PlayerPartPosePayload {
        if (playerId == null || !PlayerPartPoseStore.validPartial(values, partMask)) {
            throw new IllegalArgumentException("Invalid partial player-part pose");
        }
        values = values.clone();
    }

    @Override public float[] values() { return values.clone(); }
    @Override public Type<PlayerPartPosePayload> type() { return TYPE; }

    private static void encode(RegistryFriendlyByteBuf buffer, PlayerPartPosePayload packet) {
        UUIDUtil.STREAM_CODEC.encode(buffer, packet.playerId);
        buffer.writeVarInt(packet.partMask);
        int mask = packet.partMask;
        for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
            if ((mask & (1 << part)) == 0) continue;
            int offset = part * PlayerPartPoseStore.PART_VALUES;
            for (int i = 0; i < PlayerPartPoseStore.PART_VALUES; i++) {
                buffer.writeFloat(packet.values[offset + i]);
            }
        }
    }

    private static PlayerPartPosePayload decode(RegistryFriendlyByteBuf buffer) {
        UUID playerId = UUIDUtil.STREAM_CODEC.decode(buffer);
        int partMask = buffer.readVarInt();
        float[] values = new float[PlayerPartPoseStore.VALUES];
        if (partMask == 0
                || (partMask & ~((1 << PlayerPartPoseStore.PART_COUNT) - 1)) != 0) {
            throw new IllegalArgumentException("Invalid player-part pose mask");
        }
        for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
            if ((partMask & (1 << part)) == 0) continue;
            int offset = part * PlayerPartPoseStore.PART_VALUES;
            for (int i = 0; i < PlayerPartPoseStore.PART_VALUES; i++) {
                values[offset + i] = buffer.readFloat();
            }
        }
        return new PlayerPartPosePayload(playerId, partMask, values);
    }
}
