package com.frank1o3.flexicollision.client;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.network.ColliderConfigPayload;
import com.frank1o3.flexicollision.network.DeformableColliderPayload;
import com.frank1o3.flexicollision.network.PlayerColliderTogglePayload;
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
		ClientPlayNetworking.registerGlobalReceiver(PlayerColliderTogglePayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					FlexiColliderRegistry.setPlayerEnabled(payload.playerId(), payload.enabled());
					var level = context.client().level;
					if (level == null) return;
					var player = level.getPlayerByUUID(payload.playerId());
					if (player == null) return;
					if (payload.enabled() && ColliderSettings.enabled()) {
						FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
					} else {
						FlexiColliderRegistry.unregister(player);
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(ColliderConfigPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					Minecraft client = context.client();
					ColliderSettings.apply(payload.enabled(), payload.rootScale(), payload.deformable());
					if (client.level == null) return;
					for (var player : client.level.players()) {
						if (payload.enabled() && FlexiColliderRegistry.isPlayerEnabled(player.getUUID())) {
							FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
						}
						else FlexiColliderRegistry.unregister(player);
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) ->
				context.client().execute(() -> PlayerPartPoseStore.updatePartial(
						payload.playerId(), payload.values(), payload.partMask())));
		ClientPlayNetworking.registerGlobalReceiver(SupplementalColliderPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SupplementalColliderStore.update(payload.playerId(), payload.boxes())));
		ClientPlayNetworking.registerGlobalReceiver(DeformableColliderPayload.TYPE, (payload, context) ->
				context.client().execute(() -> DeformableColliderStore.update(
						payload.playerId(), payload.left(), payload.right())));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null || !ColliderSettings.enabled()) return;
			for (var player : client.level.players()) {
				if (FlexiColliderRegistry.isPlayerEnabled(player.getUUID())) {
					FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
				} else {
					FlexiColliderRegistry.unregister(player);
				}
			}
			if (client.player == null || !ClientPlayNetworking.canSend(PlayerPartPosePayload.TYPE)) return;
			float[] pose = PlayerPartPoseStore.getSnapshot(client.player.getUUID());
			if (pose != null) ClientPlayNetworking.send(new PlayerPartPosePayload(
					client.player.getUUID(), PlayerPartPoseStore.partMask(client.player.getUUID()), pose));
			if (ClientPlayNetworking.canSend(SupplementalColliderPayload.TYPE)) {
				float[] boxes = SupplementalColliderStore.get(client.player.getUUID());
				if (boxes != null) ClientPlayNetworking.send(new SupplementalColliderPayload(client.player.getUUID(), boxes));
			}
			if (ClientPlayNetworking.canSend(DeformableColliderPayload.TYPE)) {
				DeformableColliderStore.MeshPair meshes = DeformableColliderStore.get(client.player.getUUID());
				if (meshes != null) ClientPlayNetworking.send(new DeformableColliderPayload(
						client.player.getUUID(), meshes.left(), meshes.right()));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FlexiColliderRegistry.clear();
			PlayerPartPoseStore.clear();
			SupplementalColliderStore.clear();
			DeformableColliderStore.clear();
			PlayerBodyColliderProvider.clearCachedMeshes();
			ColliderSettings.apply(false, 0.5f, false);
		});
	}
}
