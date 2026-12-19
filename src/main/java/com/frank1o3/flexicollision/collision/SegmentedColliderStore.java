package com.frank1o3.flexicollision.collision;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Eight independently owned deformable limb segments for articulated player models. */
public final class SegmentedColliderStore {
	public enum LimbSegment {
		LEFT_UPPER_LEG,
		LEFT_LOWER_LEG,
		RIGHT_UPPER_LEG,
		RIGHT_LOWER_LEG,
		LEFT_UPPER_ARM,
		LEFT_FOREARM,
		RIGHT_UPPER_ARM,
		RIGHT_FOREARM
	}

	private static final Map<UUID, Map<LimbSegment, float[]>> SEGMENTS = new ConcurrentHashMap<>();

	private SegmentedColliderStore() {}

	public static void update(UUID playerId, LimbSegment segment, float[] vertices) {
		if (playerId == null || segment == null || !DeformableColliderStore.valid(vertices)) return;
		SEGMENTS.compute(playerId, (id, old) -> {
			EnumMap<LimbSegment, float[]> map = old == null
				? new EnumMap<>(LimbSegment.class) : new EnumMap<>(old);
			map.put(segment, vertices.clone());
			return map;
		});
	}

	public static float[] get(UUID playerId, LimbSegment segment) {
		if (playerId == null || segment == null) return null;
		Map<LimbSegment, float[]> map = SEGMENTS.get(playerId);
		float[] vertices = map == null ? null : map.get(segment);
		return vertices == null ? null : vertices.clone();
	}

	public static Map<LimbSegment, float[]> get(UUID playerId) {
		Map<LimbSegment, float[]> map = SEGMENTS.get(playerId);
		return map == null ? Map.of() : new EnumMap<>(map);
	}

	public static Map<LimbSegment, float[]> copySegments(Map<LimbSegment, float[]> source) {
		if (source == null) return Map.of();
		EnumMap<LimbSegment, float[]> copy = new EnumMap<>(LimbSegment.class);
		source.forEach((segment, vertices) -> {
			if (segment != null && vertices != null) copy.put(segment, vertices.clone());
		});
		return copy;
	}

	public static int count(UUID playerId) {
		return get(playerId).size();
	}

	public static void remove(UUID playerId) {
		if (playerId != null) SEGMENTS.remove(playerId);
	}

	public static void clear() { SEGMENTS.clear(); }
}
