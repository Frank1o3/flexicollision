package com.frank1o3.flexicollision.client.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.ConvexMeshCollider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
abstract class EntityHitboxDebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void flexicollision$drawPartHitboxes(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level == null || !ColliderSettings.enabled()) return;
        GizmoStyle[] partStyles = {
                GizmoStyle.stroke(0xFF00FFFF), // support probe
                GizmoStyle.stroke(0xFF40E0D0), // torso
                GizmoStyle.stroke(0xFFFF4040), // head
                GizmoStyle.stroke(0xFF40FF40), // left arm
                GizmoStyle.stroke(0xFF4080FF), // right arm
                GizmoStyle.stroke(0xFFFFFF40), // left leg
                GizmoStyle.stroke(0xFFFF40FF)  // right leg
        };
        GizmoStyle anchorStyle = GizmoStyle.stroke(0xFFFFFF00);
        GizmoStyle meshStyle = GizmoStyle.stroke(0xFFFF40FF);
        for (var player : level.players()) {
            ColliderProvider provider = FlexiColliderRegistry.get(player);
            if (provider == null) continue;
            var aabbs = provider.aabbColliders(player);
            for (int i = 0; i < aabbs.size(); i++) {
                Gizmos.cuboid(aabbs.get(i), i == 0 ? anchorStyle : partStyles[Math.min(i, partStyles.length - 1)]);
            }
            for (ConvexMeshCollider collider : provider.colliders(player)) {
                Gizmos.cuboid(collider.bounds(), meshStyle);
            }
        }
    }
}
