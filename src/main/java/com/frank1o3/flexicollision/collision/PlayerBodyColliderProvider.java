package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Uses the rendered head, torso, arms, and legs plus a small foot support collider. */
public final class PlayerBodyColliderProvider implements ColliderProvider {
    public static final PlayerBodyColliderProvider INSTANCE = new PlayerBodyColliderProvider();
    private static final int PART_VALUES = PlayerPartPoseStore.VERTEX_COUNT * PlayerPartPoseStore.COMPONENTS;
    private static final float[][] DEFAULT_PARTS = {
            {-0.25f, 0.75f, -0.125f, 0.25f, 1.50f, 0.125f}, // torso
            {-0.25f, 1.50f, -0.25f, 0.25f, 1.80f, 0.25f}, // head
            {0.25f, 0.75f, -0.125f, 0.50f, 1.50f, 0.125f}, // left arm
            {-0.50f, 0.75f, -0.125f, -0.25f, 1.50f, 0.125f}, // right arm
            {0.0f, 0.0f, -0.125f, 0.125f, 0.80f, 0.125f}, // left leg
            {-0.125f, 0.0f, -0.125f, 0.0f, 0.80f, 0.125f} // right leg
    };

    private PlayerBodyColliderProvider() { }

    @Override
    public List<ConvexMeshCollider> colliders(Entity entity) {
        List<ConvexMeshCollider> result = new ArrayList<>(PlayerPartPoseStore.PART_COUNT + 1);
        result.add(rootCore(entity));
        result.addAll(integratedBodyColliders(entity));
        result.addAll(supplementalColliders(entity));
        return List.copyOf(result);
    }

    @Override
    public List<ConvexMeshCollider> collidersForMovement(Entity entity, Direction.Axis axis, double amount) {
        List<ConvexMeshCollider> parts = integratedBodyColliders(entity);
        List<ConvexMeshCollider> supplemental = supplementalColliders(entity);
        if (!supplemental.isEmpty()) {
            parts = new ArrayList<>(parts);
            parts.addAll(supplemental);
        }
        if (axis == Direction.Axis.Y && amount < 0.0) {
            List<ConvexMeshCollider> result = new ArrayList<>(parts.size() + 1);
            result.add(rootCore(entity));
            result.addAll(parts);
            return List.copyOf(result);
        }
        return parts;
    }

    @Override
    public List<ConvexMeshCollider> hitColliders(Entity entity) {
        List<ConvexMeshCollider> result = new ArrayList<>(integratedBodyColliders(entity));
        result.addAll(supplementalColliders(entity));
        return List.copyOf(result);
    }

    private static List<ConvexMeshCollider> supplementalColliders(Entity entity) {
        float[] boxes = SupplementalColliderStore.get(entity.getUUID());
        int firstBreast = SupplementalColliderStore.BODY_BOX_COUNT * SupplementalColliderStore.COMPONENTS_PER_BOX;
        if (boxes == null || boxes.length <= firstBreast) return List.of();

        Vec3 origin = entity.position();
        float bodyYaw = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
        double yaw = -bodyYaw * (Math.PI / 180.0);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        List<ConvexMeshCollider> result = new ArrayList<>((boxes.length - firstBreast)
                / SupplementalColliderStore.COMPONENTS_PER_BOX);
        for (int offset = firstBreast; offset < boxes.length; offset += SupplementalColliderStore.COMPONENTS_PER_BOX) {
            if (boxes[offset] == 0.0f && boxes[offset + 1] == 0.0f && boxes[offset + 2] == 0.0f
                    && boxes[offset + 3] == 0.0f && boxes[offset + 4] == 0.0f && boxes[offset + 5] == 0.0f) continue;
            result.add(new ConvexMeshCollider(boxVertices(origin,
                    new float[]{boxes[offset], boxes[offset + 1], boxes[offset + 2],
                            boxes[offset + 3], boxes[offset + 4], boxes[offset + 5]}, cos, sin)));
        }
        return List.copyOf(result);
    }

    private static List<ConvexMeshCollider> integratedBodyColliders(Entity entity) {
        float[] boxes = SupplementalColliderStore.get(entity.getUUID());
        if (boxes == null || boxes.length < SupplementalColliderStore.BODY_BOX_COUNT
                * SupplementalColliderStore.COMPONENTS_PER_BOX) return partColliders(entity);

        Vec3 origin = entity.position();
        float bodyYaw = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
        double yaw = -bodyYaw * (Math.PI / 180.0);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        List<ConvexMeshCollider> result = new ArrayList<>(PlayerPartPoseStore.PART_COUNT);
        // Box zero is Anatomica's narrow ground-support core. The following six
        // boxes map torso, head, arms, and legs onto FlexiCollision's body parts.
        for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
            int offset = (part + 1) * SupplementalColliderStore.COMPONENTS_PER_BOX;
            result.add(new ConvexMeshCollider(boxVertices(origin,
                    new float[]{boxes[offset], boxes[offset + 1], boxes[offset + 2],
                            boxes[offset + 3], boxes[offset + 4], boxes[offset + 5]}, cos, sin)));
        }
        return List.copyOf(result);
    }

    private static ConvexMeshCollider rootCore(Entity entity) {
        double scale = ColliderSettings.rootScale();
        double width = entity instanceof net.minecraft.world.entity.player.Player ? 0.6 : entity.getBbWidth();
        double entityHeight = entity instanceof net.minecraft.world.entity.player.Player ? 1.8 : entity.getBbHeight();
        double halfWidth = width * scale * 0.5;
        double height = entityHeight * scale;
        return box(entity.position(), -halfWidth, 0, -halfWidth, halfWidth, height, halfWidth);
    }

    private static List<ConvexMeshCollider> partColliders(Entity entity) {
        UUID uuid = entity.getUUID();
        float[] pose = ColliderSettings.deformable() ? PlayerPartPoseStore.get(uuid) : null;
        Vec3 origin = entity.position();
        float bodyYaw = entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
        double yaw = -bodyYaw * (Math.PI / 180.0);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        List<ConvexMeshCollider> colliders = new ArrayList<>(PlayerPartPoseStore.PART_COUNT);

        for (int part = 0; part < PlayerPartPoseStore.PART_COUNT; part++) {
            List<Vec3> vertices = new ArrayList<>(PlayerPartPoseStore.VERTEX_COUNT);
            int offset = part * PART_VALUES;
            if (pose == null) {
                float[] box = DEFAULT_PARTS[part];
                vertices.addAll(boxVertices(origin, box, cos, sin));
            } else {
                for (int vertex = 0; vertex < PlayerPartPoseStore.VERTEX_COUNT; vertex++) {
                    int i = offset + vertex * PlayerPartPoseStore.COMPONENTS;
                    double x = pose[i], y = pose[i + 1], z = pose[i + 2];
                    vertices.add(new Vec3(origin.x + x * cos + z * sin, origin.y + y,
                            origin.z - x * sin + z * cos));
                }
            }
            colliders.add(new ConvexMeshCollider(vertices));
        }
        return List.copyOf(colliders);
    }

    private static List<Vec3> boxVertices(Vec3 origin, float[] box, double cos, double sin) {
        List<Vec3> result = new ArrayList<>(8);
        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box[0] : box[3];
            double y = (corner & 2) == 0 ? box[1] : box[4];
            double z = (corner & 4) == 0 ? box[2] : box[5];
            result.add(new Vec3(origin.x + x * cos + z * sin, origin.y + y,
                    origin.z - x * sin + z * cos));
        }
        return result;
    }

    private static ConvexMeshCollider box(Vec3 origin, double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        return new ConvexMeshCollider(boxVertices(origin,
                new float[]{(float) minX, (float) minY, (float) minZ, (float) maxX, (float) maxY, (float) maxZ},
                1.0, 0.0));
    }
}
