package com.frank1o3.flexicollision.collision;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stores six rendered player-part cuboids as eight entity-yaw-local vertices each. */
public final class PlayerPartPoseStore {
    public static final int PART_COUNT = 6;
    public static final int VERTEX_COUNT = 8;
    public static final int COMPONENTS = 3;
    public static final int PART_VALUES = VERTEX_COUNT * COMPONENTS;
    public static final int VALUES = PART_COUNT * VERTEX_COUNT * COMPONENTS;
    private static final float MAX_HORIZONTAL_OFFSET = 0.9f;
    private static final float MIN_VERTICAL_OFFSET = -0.35f;
    private static final float MAX_VERTICAL_OFFSET = 2.1f;
    private static final Map<UUID, float[]> POSES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> MASKS = new ConcurrentHashMap<>();

    private PlayerPartPoseStore() { }

    public static void update(UUID id, float[] pose) {
        if (id != null && valid(pose)) {
            POSES.put(id, pose.clone());
            MASKS.put(id, (1 << PART_COUNT) - 1);
        }
    }

    public static synchronized void updatePart(UUID id, int part, float[] vertices) {
        if (id == null || part < 0 || part >= PART_COUNT || vertices == null || vertices.length != PART_VALUES) return;
        if (!validPart(vertices)) {
            remove(id);
            return;
        }
        float[] pose = POSES.computeIfAbsent(id, ignored -> new float[VALUES]);
        System.arraycopy(vertices, 0, pose, part * PART_VALUES, PART_VALUES);
        int mask = MASKS.getOrDefault(id, 0) | (1 << part);
        MASKS.put(id, mask);
    }

    public static float[] get(UUID id) {
        float[] pose = id == null ? null : POSES.get(id);
        return pose == null || MASKS.getOrDefault(id, 0) != (1 << PART_COUNT) - 1 || !valid(pose) ? null : pose.clone();
    }

    public static void remove(UUID id) {
        if (id != null) {
            POSES.remove(id);
            MASKS.remove(id);
        }
    }

    public static void clear() { POSES.clear(); MASKS.clear(); }

    public static boolean valid(float[] pose) {
        if (pose == null || pose.length != VALUES) return false;
        for (int part = 0; part < PART_COUNT; part++) {
            float[] vertices = new float[PART_VALUES];
            System.arraycopy(pose, part * PART_VALUES, vertices, 0, PART_VALUES);
            if (!validPart(vertices)) return false;
        }
        return true;
    }

    private static boolean validPart(float[] vertices) {
        for (int i = 0; i < vertices.length; i += COMPONENTS) {
            float x = vertices[i], y = vertices[i + 1], z = vertices[i + 2];
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) return false;
            if (x < -MAX_HORIZONTAL_OFFSET || x > MAX_HORIZONTAL_OFFSET
                    || z < -MAX_HORIZONTAL_OFFSET || z > MAX_HORIZONTAL_OFFSET
                    || y < MIN_VERTICAL_OFFSET || y > MAX_VERTICAL_OFFSET) return false;
        }
        return true;
    }
}
