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
        updatePartial(id, pose, (1 << PART_COUNT) - 1);
    }

    public static synchronized void updatePart(UUID id, int part, float[] vertices) {
        if (id == null || part < 0 || part >= PART_COUNT || vertices == null || vertices.length != PART_VALUES) return;
        // A single animated frame can exceed the accepted bounds. Keep the
        // last complete pose instead of discarding all six captured parts and
        // silently reverting every collider to its static reference box.
        if (!validPart(vertices)) return;
        float[] pose = new float[VALUES];
        System.arraycopy(vertices, 0, pose, part * PART_VALUES, PART_VALUES);
        updatePartial(id, pose, 1 << part);
    }

    public static synchronized void updatePartial(UUID id, float[] pose, int partMask) {
        if (id == null || !validPartial(pose, partMask)) return;
        float[] stored = POSES.computeIfAbsent(id, ignored -> new float[VALUES]);
        int mask = MASKS.getOrDefault(id, 0);
        for (int part = 0; part < PART_COUNT; part++) {
            if ((partMask & (1 << part)) == 0) continue;
            System.arraycopy(pose, part * PART_VALUES, stored, part * PART_VALUES, PART_VALUES);
            mask |= 1 << part;
        }
        MASKS.put(id, mask);
    }

    public static float[] get(UUID id) {
        float[] pose = id == null ? null : POSES.get(id);
        return pose == null || MASKS.getOrDefault(id, 0) != (1 << PART_COUNT) - 1 || !valid(pose) ? null : pose.clone();
    }

    public static boolean hasPose(UUID id) {
        return get(id) != null;
    }

    public static int partMask(UUID id) {
        return id == null ? 0 : MASKS.getOrDefault(id, 0) & ((1 << PART_COUNT) - 1);
    }

    public static float[] getSnapshot(UUID id) {
        float[] pose = id == null ? null : POSES.get(id);
        return pose == null || partMask(id) == 0 ? null : pose.clone();
    }

    public static int capturedPartCount(UUID id) {
        if (id == null) return 0;
        return Integer.bitCount(MASKS.getOrDefault(id, 0) & ((1 << PART_COUNT) - 1));
    }

    /** Returns one part as soon as that part has been captured, even if other parts are hidden. */
    public static float[] getPart(UUID id, int part) {
        if (id == null || part < 0 || part >= PART_COUNT) return null;
        float[] pose = POSES.get(id);
        if (pose == null || (MASKS.getOrDefault(id, 0) & (1 << part)) == 0) return null;
        float[] vertices = new float[PART_VALUES];
        System.arraycopy(pose, part * PART_VALUES, vertices, 0, PART_VALUES);
        return validPart(vertices) ? vertices : null;
    }

    public static void remove(UUID id) {
        if (id != null) {
            POSES.remove(id);
            MASKS.remove(id);
        }
    }

    public static void clear() { POSES.clear(); MASKS.clear(); }

    public static boolean valid(float[] pose) {
        return validPartial(pose, (1 << PART_COUNT) - 1);
    }

    public static boolean validPartial(float[] pose, int partMask) {
        if (pose == null || pose.length != VALUES || partMask == 0
                || (partMask & ~((1 << PART_COUNT) - 1)) != 0) return false;
        for (int part = 0; part < PART_COUNT; part++) {
            if ((partMask & (1 << part)) == 0) continue;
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
