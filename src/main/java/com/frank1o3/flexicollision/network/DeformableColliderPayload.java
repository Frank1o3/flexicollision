package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** Two animated player-relative convex meshes, one for each side. */
public record DeformableColliderPayload(UUID playerId, float[] left, float[] right) implements CustomPacketPayload {
    public static final Type<DeformableColliderPayload> TYPE = new Type<>(FlexiCollision.id("deformable_colliders"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeformableColliderPayload> CODEC = StreamCodec.of(
            DeformableColliderPayload::encode, DeformableColliderPayload::decode);

    public DeformableColliderPayload {
        if (playerId == null || !DeformableColliderStore.valid(left) || !DeformableColliderStore.valid(right)) {
            throw new IllegalArgumentException("Invalid deformable collider payload");
        }
        left = left.clone();
        right = right.clone();
    }

    @Override public float[] left() { return left.clone(); }
    @Override public float[] right() { return right.clone(); }
    @Override public Type<DeformableColliderPayload> type() { return TYPE; }

    private static void encode(RegistryFriendlyByteBuf buffer, DeformableColliderPayload payload) {
        UUIDUtil.STREAM_CODEC.encode(buffer, payload.playerId);
        writeVertices(buffer, payload.left);
        writeVertices(buffer, payload.right);
    }

    private static DeformableColliderPayload decode(RegistryFriendlyByteBuf buffer) {
        UUID playerId = UUIDUtil.STREAM_CODEC.decode(buffer);
        return new DeformableColliderPayload(playerId, readVertices(buffer), readVertices(buffer));
    }

    private static void writeVertices(RegistryFriendlyByteBuf buffer, float[] vertices) {
        buffer.writeVarInt(vertices.length);
        for (float value : vertices) buffer.writeFloat(value);
    }

    private static float[] readVertices(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > DeformableColliderStore.MAX_VERTICES_PER_MESH
                * DeformableColliderStore.COMPONENTS_PER_VERTEX
                || (count != 0 && (count < 12 || count % 3 != 0))) {
            throw new IllegalArgumentException("Invalid deformable collider vertex count: " + count);
        }
        float[] vertices = new float[count];
        for (int i = 0; i < count; i++) vertices[i] = buffer.readFloat();
        return vertices;
    }
}
