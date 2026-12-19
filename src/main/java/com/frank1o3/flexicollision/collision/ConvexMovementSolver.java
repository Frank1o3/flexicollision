package com.frank1o3.flexicollision.collision;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Clips movement with native Minecraft AABBs and custom convex meshes. */
public final class ConvexMovementSolver {
    private static final double EPSILON = 1.0e-8;
    private static final double CONTACT_EPSILON = 1.0e-7;

    private ConvexMovementSolver() { }

    /** Returns {@code null} when the provider supplies no shapes and vanilla collision should run. */
    public static Vec3 resolve(Entity entity, Vec3 movement, Level level, ColliderProvider provider) {
        return resolve(entity, movement, level, provider, false);
    }

    /**
     * Checks the server's packet-validation destination against custom block
     * colliders while keeping entity collisions on the vanilla player AABB.
     */
    public static boolean collidesAtNewPosition(Entity entity, LevelReader level, ColliderProvider provider,
            Vec3 movement) {
        List<AABB> aabbs = new ArrayList<>();
        List<ConvexMeshCollider> meshes = new ArrayList<>();
        for (Direction.Axis axis : Direction.Axis.values()) {
            double amount = component(movement, axis);
            if (amount == 0.0) continue;
            List<AABB> axisAabbs = provider.aabbsForMovement(entity, axis, amount);
            if (axisAabbs != null) aabbs.addAll(axisAabbs);
            List<ConvexMeshCollider> axisMeshes = provider.collidersForMovement(entity, axis, amount);
            if (axisMeshes != null) {
                for (ConvexMeshCollider mesh : axisMeshes) {
                    if (mesh != null && !meshes.contains(mesh)) meshes.add(mesh);
                }
            }
        }

        AABB customBounds = allBounds(aabbs, meshes);
        if (customBounds != null) {
            AABB targetBounds = customBounds.move(movement);
            Iterable<VoxelShape> blockShapes = level.getBlockCollisions(entity,
                    targetBounds.inflate(CONTACT_EPSILON));
            for (VoxelShape shape : blockShapes) {
                for (AABB block : shape.toAabbs()) {
                    for (AABB collider : aabbs) {
                        AABB moved = collider.move(movement);
                        if (moved.intersects(block) && !collider.intersects(block)) return true;
                    }
                    for (ConvexMeshCollider mesh : meshes) {
                        Vec3[] oldVertices = mesh.copyVertices();
                        Vec3[] newVertices = translate(oldVertices, movement.x, movement.y, movement.z);
                        AABB movedBounds = mesh.bounds().move(movement);
                        if (!movedBounds.intersects(block)) continue;
                        List<Vec3> axes = mesh.separatingAxes();
                        if (intersectsBox(newVertices, axes, block)
                                && !intersectsBox(oldVertices, axes, block)) return true;
                    }
                }
            }
        }

        // The original server check also rejects newly entered entity shapes.
        // Keep that behavior tied to Minecraft's ordinary entity bounding box.
        AABB oldEntityBounds = entity.getBoundingBox();
        AABB newEntityBounds = oldEntityBounds.move(movement);
        if (level instanceof Level levelInstance) {
            for (VoxelShape shape : levelInstance.getEntityCollisions(entity,
                    newEntityBounds.inflate(CONTACT_EPSILON))) {
                for (AABB obstacle : shape.toAabbs()) {
                    if (newEntityBounds.intersects(obstacle) && !oldEntityBounds.intersects(obstacle)) return true;
                }
            }
        }
        return level instanceof ServerLevel serverLevel
                && !serverLevel.getWorldBorder().isWithinBounds(newEntityBounds);
    }

    private static Vec3 resolve(Entity entity, Vec3 movement, Level level, ColliderProvider provider,
            boolean verticalFirst) {
        AABB bounds = allBounds(provider.aabbColliders(entity), provider.colliders(entity));
        if (bounds == null) return null;

        AABB query = bounds.expandTowards(movement).inflate(CONTACT_EPSILON);
        List<VoxelShape> blockObstacles = new ArrayList<>();
        level.getBlockCollisions(entity, query).forEach(blockObstacles::add);
        AABB entityQuery = entity.getBoundingBox().expandTowards(movement)
                .expandTowards(0.0, entity.maxUpStep(), 0.0).inflate(CONTACT_EPSILON);
        List<VoxelShape> entityObstacles = level.getEntityCollisions(entity, entityQuery);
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

            // Keep ordinary entity-to-entity movement on Minecraft's original
            // entity AABB. Flexi shapes replace block collision only.
            AABB vanillaBounds = entity.getBoundingBox().move(movedX, movedY, movedZ);
            for (VoxelShape obstacle : entityObstacles) {
                permitted = obstacle.collide(axis, vanillaBounds, permitted);
            }

            List<AABB> aabbs = provider.aabbsForMovement(entity, axis, requested);
            if (aabbs != null) {
                for (AABB collider : aabbs) {
                    if (collider == null) continue;
                    AABB moved = collider.move(movedX, movedY, movedZ);
                    for (VoxelShape obstacle : blockObstacles) {
                        permitted = obstacle.collide(axis, moved, permitted);
                    }
                }
            }

            List<ConvexMeshCollider> meshes = provider.collidersForMovement(entity, axis, requested);
            if (meshes != null) {
                for (ConvexMeshCollider collider : meshes) {
                    if (collider == null) continue;
                    Vec3[] vertices = translate(collider.copyVertices(), movedX, movedY, movedZ);
                    List<Vec3> separatingAxes = collider.separatingAxes();
                    for (VoxelShape obstacle : blockObstacles) {
                        for (AABB box : obstacle.toAabbs()) {
                            // Contact with the supporting floor must not become a
                            // horizontal wall when animated vertices dip below the feet.
                            if (axis != Direction.Axis.Y && box.maxY <= entity.position().y + CONTACT_EPSILON) continue;
                            if (!collider.bounds().move(movedX, movedY, movedZ).intersects(box)) continue;
                            double previous = permitted;
                            permitted = clipAgainstBox(vertices, separatingAxes, box, axis, permitted);
                            if (collider.owner() != null && permitted != previous) {
                                AABB contactBounds = collider.bounds().move(movedX, movedY, movedZ);
                                Vec3 point = new Vec3(
                                    (contactBounds.minX + contactBounds.maxX) * 0.5,
                                    axis == Direction.Axis.Y ? box.maxY : contactBounds.minY,
                                    (contactBounds.minZ + contactBounds.maxZ) * 0.5);
                                Vec3 normal = switch (axis) {
                                    case X -> new Vec3(requested > 0 ? -1 : 1, 0, 0);
                                    case Y -> new Vec3(0, requested > 0 ? -1 : 1, 0);
                                    case Z -> new Vec3(0, 0, requested > 0 ? -1 : 1);
                                };
                                SegmentColliderContacts.record(entity.getUUID(), collider.owner(),
                                    point, normal, Math.abs(permitted - previous));
                            }
                        }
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

        AABB bounds = allBounds(provider.aabbColliders(entity), provider.colliders(entity));
        if (bounds == null) return clipped;

        // Gather the same block/entity obstacles that the custom movement pass
        // can hit, extending upward by the allowed step height.
        Vec3 horizontalAndStep = new Vec3(movement.x, stepHeight, movement.z);
        Iterable<VoxelShape> obstacles = level.getBlockCollisions(entity,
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
        AABB supportAabb = provider.supportAabb(entity);
        if (supportAabb != null) return hasBlockSupport(entity, supportAabb, supportDistance);
        List<ConvexMeshCollider> colliders = provider.collidersForMovement(entity, Direction.Axis.Y, -supportDistance);
        if (colliders == null || colliders.isEmpty()) return false;
        // Providers put their dedicated ground-support collider first for downward movement.
        ConvexMeshCollider support = colliders.get(0);
        if (support == null) return false;
        return hasBlockSupport(entity, support.bounds(), supportDistance);
    }

    private static boolean hasBlockSupport(Entity entity, AABB bounds, double supportDistance) {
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

    private static AABB allBounds(List<AABB> aabbs, List<ConvexMeshCollider> meshes) {
        AABB bounds = null;
        if (aabbs != null) {
            for (AABB collider : aabbs) {
                if (collider != null) bounds = bounds == null ? collider : bounds.minmax(collider);
            }
        }
        if (meshes != null) {
            for (ConvexMeshCollider collider : meshes) {
                if (collider != null) {
                    AABB colliderBounds = collider.bounds();
                    bounds = bounds == null ? colliderBounds : bounds.minmax(colliderBounds);
                }
            }
        }
        return bounds;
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

    private static boolean intersectsBox(Vec3[] vertices, List<Vec3> axes, AABB box) {
        for (Vec3 axis : axes) {
            double meshMin = Double.POSITIVE_INFINITY;
            double meshMax = Double.NEGATIVE_INFINITY;
            for (Vec3 vertex : vertices) {
                double projection = vertex.dot(axis);
                meshMin = Math.min(meshMin, projection);
                meshMax = Math.max(meshMax, projection);
            }
            if (meshMax <= projectBoxMin(box, axis) + EPSILON
                    || meshMin >= projectBoxMax(box, axis) - EPSILON) return false;
        }
        return true;
    }

    static List<Vec3> separatingAxes(Vec3[] vertices) {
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

    private static double component(Vec3 vector, Direction.Axis movementAxis) {
        return switch (movementAxis) {
            case X -> vector.x;
            case Y -> vector.y;
            case Z -> vector.z;
        };
    }
}
