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

import java.util.Arrays;

public final class FlexiCollisionClient implements ClientModInitializer {
	private float[] lastSentPose;
	private int lastSentPoseMask;
	private float[] lastSentBoxes;
	private float[] lastSentLeftMesh;
	private float[] lastSentRightMesh;
	private int packetThrottleTicks;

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
					if (payload.protocolVersion() != ColliderConfigPayload.PROTOCOL_VERSION) {
						ColliderSettings.apply(false, 0.5f, false);
						FlexiColliderRegistry.clear();
						return;
					}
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
			packetThrottleTicks++;
			if (packetThrottleTicks < 2) return;
			packetThrottleTicks = 0;
			if (client.player == null || !ClientPlayNetworking.canSend(PlayerPartPosePayload.TYPE)) return;
			float[] pose = PlayerPartPoseStore.getSnapshot(client.player.getUUID());
			int poseMask = PlayerPartPoseStore.partMask(client.player.getUUID());
			if (pose != null && (poseMask != lastSentPoseMask || !Arrays.equals(pose, lastSentPose))) {
				ClientPlayNetworking.send(new PlayerPartPosePayload(
						client.player.getUUID(), poseMask, pose));
				lastSentPose = pose.clone();
				lastSentPoseMask = poseMask;
			}
			if (ClientPlayNetworking.canSend(SupplementalColliderPayload.TYPE)) {
				float[] boxes = SupplementalColliderStore.get(client.player.getUUID());
				if (boxes != null && !Arrays.equals(boxes, lastSentBoxes)) {
					ClientPlayNetworking.send(new SupplementalColliderPayload(client.player.getUUID(), boxes));
					lastSentBoxes = boxes.clone();
				}
			}
			if (ClientPlayNetworking.canSend(DeformableColliderPayload.TYPE)) {
				DeformableColliderStore.MeshPair meshes = DeformableColliderStore.get(client.player.getUUID());
				if (meshes != null) {
					float[] left = meshes.left();
					float[] right = meshes.right();
					if (!Arrays.equals(left, lastSentLeftMesh) || !Arrays.equals(right, lastSentRightMesh)) {
						ClientPlayNetworking.send(new DeformableColliderPayload(
								client.player.getUUID(), left, right));
						lastSentLeftMesh = left.clone();
						lastSentRightMesh = right.clone();
					}
				}
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			FlexiColliderRegistry.clear();
			PlayerPartPoseStore.clear();
			SupplementalColliderStore.clear();
			DeformableColliderStore.clear();
			PlayerBodyColliderProvider.clearCachedMeshes();
			ColliderSettings.apply(false, 0.5f, false);
			lastSentPose = null;
			lastSentPoseMask = 0;
			lastSentBoxes = null;
			lastSentLeftMesh = null;
			lastSentRightMesh = null;
			packetThrottleTicks = 0;
		});
	}
}
