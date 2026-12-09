package com.frank1o3.flexicollision.client.render;

import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.client.mixin.accessors.ModelPartAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.Map;

/** Captures rendered base player parts after their animation transforms are applied. */
public final class PlayerModelPartBindings {
    public static final int TORSO = 0;
    public static final int HEAD = 1;
    public static final int LEFT_ARM = 2;
    public static final int RIGHT_ARM = 3;
    public static final int LEFT_LEG = 4;
    public static final int RIGHT_LEG = 5;
    private static final Map<ModelPart, Binding> PARTS = new IdentityHashMap<>();

    private PlayerModelPartBindings() { }

    public static synchronized void attach(PlayerModel model) {
        PARTS.put(model.body, new Binding(model, TORSO));
        PARTS.put(model.head, new Binding(model, HEAD));
        PARTS.put(model.leftArm, new Binding(model, LEFT_ARM));
        PARTS.put(model.rightArm, new Binding(model, RIGHT_ARM));
        PARTS.put(model.leftLeg, new Binding(model, LEFT_LEG));
        PARTS.put(model.rightLeg, new Binding(model, RIGHT_LEG));
    }

    public static void capture(ModelPart part, com.mojang.blaze3d.vertex.PoseStack.Pose pose) {
        Binding binding;
        synchronized (PlayerModelPartBindings.class) { binding = PARTS.get(part); }
        if (binding == null) return;
        PlayerRenderContext context = PlayerModelPoseStore.get(binding.model);
        if (context == null) return;

        var cubes = ((ModelPartAccessor) (Object) part).flexicollision$cubes();
        if (cubes.isEmpty()) return;
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        var localVertices = new ArrayList<Vector3f>(8);
        for (ModelPart.Cube cube : cubes) {
            minX = Math.min(minX, cube.minX / 16.0f); minY = Math.min(minY, cube.minY / 16.0f);
            minZ = Math.min(minZ, cube.minZ / 16.0f); maxX = Math.max(maxX, cube.maxX / 16.0f);
            maxY = Math.max(maxY, cube.maxY / 16.0f); maxZ = Math.max(maxZ, cube.maxZ / 16.0f);
            for (ModelPart.Polygon polygon : cube.polygons) {
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    // ModelPart.Vertex stores pixel coordinates; its world* accessors
                    // apply Minecraft's 1/16 block conversion used by Cube.compile.
                    Vector3f point = new Vector3f(vertex.worldX(), vertex.worldY(), vertex.worldZ());
                    if (localVertices.stream().noneMatch(existing -> existing.distanceSquared(point) < 1.0e-10f)) {
                        localVertices.add(point);
                    }
                }
            }
        }
        // Vanilla player parts are cuboids and have eight unique corners. If a
        // third-party model adds multiple cubes, use the enclosing bounds until
        // its provider supplies a higher-resolution point cloud directly.
        if (localVertices.size() != PlayerPartPoseStore.VERTEX_COUNT) {
            localVertices.clear();
            for (int corner = 0; corner < 8; corner++) {
                localVertices.add(new Vector3f((corner & 1) == 0 ? minX : maxX,
                        (corner & 2) == 0 ? minY : maxY, (corner & 4) == 0 ? minZ : maxZ));
            }
        }

        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        float yaw = -context.bodyYaw() * ((float) Math.PI / 180.0f);
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        float[] vertices = new float[PlayerPartPoseStore.PART_VALUES];
        int index = 0;
        for (Vector3f localVertex : localVertices) {
            Vector3f point = pose.pose().transformPosition(new Vector3f(localVertex));
            float worldX = point.x + (float) camera.x;
            float worldY = point.y + (float) camera.y;
            float worldZ = point.z + (float) camera.z;
            float dx = worldX - (float) context.x();
            float dz = worldZ - (float) context.z();
            float localX = dx * cos - dz * sin;
            float localZ = dx * sin + dz * cos;
            // Keep the rendered coordinates in the entity-yaw-local frame.
            // The collider provider reapplies body yaw but not the model's 180-degree turn.
            vertices[index++] = localX;
            vertices[index++] = worldY - (float) context.y();
            vertices[index++] = localZ;
        }
        PlayerPartPoseStore.updatePart(context.playerId(), binding.part, vertices);
    }

    private record Binding(PlayerModel model, int part) { }
}
