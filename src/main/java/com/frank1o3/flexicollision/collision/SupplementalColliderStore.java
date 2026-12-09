package com.frank1o3.flexicollision.collision;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Player-relative articulated boxes supplied by optional model integrations. */
public final class SupplementalColliderStore {
    public static final int COMPONENTS_PER_BOX = 6;
    public static final int BODY_BOX_COUNT = 7;
    public static final int BREAST_BOX_COUNT = 10;
    public static final int MAX_BOXES = BODY_BOX_COUNT + BREAST_BOX_COUNT;

    private static final Map<UUID, float[]> BOXES = new ConcurrentHashMap<>();

    private SupplementalColliderStore() { }

    /** Stores zero, seven body/core boxes, or seven body/core plus ten breast boxes. */
    public static void update(UUID playerId, float[] boxes) {
        if (playerId == null || !valid(boxes)) return;
        BOXES.put(playerId, boxes.length == 0 ? new float[0] : boxes.clone());
    }

    /** Returns a defensive copy, or {@code null} when the player has no integration data. */
    public static float[] get(UUID playerId) {
        float[] boxes = playerId == null ? null : BOXES.get(playerId);
        return boxes == null ? null : boxes.clone();
    }

    public static int boxCount(UUID playerId) {
        float[] boxes = playerId == null ? null : BOXES.get(playerId);
        return boxes == null ? 0 : boxes.length / COMPONENTS_PER_BOX;
    }

    public static void remove(UUID playerId) {
        if (playerId != null) BOXES.remove(playerId);
    }

    public static void clear() { BOXES.clear(); }

    public static boolean valid(float[] boxes) {
        if (boxes == null || (boxes.length != 0
                && boxes.length != BODY_BOX_COUNT * COMPONENTS_PER_BOX
                && boxes.length != MAX_BOXES * COMPONENTS_PER_BOX)) return false;
        for (int offset = 0; offset < boxes.length; offset += COMPONENTS_PER_BOX) {
            float minX = boxes[offset], minY = boxes[offset + 1], minZ = boxes[offset + 2];
            float maxX = boxes[offset + 3], maxY = boxes[offset + 4], maxZ = boxes[offset + 5];
            boolean emptyBreastLayer = offset >= BODY_BOX_COUNT * COMPONENTS_PER_BOX
                    && minX == 0.0f && minY == 0.0f && minZ == 0.0f
                    && maxX == 0.0f && maxY == 0.0f && maxZ == 0.0f;
            if (emptyBreastLayer) continue;
            if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY) || !Float.isFinite(maxZ)) return false;
            if (minX < -1.0f || minY < -0.5f || minZ < -1.0f
                    || maxX > 1.0f || maxY > 2.2f || maxZ > 1.0f) return false;
            float maxExtent = offset < BODY_BOX_COUNT * COMPONENTS_PER_BOX ? 1.85f : 0.9f;
            if (maxX <= minX || maxY <= minY || maxZ <= minZ
                    || maxX - minX > maxExtent || maxY - minY > maxExtent || maxZ - minZ > maxExtent) return false;
        }
        return true;
    }
}
