package com.frank1o3.flexicollision.collision;

import java.util.Map;
import java.util.UUID;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

/** Two optional player-relative convex point clouds supplied by mesh integrations. */
public final class DeformableColliderStore {
    public static final int COMPONENTS_PER_VERTEX = 3;
    public static final int MAX_VERTICES_PER_MESH = 128;

    private static final Map<UUID, MeshPair> MESHES = new ConcurrentHashMap<>();

    private DeformableColliderStore() { }

    public static void update(UUID playerId, float[] left, float[] right) {
        if (playerId == null || !valid(left) || !valid(right)) return;
        MESHES.compute(playerId, (id, old) -> old != null
                && Arrays.equals(old.left, left) && Arrays.equals(old.right, right)
                        ? old : new MeshPair(left, right));
    }

    public static MeshPair get(UUID playerId) {
        MeshPair pair = playerId == null ? null : MESHES.get(playerId);
        return pair == null ? null : new MeshPair(pair.left(), pair.right());
    }

    public static void remove(UUID playerId) {
        if (playerId != null) MESHES.remove(playerId);
    }

    public static void clear() { MESHES.clear(); }

    public static boolean valid(float[] vertices) {
        if (vertices == null) return false;
        if (vertices.length == 0) return true;
        if (vertices.length < 4 * COMPONENTS_PER_VERTEX
                || vertices.length > MAX_VERTICES_PER_MESH * COMPONENTS_PER_VERTEX
                || vertices.length % COMPONENTS_PER_VERTEX != 0) return false;
        for (int i = 0; i < vertices.length; i += COMPONENTS_PER_VERTEX) {
            float x = vertices[i], y = vertices[i + 1], z = vertices[i + 2];
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                    || x < -2.0f || x > 2.0f || y < -0.75f || y > 2.75f || z < -2.0f || z > 2.0f) return false;
        }
        return true;
    }

    public record MeshPair(float[] left, float[] right) {
        public MeshPair {
            left = left.clone();
            right = right.clone();
        }

        @Override public float[] left() { return left.clone(); }
        @Override public float[] right() { return right.clone(); }
    }
}
