package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.Direction;

import java.util.List;

/** Supplies the entity's current world-space collision meshes. */
@FunctionalInterface
public interface ColliderProvider {
    /**
     * Returns one convex collider per logical body part, evaluated for the
     * entity's current position and pose. Vertices may change every call.
     */
    List<ConvexMeshCollider> colliders(Entity entity);

    /** Allows a core ground-support shape to participate only in downward clipping. */
    default List<ConvexMeshCollider> collidersForMovement(Entity entity, Direction.Axis axis, double amount) {
        return colliders(entity);
    }

    /** Meshes used for entity picking and melee tests. */
    default List<ConvexMeshCollider> hitColliders(Entity entity) {
        return colliders(entity);
    }
}
