package com.frank1o3.flexicollision.api;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.network.FlexiCollisionNetworking;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** Optional-mod integration surface for supplying articulated player collision poses. */
public final class FlexiCollisionApi {
    private FlexiCollisionApi() { }

    public enum PlayerPart {
        TORSO(0), HEAD(1), LEFT_ARM(2), RIGHT_ARM(3), LEFT_LEG(4), RIGHT_LEG(5);

        private final int index;

        PlayerPart(int index) { this.index = index; }
    }

    /** Returns whether FlexiCollision's custom collision mode is active. */
    public static boolean isEnabled() {
        return ColliderSettings.enabled();
    }

    /** Returns whether the active collider mode uses deformable provider data. */
    public static boolean isDeformable() {
        return ColliderSettings.deformable();
    }

    /** Sets the server's manual enable preference; active integration requests can keep Flexi enabled. */
    public static void setEnabled(MinecraftServer server, boolean enabled) {
        FlexiCollisionNetworking.setEnabled(server, enabled);
    }

    /** Sets the server's manual deformable preference; active integration requests can require deformable mode. */
    public static void setDeformable(MinecraftServer server, boolean deformable) {
        FlexiCollisionNetworking.setDeformable(server, deformable);
    }

    /** @deprecated Use the integration-ID overload when multiple integrations may share a player. */
    @Deprecated
    public static void setPlayerIntegrationEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        FlexiCollisionNetworking.setPlayerIntegrationEnabled(server, playerId, enabled);
    }

    /** Requests deformable collisions under a stable integration ID, independently of other integrations. */
    public static void setPlayerIntegrationEnabled(MinecraftServer server, String integrationId,
            UUID playerId, boolean enabled) {
        FlexiCollisionNetworking.setPlayerIntegrationEnabled(server, integrationId, playerId, enabled);
    }

    /** Registers a custom world-space collider provider for an entity. */
    public static void registerProvider(net.minecraft.world.entity.Entity entity, ColliderProvider provider) {
        FlexiColliderRegistry.register(entity, provider);
    }

    /** Removes a previously registered custom provider. */
    public static void unregisterProvider(net.minecraft.world.entity.Entity entity) {
        FlexiColliderRegistry.unregister(entity);
    }

    /**
     * Supplies eight yaw-local vertices for one animated player part. Each value
     * is an x/y/z triple in blocks relative to the player's feet position.
     */
    public static void updatePlayerPart(UUID playerId, PlayerPart part, float[] vertices) {
        if (part == null) return;
        PlayerPartPoseStore.updatePart(playerId, part.index, vertices);
    }

    /** Clears captured articulated geometry for a player. */
    public static void clearPlayerPose(UUID playerId) {
        PlayerPartPoseStore.remove(playerId);
    }

    /**
     * Supplies seven yaw-local core/body AABBs, optionally followed by ten
     * deformable breast-layer AABBs. Values are minX/minY/minZ/maxX/maxY/maxZ
     * in blocks relative to the player's feet. Pass an empty array to clear
     * the integration data and use FlexiCollision's captured model parts.
     */
    public static void updateSupplementalBoxes(UUID playerId, float[] boxes) {
        SupplementalColliderStore.update(playerId, boxes);
    }
}
