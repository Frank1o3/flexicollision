package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.ConvexMovementSolver;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.MovementCollisionDiagnostics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Routes registered AABBs and convex meshes through the combined movement solver. */
@Mixin(value = Entity.class, priority = 1100)
abstract class EntityMeshCollisionMixin {
    @Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private void flexicollision$resolveMovementAndSteps(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        Entity entity = (Entity) (Object) this;
        if (!ColliderSettings.enabled()) return;
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        Vec3 resolved = ConvexMovementSolver.resolveWithStep(entity, movement, entity.level(), provider);
        MovementCollisionDiagnostics.record(entity, "collide", movement, resolved);
        if (resolved != null) cir.setReturnValue(resolved);
    }

    @Inject(method = "collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private static void flexicollision$clipAgainstConvexMeshes(Entity entity, Vec3 movement, AABB vanillaBounds,
            Level level, List<VoxelShape> vanillaShapes, CallbackInfoReturnable<Vec3> cir) {
        if (!ColliderSettings.enabled()) return;
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        Vec3 resolved = ConvexMovementSolver.resolve(entity, movement, level, provider);
        MovementCollisionDiagnostics.record(entity, "collideBoundingBox", movement, resolved);
        if (resolved != null) cir.setReturnValue(resolved);
    }
}
