package com.frank1o3.flexicollision.client;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.network.ColliderConfigPayload;
import com.frank1o3.flexicollision.network.PlayerPartPosePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public final class FlexiCollisionClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ColliderConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					Minecraft client = context.client();
					ColliderSettings.apply(payload.enabled(), payload.rootScale(), payload.deformable());
					if (client.level == null) return;
					for (var player : client.level.players()) {
						if (payload.enabled()) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
						else FlexiColliderRegistry.unregister(player);
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) ->
				context.client().execute(() -> PlayerPartPoseStore.update(payload.playerId(), payload.values())));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || !ColliderSettings.enabled()) return;
			for (var player : client.level.players()) {
				FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
			}
			if (client.player == null || !ClientPlayNetworking.canSend(PlayerPartPosePayload.TYPE)) return;
			float[] pose = PlayerPartPoseStore.get(client.player.getUUID());
			if (pose != null) ClientPlayNetworking.send(new PlayerPartPosePayload(client.player.getUUID(), pose));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FlexiColliderRegistry.clear();
			PlayerPartPoseStore.clear();
			ColliderSettings.apply(false, 0.5f, true);
		});
	}
}
