package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.ConvexMeshCollider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** Adds model-part ray hits to Minecraft's normal entity targeting query. */
@Mixin(ProjectileUtil.class)
abstract class EntityPartHitMixin {
    @Inject(method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At("RETURN"))
    private static void flexicollision$checkPartMeshes(Level level, Entity source, Vec3 start, Vec3 end,
            AABB searchBox, Predicate<Entity> predicate, float margin,
            CallbackInfoReturnable<EntityHitResult> cir) {
        EntityHitResult vanilla = cir.getReturnValue();
        double nearest = Double.POSITIVE_INFINITY;
        EntityHitResult custom = null;
        for (Entity target : level.getEntities(source, searchBox, predicate)) {
            ColliderProvider provider = FlexiColliderRegistry.get(target);
            if (provider == null) continue;
            for (ConvexMeshCollider collider : provider.hitColliders(target)) {
                if (collider == null || !collider.bounds().inflate(margin).intersects(searchBox)) continue;
                var hit = collider.raycast(start, end);
                if (hit.isEmpty()) continue;
                double distance = start.distanceToSqr(hit.get());
                if (distance < nearest) {
                    nearest = distance;
                    custom = new EntityHitResult(target, hit.get());
                }
            }
        }
        if (custom == null) return;
        // A registered player's rendered body parts define the hit surface. The
        // vanilla full-body box remains available as a fallback if the ray misses.
        if (vanilla == null || custom.getEntity() == vanilla.getEntity()
                || nearest < start.distanceToSqr(vanilla.getLocation())) {
            cir.setReturnValue(custom);
        }
    }
}
