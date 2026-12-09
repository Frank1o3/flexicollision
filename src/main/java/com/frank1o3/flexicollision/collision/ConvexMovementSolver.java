package com.frank1o3.flexicollision.collision;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Clips an entity's movement against blocks and entities using convex mesh colliders. */
public final class ConvexMovementSolver {
    private static final double EPSILON = 1.0e-8;
    private static final double CONTACT_EPSILON = 1.0e-7;

    private ConvexMovementSolver() { }

    /** Returns {@code null} when the provider supplies no shapes and vanilla collision should run. */
    public static Vec3 resolve(Entity entity, Vec3 movement, Level level, ColliderProvider provider) {
        return resolve(entity, movement, level, provider, false);
    }

    private static Vec3 resolve(Entity entity, Vec3 movement, Level level, ColliderProvider provider,
            boolean verticalFirst) {
        List<ConvexMeshCollider> colliders = provider.colliders(entity);
        if (colliders == null || colliders.isEmpty()) return null;

        AABB bounds = null;
        for (ConvexMeshCollider collider : colliders) {
            if (collider == null) continue;
            AABB colliderBounds = bounds(collider.copyVertices());
            bounds = bounds == null ? colliderBounds : bounds.minmax(colliderBounds);
        }
        if (bounds == null) return null;

        List<VoxelShape> obstacles = Entity.collectAllColliders(entity, level,
                bounds.expandTowards(movement).inflate(CONTACT_EPSILON));
        double movedX = 0.0;
        double movedY = 0.0;
        double movedZ = 0.0;

        List<Direction.Axis> axes = new ArrayList<>(3);
        if (verticalFirst) axes.add(Direction.Axis.Y);
        for (Direction.Axis axis : Direction.axisStepOrder(movement)) {
            if (!verticalFirst || axis != Direction.Axis.Y) axes.add(axis);
        }
        for (Direction.Axis axis : axes) {
            double requested = component(movement, axis);
            if (requested == 0.0) continue;
            double permitted = requested;

            for (ConvexMeshCollider collider : provider.collidersForMovement(entity, axis, requested)) {
                if (collider == null) continue;
                Vec3[] vertices = translate(collider.copyVertices(), movedX, movedY, movedZ);
                List<Vec3> separatingAxes = separatingAxes(vertices);
                for (VoxelShape obstacle : obstacles) {
                    for (AABB box : obstacle.toAabbs()) {
                        // Contact with the supporting floor must not become a
                        // horizontal wall when animated leg vertices dip a
                        // fraction below the entity's feet during their swing.
                        if (axis != Direction.Axis.Y && box.maxY <= entity.position().y + CONTACT_EPSILON) continue;
                        permitted = clipAgainstBox(vertices, separatingAxes, box, axis, permitted);
                    }
                }
            }

            switch (axis) {
                case X -> movedX = permitted;
                case Y -> movedY = permitted;
                case Z -> movedZ = permitted;
            }
        }
        return new Vec3(movedX, movedY, movedZ);
    }

    /**
     * Resolves movement and step-up candidates using custom collider geometry.
     * Vanilla's step candidate heights are based on the entity AABB, which can
     * disagree with the body colliders used by this solver.
     */
    public static Vec3 resolveWithStep(Entity entity, Vec3 movement, Level level, ColliderProvider provider) {
        Vec3 clipped = resolve(entity, movement, level, provider);
        if (clipped == null) return null;

        boolean horizontalCollision = clipped.x != movement.x || clipped.z != movement.z;
        boolean landedThisMove = movement.y < 0.0 && clipped.y != movement.y;
        double stepHeight = entity.maxUpStep();
        boolean customGrounded = entity.onGround() || hasBlockSupport(entity, provider, 0.08);
        if (!horizontalCollision || stepHeight <= 0.0 || (!customGrounded && !landedThisMove)) return clipped;

        AABB bounds = null;
        for (ConvexMeshCollider collider : provider.colliders(entity)) {
            if (collider == null) continue;
            AABB colliderBounds = bounds(collider.copyVertices());
            bounds = bounds == null ? colliderBounds : bounds.minmax(colliderBounds);
        }
        if (bounds == null) return clipped;

        // Gather the same block/entity obstacles that the custom movement pass
        // can hit, extending upward by the allowed step height.
        Vec3 horizontalAndStep = new Vec3(movement.x, stepHeight, movement.z);
        List<VoxelShape> obstacles = Entity.collectAllColliders(entity, level,
                bounds.expandTowards(horizontalAndStep).inflate(CONTACT_EPSILON));
        double baseY = clipped.y;
        TreeSet<Double> candidateY = new TreeSet<>();
        for (VoxelShape obstacle : obstacles) {
            for (AABB box : obstacle.toAabbs()) {
                double height = box.maxY - entity.position().y;
                if (height > baseY + EPSILON && height <= baseY + stepHeight + EPSILON) {
                    candidateY.add(height);
                }
            }
        }

        double clippedHorizontalDistance = clipped.horizontalDistanceSqr();
        for (double height : candidateY) {
            // A step candidate must rise before advancing sideways, even when
            // the requested horizontal displacement is larger than the step.
            Vec3 stepped = resolve(entity, new Vec3(movement.x, height, movement.z), level, provider, true);
            if (stepped != null && stepped.horizontalDistanceSqr() > clippedHorizontalDistance + EPSILON) {
                return stepped;
            }
        }
        return clipped;
    }

    /** Returns true when a provider collider has a block surface beneath it within the support range. */
    public static boolean hasBlockSupport(Entity entity, ColliderProvider provider, double supportDistance) {
        List<ConvexMeshCollider> colliders = provider.collidersForMovement(entity, Direction.Axis.Y, -supportDistance);
        if (colliders == null || colliders.isEmpty()) return false;
        // Providers put their dedicated ground-support collider first for downward movement.
        ConvexMeshCollider support = colliders.get(0);
        if (support == null) return false;
        AABB bounds = support.bounds();
        AABB probe = new AABB(bounds.minX, bounds.minY - supportDistance, bounds.minZ,
                bounds.maxX, bounds.minY + CONTACT_EPSILON, bounds.maxZ);
        for (VoxelShape shape : entity.level().getBlockCollisions(entity, probe)) {
            for (AABB block : shape.toAabbs()) {
                if (block.maxY <= bounds.minY + CONTACT_EPSILON
                        && block.maxY >= bounds.minY - supportDistance - CONTACT_EPSILON
                        && block.maxX > bounds.minX && block.minX < bounds.maxX
                        && block.maxZ > bounds.minZ && block.minZ < bounds.maxZ) return true;
            }
        }
        return false;
    }

    private static double clipAgainstBox(Vec3[] vertices, List<Vec3> axes, AABB box,
            Direction.Axis movementAxis, double movement) {
        double entry = Double.NEGATIVE_INFINITY;
        double exit = Double.POSITIVE_INFINITY;

        for (Vec3 axis : axes) {
            double meshMin = Double.POSITIVE_INFINITY;
            double meshMax = Double.NEGATIVE_INFINITY;
            for (Vec3 vertex : vertices) {
                double projection = vertex.dot(axis);
                meshMin = Math.min(meshMin, projection);
                meshMax = Math.max(meshMax, projection);
            }
            double boxMin = projectBoxMin(box, axis);
            double boxMax = projectBoxMax(box, axis);
            double speed = movement * component(axis, movementAxis);

            if (Math.abs(speed) <= EPSILON) {
                if (meshMax <= boxMin + EPSILON || meshMin >= boxMax - EPSILON) return movement;
                continue;
            }

            double axisEntry;
            double axisExit;
            if (speed > 0.0) {
                axisEntry = (boxMin - meshMax) / speed;
                axisExit = (boxMax - meshMin) / speed;
            } else {
                axisEntry = (boxMax - meshMin) / speed;
                axisExit = (boxMin - meshMax) / speed;
            }
            entry = Math.max(entry, axisEntry);
            exit = Math.min(exit, axisExit);
            if (entry > exit) return movement;
        }

        // An initial overlap is left for the game's normal depenetration and
        // step handling. Only stop a movement that first reaches the shape.
        if (entry < -EPSILON || entry > 1.0 || exit < 0.0) return movement;
        double safeFraction = Math.max(0.0, entry - CONTACT_EPSILON / Math.max(Math.abs(movement), CONTACT_EPSILON));
        double clipped = movement * safeFraction;
        return movement >= 0.0 ? Math.min(movement, clipped) : Math.max(movement, clipped);
    }

    private static List<Vec3> separatingAxes(Vec3[] vertices) {
        List<Vec3> axes = new ArrayList<>();
        addAxis(axes, new Vec3(1.0, 0.0, 0.0));
        addAxis(axes, new Vec3(0.0, 1.0, 0.0));
        addAxis(axes, new Vec3(0.0, 0.0, 1.0));

        Vec3[] boxAxes = {new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0), new Vec3(0.0, 0.0, 1.0)};
        List<Vec3> meshFaces = faceNormals(vertices);
        for (Vec3 normal : meshFaces) addAxis(axes, normal);

        // Only hull edges produce valid edge-cross-box SAT axes. Treating every
        // vertex pair (including face/body diagonals) as an edge creates false
        // collision planes that can stop diagonal movement against the floor.
        for (int i = 0; i < vertices.length; i++) {
            for (int j = i + 1; j < vertices.length; j++) {
                Vec3 edge = vertices[j].subtract(vertices[i]);
                if (edge.lengthSqr() <= EPSILON || supportingFaces(vertices[i], vertices[j], vertices, meshFaces) < 2) continue;
                for (Vec3 boxAxis : boxAxes) addAxis(axes, edge.cross(boxAxis));
            }
        }
        return axes;
    }

    private static int supportingFaces(Vec3 first, Vec3 second, Vec3[] vertices, List<Vec3> normals) {
        int count = 0;
        for (Vec3 normal : normals) {
            double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
            for (Vec3 vertex : vertices) {
                double projection = vertex.dot(normal);
                min = Math.min(min, projection);
                max = Math.max(max, projection);
            }
            double firstProjection = first.dot(normal), secondProjection = second.dot(normal);
            if ((Math.abs(firstProjection - min) < 1.0e-6 && Math.abs(secondProjection - min) < 1.0e-6)
                    || (Math.abs(firstProjection - max) < 1.0e-6 && Math.abs(secondProjection - max) < 1.0e-6)) {
                count++;
            }
        }
        return count;
    }

    static List<Vec3> faceNormals(Vec3[] vertices) {
        List<Vec3> normals = new ArrayList<>();
        for (int i = 0; i < vertices.length; i++) {
            for (int j = i + 1; j < vertices.length; j++) {
                Vec3 firstEdge = vertices[j].subtract(vertices[i]);
                for (int k = j + 1; k < vertices.length; k++) {
                    Vec3 secondEdge = vertices[k].subtract(vertices[i]);
                    Vec3 normal = firstEdge.cross(secondEdge);
                    if (normal.lengthSqr() <= EPSILON) continue;
                    boolean supportingPlane = true;
                    boolean positive = false;
                    boolean negative = false;
                    for (Vec3 vertex : vertices) {
                        double side = vertex.subtract(vertices[i]).dot(normal);
                        if (side > EPSILON) positive = true;
                        if (side < -EPSILON) negative = true;
                        if (positive && negative) {
                            supportingPlane = false;
                            break;
                        }
                    }
                    if (supportingPlane) addAxis(normals, normal);
                }
            }
        }
        return normals;
    }

    private static void addAxis(List<Vec3> axes, Vec3 axis) {
        if (axis.lengthSqr() <= EPSILON) return;
        Vec3 normalized = axis.normalize();
        for (Vec3 existing : axes) {
            if (Math.abs(existing.dot(normalized)) > 1.0 - 1.0e-7) return;
        }
        axes.add(normalized);
    }

    private static double projectBoxMin(AABB box, Vec3 axis) {
        return Math.min(Math.min(Math.min(box.minX * axis.x + box.minY * axis.y + box.minZ * axis.z,
                        box.minX * axis.x + box.minY * axis.y + box.maxZ * axis.z),
                        Math.min(box.minX * axis.x + box.maxY * axis.y + box.minZ * axis.z,
                                box.minX * axis.x + box.maxY * axis.y + box.maxZ * axis.z)),
                        Math.min(Math.min(box.maxX * axis.x + box.minY * axis.y + box.minZ * axis.z,
                                        box.maxX * axis.x + box.minY * axis.y + box.maxZ * axis.z),
                                Math.min(box.maxX * axis.x + box.maxY * axis.y + box.minZ * axis.z,
                                        box.maxX * axis.x + box.maxY * axis.y + box.maxZ * axis.z)));
    }

    private static double projectBoxMax(AABB box, Vec3 axis) {
        return -projectBoxMin(box, axis.scale(-1.0));
    }

    private static Vec3[] translate(Vec3[] vertices, double x, double y, double z) {
        Vec3 delta = new Vec3(x, y, z);
        for (int i = 0; i < vertices.length; i++) vertices[i] = vertices[i].add(delta);
        return vertices;
    }

    private static AABB bounds(Vec3[] vertices) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 vertex : vertices) {
            minX = Math.min(minX, vertex.x); minY = Math.min(minY, vertex.y); minZ = Math.min(minZ, vertex.z);
            maxX = Math.max(maxX, vertex.x); maxY = Math.max(maxY, vertex.y); maxZ = Math.max(maxZ, vertex.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static double component(Vec3 vector, Direction.Axis movementAxis) {
        return switch (movementAxis) {
            case X -> vector.x;
            case Y -> vector.y;
            case Z -> vector.z;
        };
    }
}
