package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Supplies the entity's current native AABB parts and custom convex meshes. */
@FunctionalInterface
public interface ColliderProvider {
    /**
     * Returns the provider's custom convex meshes, evaluated for the entity's
     * current position and pose. Vertices may change every call.
     */
    List<ConvexMeshCollider> colliders(Entity entity);

    /** Native axis-aligned parts clipped with Minecraft's VoxelShape/AABB path. */
    default List<AABB> aabbColliders(Entity entity) {
        return List.of();
    }

    /** Allows a core ground-support shape to participate only in downward clipping. */
    default List<ConvexMeshCollider> collidersForMovement(Entity entity, Direction.Axis axis, double amount) {
        return colliders(entity);
    }

    /** Direction-sensitive native AABBs, including optional support-only shapes. */
    default List<AABB> aabbsForMovement(Entity entity, Direction.Axis axis, double amount) {
        return aabbColliders(entity);
    }

    /** Optional AABB used only to determine whether the entity has custom ground support. */
    default AABB supportAabb(Entity entity) {
        return null;
    }

    /** Meshes used for entity picking and melee tests. */
    default List<ConvexMeshCollider> hitColliders(Entity entity) {
        return colliders(entity);
    }

    /** Native AABB shapes used for entity targeting alongside custom mesh hits. */
    default List<AABB> hitAabbs(Entity entity) {
        return aabbColliders(entity);
    }
}
