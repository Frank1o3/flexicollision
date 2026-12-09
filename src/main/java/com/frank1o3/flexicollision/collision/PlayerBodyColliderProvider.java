package com.frank1o3.flexicollision.collision;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Uses native AABBs for the articulated body and convex meshes for soft-body attachments. */
public final class PlayerBodyColliderProvider implements ColliderProvider {
    public static final PlayerBodyColliderProvider INSTANCE = new PlayerBodyColliderProvider();
    private static final int PART_VALUES = PlayerPartPoseStore.VERTEX_COUNT * PlayerPartPoseStore.COMPONENTS;
    private static final float[][] DEFAULT_PARTS = {
            {-0.25f, 0.75f, -0.125f, 0.25f, 1.50f, 0.125f}, // torso
            {-0.25f, 1.50f, -0.25f, 0.25f, 1.80f, 0.25f}, // head
            {-0.50f, 0.75f, -0.125f, -0.25f, 1.50f, 0.125f}, // left arm
            {0.25f, 0.75f, -0.125f, 0.50f, 1.50f, 0.125f}, // right arm
            {-0.125f, 0.0f, -0.125f, 0.0f, 0.80f, 0.125f}, // left leg
            {0.0f, 0.0f, -0.125f, 0.125f, 0.80f, 0.125f} // right leg
    };
    // Key by Entity identity, not UUID: an integrated server and its client use
    // distinct Entity instances for the same player and must not share world-space vertices.
    private static final Map<Entity, CachedBreastMeshes> BREAST_MESH_CACHE = new ConcurrentHashMap<>();

    private PlayerBodyColliderProvider() { }

    /** Custom deformable meshes; ordinary limbs remain native AABB colliders. */
    @Override
    public List<ConvexMeshCollider> colliders(Entity entity) {
        List<ConvexMeshCollider> result = new ArrayList<>(2);
        DeformableColliderStore.MeshPair meshes = DeformableColliderStore.get(entity.getUUID());
        if (meshes != null) {
            CachedBreastMeshes cached = BREAST_MESH_CACHE.computeIfAbsent(entity, ignored -> new CachedBreastMeshes());
            synchronized (cached) {
                cached.left = updateMesh(cached.left, entity, meshes.left());
                cached.right = updateMesh(cached.right, entity, meshes.right());
                if (cached.left != null) result.add(cached.left);
                if (cached.right != null) result.add(cached.right);
            }
        } else {
            BREAST_MESH_CACHE.remove(entity);
        }
        return List.copyOf(result);
    }

    @Override
    public List<AABB> aabbColliders(Entity entity) {
        List<AABB> result = new ArrayList<>(PlayerPartPoseStore.PART_COUNT + 1);
        result.add(rootSupport(entity));
        result.addAll(bodyAabbs(entity));
        return List.copyOf(result);
    }

    @Override
    public List<AABB> aabbsForMovement(Entity entity, Direction.Axis axis, double amount) {
        // The root core is only a broad support probe. Including its vanilla-sized
        // footprint in downward clipping recreates the exact edge bridging that
        // custom player colliders are meant to remove (for example, over narrow gaps).
        return bodyAabbs(entity);
    }

    @Override
    public List<AABB> hitAabbs(Entity entity) {
        return bodyAabbs(entity);
    }

    @Override
    public AABB supportAabb(Entity entity) {
        return rootSupport(entity);
    }

    private static List<AABB> bodyAabbs(Entity entity) {
        UUID uuid = entity.getUUID();
        float[] supplied = SupplementalColliderStore.get(uuid);
        List<AABB> result = new ArrayList<>(PlayerPartPoseStore.PART_COUNT);
        if (supplied != null && supplied.length >= SupplementalColliderStore.BODY_BOX_COUNT
                * SupplementalColliderStore.COMPONENTS_PER_BOX) {
            for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
                int offset = (part + 1) * SupplementalColliderStore.COMPONENTS_PER_BOX;
                result.add(localBox(entity, supplied, offset));
            }
            return List.copyOf(result);
        }

        for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
            float[] localBounds = ColliderSettings.deformable() ? capturedPartBounds(uuid, part) : null;
            result.add(localBox(entity, localBounds == null ? DEFAULT_PARTS[part] : localBounds, 0));
        }
        return List.copyOf(result);
    }

    private static float[] capturedPartBounds(UUID uuid, int part) {
        float[] vertices = PlayerPartPoseStore.getPart(uuid, part);
        if (vertices == null) return null;
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        for (int i = 0; i < PART_VALUES; i += 3) {
            bounds[0] = Math.min(bounds[0], vertices[i]);
            bounds[1] = Math.min(bounds[1], vertices[i + 1]);
            bounds[2] = Math.min(bounds[2], vertices[i + 2]);
            bounds[3] = Math.max(bounds[3], vertices[i]);
            bounds[4] = Math.max(bounds[4], vertices[i + 1]);
            bounds[5] = Math.max(bounds[5], vertices[i + 2]);
        }
        return bounds;
    }

    private static AABB localBox(Entity entity, float[] box, int offset) {
        Vec3 origin = entity.position();
        double yaw = yaw(entity);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            double x = box[offset + ((corner & 1) == 0 ? 0 : 3)];
            double y = box[offset + ((corner & 2) == 0 ? 1 : 4)];
            double z = box[offset + ((corner & 4) == 0 ? 2 : 5)];
            double worldX = origin.x + x * cos + z * sin;
            double worldZ = origin.z - x * sin + z * cos;
            minX = Math.min(minX, worldX); maxX = Math.max(maxX, worldX);
            minY = Math.min(minY, origin.y + y); maxY = Math.max(maxY, origin.y + y);
            minZ = Math.min(minZ, worldZ); maxZ = Math.max(maxZ, worldZ);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static ConvexMeshCollider updateMesh(ConvexMeshCollider collider, Entity entity, float[] localVertices) {
        if (localVertices.length == 0) return null;
        Vec3 origin = entity.position();
        double yaw = yaw(entity);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        List<Vec3> worldVertices = new ArrayList<>(localVertices.length / 3);
        for (int i = 0; i < localVertices.length; i += 3) {
            double x = localVertices[i], y = localVertices[i + 1], z = localVertices[i + 2];
            worldVertices.add(new Vec3(origin.x + x * cos + z * sin, origin.y + y,
                    origin.z - x * sin + z * cos));
        }
        if (collider == null) return new ConvexMeshCollider(worldVertices);
        collider.updateVertices(worldVertices);
        return collider;
    }

    public static void removeCachedMeshes(UUID playerId) {
        if (playerId != null) BREAST_MESH_CACHE.keySet().removeIf(entity -> playerId.equals(entity.getUUID()));
    }

    public static void clearCachedMeshes() { BREAST_MESH_CACHE.clear(); }

    private static final class CachedBreastMeshes {
        private ConvexMeshCollider left;
        private ConvexMeshCollider right;
    }

    private static AABB rootSupport(Entity entity) {
        double scale = ColliderSettings.rootScale();
        double width = entity instanceof net.minecraft.world.entity.player.Player ? 0.6 : entity.getBbWidth();
        double halfWidth = width * scale * 0.5;
        Vec3 origin = entity.position();
        return new AABB(origin.x - halfWidth, origin.y, origin.z - halfWidth,
                origin.x + halfWidth, origin.y + 0.05, origin.z + halfWidth);
    }

    private static double yaw(Entity entity) {
        float bodyYaw = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
        return -bodyYaw * (Math.PI / 180.0);
    }
}
