package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.ConvexMovementSolver;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.MovementCollisionDiagnostics;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes the server's floating check use Flexi's ground-support collider. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerMovementSupportMixin {
    @Inject(method = "noBlocksAround(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void flexicollision$checkCustomGroundSupport(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!ColliderSettings.enabled()) return;
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        cir.setReturnValue(!ConvexMovementSolver.hasBlockSupport(entity, provider, 0.55));
    }

    @Inject(method = "isEntityCollidingWithAnythingNew(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;DDD)Z",
            at = @At("HEAD"), cancellable = true)
    private void flexicollision$validatePacketAgainstCustomColliders(LevelReader level, Entity entity,
            AABB oldBounds, double newX, double newY, double newZ, CallbackInfoReturnable<Boolean> cir) {
        if (!ColliderSettings.enabled()) return;
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        Vec3 movement = new Vec3(newX - entity.getX(), newY - entity.getY(), newZ - entity.getZ());
        boolean colliding = ConvexMovementSolver.collidesAtNewPosition(entity, level, provider, movement);
        MovementCollisionDiagnostics.recordPacketValidation(entity, colliding);
        cir.setReturnValue(colliding);
    }
}
