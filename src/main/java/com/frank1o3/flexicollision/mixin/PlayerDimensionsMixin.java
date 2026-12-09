package com.frank1o3.flexicollision.mixin;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps Minecraft's built-in player box from overriding Flexi's articulated colliders. */
@Mixin(LivingEntity.class)
abstract class PlayerDimensionsMixin {
    @Unique private static final float FLEXICOLLISION$VANILLA_BOX_SCALE = 0.001f;

    @Inject(method = "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            at = @At("RETURN"), cancellable = true)
    private void flexicollision$shrinkVanillaPlayerDimensions(Pose pose,
            CallbackInfoReturnable<EntityDimensions> cir) {
        if (!ColliderSettings.enabled() || !((Object) this instanceof Player)) return;

        EntityDimensions dimensions = cir.getReturnValue();
        // Keep the original eye height so shrinking the entity box does not move the camera.
        cir.setReturnValue(dimensions.scale(FLEXICOLLISION$VANILLA_BOX_SCALE,
                FLEXICOLLISION$VANILLA_BOX_SCALE).withEyeHeight(dimensions.eyeHeight()));
    }
}
