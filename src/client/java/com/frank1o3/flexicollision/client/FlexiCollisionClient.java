package com.frank1o3.flexicollision.client;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.network.ColliderConfigPayload;
import com.frank1o3.flexicollision.network.PlayerPartPosePayload;
import com.frank1o3.flexicollision.network.SupplementalColliderPayload;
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
						// Integrated servers share ColliderSettings statics with the client, so the
						// enabled value may already match even though this client's cached AABB is stale.
						player.refreshDimensions();
						if (payload.enabled()) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
						else FlexiColliderRegistry.unregister(player);
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) ->
				context.client().execute(() -> PlayerPartPoseStore.update(payload.playerId(), payload.values())));
		ClientPlayNetworking.registerGlobalReceiver(SupplementalColliderPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SupplementalColliderStore.update(payload.playerId(), payload.boxes())));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || !ColliderSettings.enabled()) return;
			for (var player : client.level.players()) {
				FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
			}
			if (client.player == null || !ClientPlayNetworking.canSend(PlayerPartPosePayload.TYPE)) return;
			float[] pose = PlayerPartPoseStore.get(client.player.getUUID());
			if (pose != null) ClientPlayNetworking.send(new PlayerPartPosePayload(client.player.getUUID(), pose));
			if (ClientPlayNetworking.canSend(SupplementalColliderPayload.TYPE)) {
				float[] boxes = SupplementalColliderStore.get(client.player.getUUID());
				if (boxes != null) ClientPlayNetworking.send(new SupplementalColliderPayload(client.player.getUUID(), boxes));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FlexiColliderRegistry.clear();
			PlayerPartPoseStore.clear();
			SupplementalColliderStore.clear();
			ColliderSettings.apply(false, 0.5f, true);
		});
	}
}
