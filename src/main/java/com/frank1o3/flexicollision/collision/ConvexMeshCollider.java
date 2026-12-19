package com.frank1o3.flexicollision.collision;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/**
 * A single convex collider described by its current world-space vertices.
 * The vertices need not be ordered or triangulated: the collision solver uses
 * their convex hull. Call {@link #updateVertices(List)} when the source mesh deforms.
 */
public final class ConvexMeshCollider {
    private volatile Vec3[] vertices;
    private volatile List<Vec3> separatingAxes;
    private volatile AABB bounds;
    private volatile String owner;

    public ConvexMeshCollider(List<Vec3> vertices) {
        if (vertices == null || vertices.size() < 4) {
            throw new IllegalArgumentException("A 3D convex collider needs at least four vertices");
        }
        this.vertices = validated(vertices);
    }

    /** Replaces the collider's current mesh points without replacing its identity. */
    public void updateVertices(List<Vec3> vertices) {
        Vec3[] next = validated(vertices);
        Vec3[] previous = this.vertices;
        if (previous == null || !sameShape(previous, next)) this.separatingAxes = null;
        this.vertices = next;
        this.bounds = null;
    }

    private static boolean sameShape(Vec3[] first, Vec3[] second) {
        if (first.length != second.length) return false;
        Vec3 firstOrigin = first[0], secondOrigin = second[0];
        for (int i = 1; i < first.length; i++) {
            Vec3 firstRelative = first[i].subtract(firstOrigin);
            Vec3 secondRelative = second[i].subtract(secondOrigin);
            if (firstRelative.distanceToSqr(secondRelative) > 1.0e-16) return false;
        }
        return true;
    }

    List<Vec3> separatingAxes() {
        List<Vec3> cached = separatingAxes;
        if (cached != null) return cached;
        synchronized (this) {
            cached = separatingAxes;
            if (cached == null) {
                cached = List.copyOf(ConvexMovementSolver.separatingAxes(vertices));
                separatingAxes = cached;
            }
        }
        return cached;
    }

    private static Vec3[] validated(List<Vec3> vertices) {
        if (vertices == null || vertices.size() < 4) {
            throw new IllegalArgumentException("A 3D convex collider needs at least four vertices");
        }
        Vec3[] points = vertices.toArray(Vec3[]::new);
        for (Vec3 vertex : points) {
            if (vertex == null || !Double.isFinite(vertex.x) || !Double.isFinite(vertex.y)
                    || !Double.isFinite(vertex.z)) {
                throw new IllegalArgumentException("Collider vertices must be finite");
            }
        }
        return points;
    }

    public List<Vec3> vertices() {
        return List.of(vertices.clone());
    }

    public AABB bounds() {
        AABB cached = bounds;
        if (cached != null) return cached;
        Vec3[] points = vertices;
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 vertex : points) {
            minX = Math.min(minX, vertex.x); minY = Math.min(minY, vertex.y); minZ = Math.min(minZ, vertex.z);
            maxX = Math.max(maxX, vertex.x); maxY = Math.max(maxY, vertex.y); maxZ = Math.max(maxZ, vertex.z);
        }
        synchronized (this) {
            cached = bounds;
            if (cached == null) {
                cached = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
                bounds = cached;
            }
        }
        return cached;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String owner() {
        return owner;
    }

    /** Returns the first intersection of a segment with this convex hull. */
    public Optional<Vec3> raycast(Vec3 start, Vec3 end) {
        Vec3[] points = vertices;
        Vec3 center = Vec3.ZERO;
        for (Vec3 vertex : points) center = center.add(vertex);
        center = center.scale(1.0 / points.length);

        Vec3 direction = end.subtract(start);
        double enter = 0.0;
        double leave = 1.0;
        boolean hasPlane = false;
        for (int i = 0; i < points.length; i++) {
            for (int j = i + 1; j < points.length; j++) {
                Vec3 first = points[j].subtract(points[i]);
                for (int k = j + 1; k < points.length; k++) {
                    Vec3 normal = first.cross(points[k].subtract(points[i]));
                    if (normal.lengthSqr() < 1.0e-12) continue;
                    boolean positive = false, negative = false;
                    for (Vec3 vertex : points) {
                        double side = vertex.subtract(points[i]).dot(normal);
                        if (side > 1.0e-8) positive = true;
                        if (side < -1.0e-8) negative = true;
                        if (positive && negative) break;
                    }
                    if (positive && negative) continue;
                    hasPlane = true;
                    if (center.subtract(points[i]).dot(normal) > 0.0) normal = normal.scale(-1.0);
                    double startSide = start.subtract(points[i]).dot(normal);
                    double speed = direction.dot(normal);
                    if (Math.abs(speed) < 1.0e-12) {
                        if (startSide > 1.0e-8) return Optional.empty();
                        continue;
                    }
                    double t = -startSide / speed;
                    if (speed < 0.0) enter = Math.max(enter, t);
                    else leave = Math.min(leave, t);
                    if (enter - leave > 1.0e-8) return Optional.empty();
                }
            }
        }
        if (!hasPlane || leave < 0.0 || enter > 1.0) return Optional.empty();
        return Optional.of(start.add(direction.scale(Math.max(0.0, enter))));
    }

    Vec3[] copyVertices() {
        return vertices.clone();
    }
}
