package com.frank1o3.flexicollision.client.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.ConvexMeshCollider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
abstract class EntityHitboxDebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void flexicollision$drawPartHitboxes(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        GizmoStyle partStyle = GizmoStyle.stroke(0xFF00FFFF);
        GizmoStyle anchorStyle = GizmoStyle.stroke(0xFFFFFF00);
        GizmoStyle hitStyle = GizmoStyle.stroke(0xFFFF4040);
        for (var player : level.players()) {
            ColliderProvider provider = FlexiColliderRegistry.get(player);
            if (provider == null) continue;
            var colliders = provider.colliders(player);
            for (int i = 0; i < colliders.size(); i++) {
                ConvexMeshCollider collider = colliders.get(i);
                Gizmos.cuboid(collider.bounds(), i == 0 ? anchorStyle : partStyle);
            }
            AABB vanillaHitBounds = player.getBoundingBox();
            Gizmos.cuboid(vanillaHitBounds, hitStyle);
        }
    }
}
