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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class FlexiCollisionNetworking {
    private FlexiCollisionNetworking() { }

    public static void registerCommon() {
        PayloadTypeRegistry.clientboundPlay().register(ColliderConfigPayload.TYPE, ColliderConfigPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PlayerPartPosePayload.TYPE, PlayerPartPosePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SupplementalColliderPayload.TYPE, SupplementalColliderPayload.CODEC);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            player.refreshDimensions();
            if (ColliderSettings.enabled()) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
            sendConfig(player);
            for (ServerPlayer other : PlayerLookup.all(server)) {
                float[] pose = PlayerPartPoseStore.get(other.getUUID());
                if (pose != null && other != player) ServerPlayNetworking.send(player, new PlayerPartPosePayload(other.getUUID(), pose));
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
        });

        ServerPlayNetworking.registerGlobalReceiver(PlayerPartPosePayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (!sender.getUUID().equals(payload.playerId())) return;
            float[] pose = payload.values();
            if (!PlayerPartPoseStore.valid(pose)) return;
            PlayerPartPoseStore.update(sender.getUUID(), pose);
            PlayerPartPosePayload relayed = new PlayerPartPosePayload(sender.getUUID(), pose);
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
        ColliderSettings.apply(enabled, ColliderSettings.rootScale(), ColliderSettings.deformable());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.refreshDimensions();
            if (enabled) FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
            else FlexiColliderRegistry.unregister(player);
            sendConfig(player);
        }
    }

    public static void setRootScale(MinecraftServer server, float scale) {
        ColliderSettings.apply(ColliderSettings.enabled(), scale, ColliderSettings.deformable());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendConfig(player);
    }

    public static void setDeformable(MinecraftServer server, boolean deformable) {
        ColliderSettings.apply(ColliderSettings.enabled(), ColliderSettings.rootScale(), deformable);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendConfig(player);
    }

    private static void sendConfig(ServerPlayer player) {
        ServerPlayNetworking.send(player, new ColliderConfigPayload(ColliderSettings.enabled(),
                ColliderSettings.rootScale(), ColliderSettings.deformable()));
    }
}
