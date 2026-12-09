package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.collision.ColliderSettings;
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

public final class FlexiCollisionNetworking {
    private static final Set<IntegrationRequest> INTEGRATION_REQUESTS = ConcurrentHashMap.newKeySet();
    private static volatile boolean manuallyEnabled;
    private static volatile boolean manuallyDeformable = true;

    private FlexiCollisionNetworking() { }

    public static void registerCommon() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            manuallyEnabled = false;
            manuallyDeformable = true;
            INTEGRATION_REQUESTS.clear();
            ColliderSettings.apply(false, 0.5f, true);
            FlexiColliderRegistry.clear();
        });
        PayloadTypeRegistry.clientboundPlay().register(ColliderConfigPayload.TYPE, ColliderConfigPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            if (ColliderSettings.enabled()) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
            sendConfig(player);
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
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            FlexiColliderRegistry.unregister(handler.player);
            PlayerPartPoseStore.remove(handler.player.getUUID());
            SupplementalColliderStore.remove(handler.player.getUUID());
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

    /** Keeps Flexi enabled and deformable while a player integration needs articulated colliders. */
    public static void setPlayerIntegrationEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        setPlayerIntegrationEnabled(server, "legacy", playerId, enabled);
    }

    /** Keeps Flexi enabled for a player until this named integration releases its request. */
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
        return manuallyDeformable || !INTEGRATION_REQUESTS.isEmpty();
    }

    private static void updateEffectiveSettings(MinecraftServer server) {
        boolean enabled = effectiveEnabled();
        ColliderSettings.apply(enabled, ColliderSettings.rootScale(), effectiveDeformable());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (enabled) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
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
