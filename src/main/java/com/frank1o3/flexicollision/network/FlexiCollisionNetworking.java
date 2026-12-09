package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.frank1o3.flexicollision.network.DeformableColliderPayload;
import com.frank1o3.flexicollision.network.PlayerColliderTogglePayload;

public final class FlexiCollisionNetworking {
    private static final Set<IntegrationRequest> INTEGRATION_REQUESTS = ConcurrentHashMap.newKeySet();
    private static volatile boolean manuallyEnabled;
    private static volatile boolean manuallyDeformable;

    private FlexiCollisionNetworking() { }

    public static void registerCommon() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            manuallyEnabled = false;
            manuallyDeformable = false;
            INTEGRATION_REQUESTS.clear();
            ColliderSettings.apply(false, 0.5f, false);
            FlexiColliderRegistry.clear();
            PlayerPartPoseStore.clear();
            SupplementalColliderStore.clear();
            DeformableColliderStore.clear();
            PlayerBodyColliderProvider.clearCachedMeshes();
        });
        PayloadTypeRegistry.clientboundPlay().register(ColliderConfigPayload.TYPE, ColliderConfigPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(
                PlayerColliderTogglePayload.TYPE, PlayerColliderTogglePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DeformableColliderPayload.TYPE, DeformableColliderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DeformableColliderPayload.TYPE, DeformableColliderPayload.CODEC);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            if (ColliderSettings.enabled() && FlexiColliderRegistry.isPlayerEnabled(player.getUUID())) {
                FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
            }
            sendConfig(player);
            ServerPlayNetworking.send(player, new PlayerColliderTogglePayload(player.getUUID(),
                    FlexiColliderRegistry.isPlayerEnabled(player.getUUID())));
            for (ServerPlayer other : PlayerLookup.all(server)) {
                float[] pose = PlayerPartPoseStore.getSnapshot(other.getUUID());
                int partMask = PlayerPartPoseStore.partMask(other.getUUID());
                if (pose != null && other != player) {
                    ServerPlayNetworking.send(player, new PlayerPartPosePayload(other.getUUID(), partMask, pose));
                }
                float[] boxes = SupplementalColliderStore.get(other.getUUID());
                if (boxes != null && other != player) {
                    ServerPlayNetworking.send(player, new SupplementalColliderPayload(other.getUUID(), boxes));
                }
                DeformableColliderStore.MeshPair meshes = DeformableColliderStore.get(other.getUUID());
                if (meshes != null && other != player) {
                    ServerPlayNetworking.send(player,
                            new DeformableColliderPayload(other.getUUID(), meshes.left(), meshes.right()));
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            FlexiColliderRegistry.clearPlayerState(handler.player.getUUID());
            PlayerPartPoseStore.remove(handler.player.getUUID());
            SupplementalColliderStore.remove(handler.player.getUUID());
            DeformableColliderStore.remove(handler.player.getUUID());
            PlayerBodyColliderProvider.removeCachedMeshes(handler.player.getUUID());
            INTEGRATION_REQUESTS.removeIf(request -> request.playerId().equals(handler.player.getUUID()));
            updateEffectiveSettings(server);
        });

        ServerPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            float[] pose = payload.values();
            if (!PlayerPartPoseStore.validPartial(pose, payload.partMask())) return;
            PlayerPartPoseStore.updatePartial(sender.getUUID(), pose, payload.partMask());
            PlayerPartPosePayload relayed = new PlayerPartPosePayload(sender.getUUID(), payload.partMask(), pose);
            for (ServerPlayer observer : PlayerLookup.tracking(sender)) {
                ServerPlayNetworking.send(observer, relayed);
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(SupplementalColliderPayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            float[] boxes = payload.boxes();
            if (!SupplementalColliderStore.valid(boxes)) return;
            SupplementalColliderStore.update(sender.getUUID(), boxes);
            SupplementalColliderPayload relayed = new SupplementalColliderPayload(sender.getUUID(), boxes);
            for (ServerPlayer observer : PlayerLookup.tracking(sender)) {
                ServerPlayNetworking.send(observer, relayed);
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(DeformableColliderPayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            float[] left = payload.left();
            float[] right = payload.right();
            if (!DeformableColliderStore.valid(left) || !DeformableColliderStore.valid(right)) return;
            DeformableColliderStore.update(sender.getUUID(), left, right);
            DeformableColliderPayload relayed = new DeformableColliderPayload(sender.getUUID(), left, right);
            for (ServerPlayer observer : PlayerLookup.tracking(sender)) {
                ServerPlayNetworking.send(observer, relayed);
            }
        });
    }

    public static void setEnabled(MinecraftServer server, boolean enabled) {
        manuallyEnabled = enabled;
        updateEffectiveSettings(server);
    }

    public static void setRootScale(MinecraftServer server, float scale) {
        ColliderSettings.apply(effectiveEnabled(), scale, effectiveDeformable());
        sendConfigToAll(server);
    }

    public static void setDeformable(MinecraftServer server, boolean deformable) {
        manuallyDeformable = deformable;
        updateEffectiveSettings(server);
    }

    public static void setPlayerCollisionEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        if (server == null || playerId == null) return;
        FlexiColliderRegistry.setPlayerEnabled(playerId, enabled);
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null) return;
        if (ColliderSettings.enabled() && enabled) {
            FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
        } else {
            FlexiColliderRegistry.unregister(player);
        }
        ServerPlayNetworking.send(player, new PlayerColliderTogglePayload(playerId, enabled));
    }

    /** Keeps Flexi enabled while a player integration supplies custom colliders. */
    public static void setPlayerIntegrationEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        setPlayerIntegrationEnabled(server, "legacy", playerId, enabled);
    }

    /** Keeps Flexi enabled while a named integration is active; this does not change deformable mode. */
    public static void setPlayerIntegrationEnabled(MinecraftServer server, String integrationId,
            UUID playerId, boolean enabled) {
        if (integrationId == null || integrationId.isBlank() || integrationId.length() > 64 || playerId == null) return;
        IntegrationRequest request = new IntegrationRequest(integrationId, playerId);
        if (enabled) INTEGRATION_REQUESTS.add(request);
        else INTEGRATION_REQUESTS.remove(request);
        updateEffectiveSettings(server);
    }

    private static boolean effectiveEnabled() {
        return manuallyEnabled || !INTEGRATION_REQUESTS.isEmpty();
    }

    private static boolean effectiveDeformable() {
        return manuallyDeformable;
    }

    private static void updateEffectiveSettings(MinecraftServer server) {
        boolean enabled = effectiveEnabled();
        ColliderSettings.apply(enabled, ColliderSettings.rootScale(), effectiveDeformable());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (enabled && FlexiColliderRegistry.isPlayerEnabled(player.getUUID())) {
                FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
            }
            else FlexiColliderRegistry.unregister(player);
            sendConfig(player);
        }
    }

    private static void sendConfigToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendConfig(player);
    }

    private static void sendConfig(ServerPlayer player) {
        ServerPlayNetworking.send(player, new ColliderConfigPayload(ColliderSettings.enabled(),
                ColliderSettings.rootScale(), ColliderSettings.deformable()));
    }

    private record IntegrationRequest(String integrationId, UUID playerId) { }
}
