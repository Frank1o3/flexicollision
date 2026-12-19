package com.frank1o3.flexicollision.network;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.collision.SegmentedColliderStore;
import com.frank1o3.flexicollision.collision.SegmentColliderContacts;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

public final class FlexiCollisionNetworking {
    private static final Set<IntegrationRequest> INTEGRATION_REQUESTS = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<UUID, PacketStamp> LAST_POSE_PACKETS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, PacketStamp> LAST_BOX_PACKETS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, PacketStamp> LAST_MESH_PACKETS = new ConcurrentHashMap<>();
    private static final int PACKET_THROTTLE_TICKS = 2;
    private static int cachePruneTicks;
    private static volatile boolean manuallyEnabled;
    private static volatile boolean manuallyDeformable;

    private FlexiCollisionNetworking() { }

    public static void registerCommon() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            cachePruneTicks++;
            if (cachePruneTicks < 20) return;
            cachePruneTicks = 0;
            HashSet<UUID> activeIds = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                activeIds.add(player.getUUID());
            }
            PlayerBodyColliderProvider.pruneCachedMeshes(activeIds);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            manuallyEnabled = false;
            manuallyDeformable = false;
            cachePruneTicks = 0;
            INTEGRATION_REQUESTS.clear();
            LAST_POSE_PACKETS.clear();
            LAST_BOX_PACKETS.clear();
            LAST_MESH_PACKETS.clear();
            ColliderSettings.apply(false, 0.5f, false);
            FlexiColliderRegistry.clear();
            PlayerPartPoseStore.clear();
            SupplementalColliderStore.clear();
            DeformableColliderStore.clear();
            SegmentedColliderStore.clear();
            SegmentColliderContacts.clear();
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
        PayloadTypeRegistry.clientboundPlay().register(SegmentedColliderPayload.TYPE, SegmentedColliderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SegmentedColliderPayload.TYPE, SegmentedColliderPayload.CODEC);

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
                java.util.Map<SegmentedColliderStore.LimbSegment, float[]> segments =
                    SegmentedColliderStore.get(other.getUUID());
                if (!segments.isEmpty() && other != player) {
                    ServerPlayNetworking.send(player,
                        new SegmentedColliderPayload(other.getUUID(), segments));
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            FlexiColliderRegistry.clearPlayerState(handler.player.getUUID());
            PlayerPartPoseStore.remove(handler.player.getUUID());
            SupplementalColliderStore.remove(handler.player.getUUID());
            DeformableColliderStore.remove(handler.player.getUUID());
            SegmentedColliderStore.remove(handler.player.getUUID());
            SegmentColliderContacts.clear(handler.player.getUUID());
            PlayerBodyColliderProvider.removeCachedMeshes(handler.player.getUUID());
            INTEGRATION_REQUESTS.removeIf(request -> request.playerId().equals(handler.player.getUUID()));
            LAST_POSE_PACKETS.remove(handler.player.getUUID());
            LAST_BOX_PACKETS.remove(handler.player.getUUID());
            LAST_MESH_PACKETS.remove(handler.player.getUUID());
            updateEffectiveSettings(server);
        });

        ServerPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            float[] pose = payload.values();
            if (!PlayerPartPoseStore.validPartial(pose, payload.partMask())) return;
            if (!acceptPacket(LAST_POSE_PACKETS, sender.getUUID(), sender.level().getGameTime(),
                    payload.partMask(), pose)) return;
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
            if (!acceptPacket(LAST_BOX_PACKETS, sender.getUUID(), sender.level().getGameTime(), 0, boxes)) return;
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
            float[] combined = new float[left.length + right.length + 1];
            combined[0] = left.length;
            System.arraycopy(left, 0, combined, 1, left.length);
            System.arraycopy(right, 0, combined, left.length + 1, right.length);
            if (!acceptPacket(LAST_MESH_PACKETS, sender.getUUID(), sender.level().getGameTime(), 0, combined)) return;
            DeformableColliderStore.update(sender.getUUID(), left, right);
            DeformableColliderPayload relayed = new DeformableColliderPayload(sender.getUUID(), left, right);
            for (ServerPlayer observer : PlayerLookup.tracking(sender)) {
                ServerPlayNetworking.send(observer, relayed);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(SegmentedColliderPayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            java.util.Map<SegmentedColliderStore.LimbSegment, float[]> segments = payload.segments();
            if (segments.isEmpty()) SegmentedColliderStore.remove(sender.getUUID());
            else {
                for (var entry : segments.entrySet()) {
                    if (!DeformableColliderStore.valid(entry.getValue())) return;
                    SegmentedColliderStore.update(sender.getUUID(), entry.getKey(), entry.getValue());
                }
            }
            SegmentedColliderPayload relayed = new SegmentedColliderPayload(
                sender.getUUID(), SegmentedColliderStore.get(sender.getUUID()));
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
        ServerPlayNetworking.send(player, new ColliderConfigPayload(ColliderConfigPayload.PROTOCOL_VERSION,
                ColliderSettings.enabled(),
                ColliderSettings.rootScale(), ColliderSettings.deformable()));
    }

    private static boolean acceptPacket(ConcurrentHashMap<UUID, PacketStamp> stamps, UUID playerId,
            long gameTick, int mask, float[] values) {
        int hash = 31 * mask + Arrays.hashCode(values);
        PacketStamp previous = stamps.get(playerId);
        if (previous != null
                && previous.hash() == hash
                && gameTick - previous.gameTick() < PACKET_THROTTLE_TICKS) {
            return false;
        }
        stamps.put(playerId, new PacketStamp(gameTick, hash));
        return true;
    }

    private record IntegrationRequest(String integrationId, UUID playerId) { }
    private record PacketStamp(long gameTick, int hash) { }
}
