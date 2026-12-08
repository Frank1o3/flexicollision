package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** Animated optional-integration boxes sent from the owning client to the server. */
public record SupplementalColliderPayload(UUID playerId, float[] boxes) implements CustomPacketPayload {
    public static final Type<SupplementalColliderPayload> TYPE = new Type<>(FlexiCollision.id("supplemental_colliders"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SupplementalColliderPayload> CODEC = StreamCodec.of(
            SupplementalColliderPayload::encode, SupplementalColliderPayload::decode);

    public SupplementalColliderPayload {
        if (playerId == null || !SupplementalColliderStore.valid(boxes)) {
            throw new IllegalArgumentException("Invalid supplemental collider payload");
        }
        boxes = boxes.clone();
    }

    @Override public float[] boxes() { return boxes.clone(); }
    @Override public Type<SupplementalColliderPayload> type() { return TYPE; }

    private static void encode(RegistryFriendlyByteBuf buffer, SupplementalColliderPayload payload) {
        UUIDUtil.STREAM_CODEC.encode(buffer, payload.playerId);
        buffer.writeVarInt(payload.boxes.length);
        for (float value : payload.boxes) buffer.writeFloat(value);
    }

    private static SupplementalColliderPayload decode(RegistryFriendlyByteBuf buffer) {
        UUID playerId = UUIDUtil.STREAM_CODEC.decode(buffer);
        int count = buffer.readVarInt();
        if (count < 0 || count > SupplementalColliderStore.MAX_BOXES * SupplementalColliderStore.COMPONENTS_PER_BOX
                || (count != 0 && count != SupplementalColliderStore.BODY_BOX_COUNT * SupplementalColliderStore.COMPONENTS_PER_BOX
                && count != SupplementalColliderStore.MAX_BOXES * SupplementalColliderStore.COMPONENTS_PER_BOX)) {
            throw new IllegalArgumentException("Invalid supplemental collider count: " + count);
        }
        float[] boxes = new float[count];
        for (int i = 0; i < count; i++) boxes[i] = buffer.readFloat();
        return new SupplementalColliderPayload(playerId, boxes);
    }
}
