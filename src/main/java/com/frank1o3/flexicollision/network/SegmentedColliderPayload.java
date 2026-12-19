package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.FlexiCollision;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import com.frank1o3.flexicollision.collision.SegmentedColliderStore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Map;
import java.util.UUID;

public record SegmentedColliderPayload(UUID playerId,
		Map<SegmentedColliderStore.LimbSegment, float[]> segments) implements CustomPacketPayload {
	public static final Type<SegmentedColliderPayload> TYPE =
		new Type<>(FlexiCollision.id("segmented_colliders"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SegmentedColliderPayload> CODEC =
		StreamCodec.of(SegmentedColliderPayload::encode, SegmentedColliderPayload::decode);

	public SegmentedColliderPayload {
		if (playerId == null || segments == null) throw new IllegalArgumentException("Invalid segmented payload");
		segments = SegmentedColliderStore.copySegments(segments);
		for (float[] vertices : segments.values()) {
			if (!DeformableColliderStore.valid(vertices)) throw new IllegalArgumentException("Invalid segment vertices");
		}
	}

	@Override public Map<SegmentedColliderStore.LimbSegment, float[]> segments() {
		return SegmentedColliderStore.copySegments(segments);
	}
	@Override public Type<SegmentedColliderPayload> type() { return TYPE; }

	private static void encode(RegistryFriendlyByteBuf buffer, SegmentedColliderPayload payload) {
		UUIDUtil.STREAM_CODEC.encode(buffer, payload.playerId);
		buffer.writeVarInt(payload.segments.size());
		for (var entry : payload.segments.entrySet()) {
			buffer.writeVarInt(entry.getKey().ordinal());
			writeVertices(buffer, entry.getValue());
		}
	}

	private static SegmentedColliderPayload decode(RegistryFriendlyByteBuf buffer) {
		UUID playerId = UUIDUtil.STREAM_CODEC.decode(buffer);
		int count = buffer.readVarInt();
		if (count < 0 || count > SegmentedColliderStore.LimbSegment.values().length) {
			throw new IllegalArgumentException("Invalid segmented collider count");
		}
		java.util.EnumMap<SegmentedColliderStore.LimbSegment, float[]> segments =
			new java.util.EnumMap<>(SegmentedColliderStore.LimbSegment.class);
		for (int i = 0; i < count; i++) {
			int ordinal = buffer.readVarInt();
			if (ordinal < 0 || ordinal >= SegmentedColliderStore.LimbSegment.values().length) {
				throw new IllegalArgumentException("Invalid limb segment");
			}
			segments.put(SegmentedColliderStore.LimbSegment.values()[ordinal], readVertices(buffer));
		}
		return new SegmentedColliderPayload(playerId, segments);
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
			throw new IllegalArgumentException("Invalid segment vertex count");
		}
		float[] vertices = new float[count];
		for (int i = 0; i < count; i++) vertices[i] = buffer.readFloat();
		return vertices;
	}
}
