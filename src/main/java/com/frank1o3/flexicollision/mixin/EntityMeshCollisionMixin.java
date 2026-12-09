package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ConvexMovementSolver;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Routes registered convex meshes through the movement collision solver. */
@Mixin(value = Entity.class, priority = 1100)
abstract class EntityMeshCollisionMixin {
    @Inject(method = "collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true)
    private static void flexicollision$clipAgainstConvexMeshes(Entity entity, Vec3 movement, AABB vanillaBounds,
            Level level, List<VoxelShape> vanillaShapes, CallbackInfoReturnable<Vec3> cir) {
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        Vec3 resolved = ConvexMovementSolver.resolve(entity, movement, level, provider);
        if (resolved != null) cir.setReturnValue(resolved);
    }

    @Redirect(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;collideWithShapes(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 flexicollision$clipStepAgainstConvexMeshes(Vec3 movement, AABB vanillaBounds,
            List<VoxelShape> vanillaShapes) {
        Entity entity = (Entity) (Object) this;
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return ConvexMovementSolver.resolveAabb(movement, vanillaBounds, vanillaShapes);

        Vec3 resolved = ConvexMovementSolver.resolve(entity, movement, entity.level(), provider);
        return resolved == null ? ConvexMovementSolver.resolveAabb(movement, vanillaBounds, vanillaShapes) : resolved;
    }
}
