package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ConvexMovementSolver;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes the server's floating check use Flexi's ground-support collider. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerMovementSupportMixin {
    @Inject(method = "noBlocksAround(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void flexicollision$checkCustomGroundSupport(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        ColliderProvider provider = FlexiColliderRegistry.get(entity);
        if (provider == null) return;
        cir.setReturnValue(!ConvexMovementSolver.hasBlockSupport(entity, provider, 0.55));
    }
}
