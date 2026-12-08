package com.frank1o3.flexicollision.client.mixin;

import com.frank1o3.flexicollision.client.render.PlayerModelPartBindings;
import com.frank1o3.flexicollision.client.render.PlayerModelPoseStore;
import com.frank1o3.flexicollision.client.render.PlayerRenderContext;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void flexicollision$bindPartRoles(ModelPart root, boolean slim, CallbackInfo ci) {
        PlayerModelPartBindings.attach((PlayerModel) (Object) this);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void flexicollision$setCurrentPose(AvatarRenderState state, CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        var entity = level == null ? null : level.getEntity(state.id);
        PlayerRenderContext context = entity instanceof Player player
                ? new PlayerRenderContext(player.getUUID(), state.x, state.y, state.z, state.bodyRot)
                : null;
        PlayerModelPoseStore.update((PlayerModel) (Object) this, context);
    }
}
