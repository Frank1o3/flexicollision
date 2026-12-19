package com.frank1o3.flexicollision.api;

import com.frank1o3.flexicollision.collision.ColliderProvider;
import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.DeformableColliderStore;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.collision.SegmentedColliderStore;
import com.frank1o3.flexicollision.collision.SegmentColliderContacts;
import com.frank1o3.flexicollision.collision.PlayerBodyColliderProvider;
import java.util.List;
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

    /** Returns whether FlexiCollision uses captured animated poses for its built-in body AABBs. */
    public static boolean isDeformable() {
        return ColliderSettings.deformable();
    }

    /** Sets the server's manual enable preference; active integration requests can keep Flexi enabled. */
    public static void setEnabled(MinecraftServer server, boolean enabled) {
        FlexiCollisionNetworking.setEnabled(server, enabled);
    }

    /** Sets the server's global built-in pose-capture mode; supplied mesh colliders remain independent. */
    public static void setDeformable(MinecraftServer server, boolean deformable) {
        FlexiCollisionNetworking.setDeformable(server, deformable);
    }

    /** Enables or disables FlexiCollision for one player while keeping other players unchanged. */
    public static void setPlayerCollisionEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        FlexiCollisionNetworking.setPlayerCollisionEnabled(server, playerId, enabled);
    }

    /** @deprecated Use the integration-ID overload when multiple integrations may share a player. */
    @Deprecated
    public static void setPlayerIntegrationEnabled(MinecraftServer server, UUID playerId, boolean enabled) {
        FlexiCollisionNetworking.setPlayerIntegrationEnabled(server, playerId, enabled);
    }

    /** Requests FlexiCollision movement handling under a stable ID without changing global deformable mode. */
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
     * Supplies seven yaw-local support/body AABBs. Values are
     * minX/minY/minZ/maxX/maxY/maxZ in blocks relative to the player's feet.
     * Pass an empty array to clear the integration data and use FlexiCollision's
     * captured model parts. Deformable attachments should use
     * {@link #updateDeformableColliders(UUID, float[], float[])}.
     */
    public static void updateSupplementalBoxes(UUID playerId, float[] boxes) {
        SupplementalColliderStore.update(playerId, boxes);
    }

    /**
     * Supplies one player-relative deformable convex point cloud per side, independently
     * of the global deformable pose-capture setting. Each
     * array is xyz triples in blocks relative to the player's feet; pass an
     * empty array to clear that side. The owning client publishes changes to
     * its server through FlexiCollision's collider payload.
     */
    public static void updateDeformableColliders(UUID playerId, float[] leftVertices, float[] rightVertices) {
        DeformableColliderStore.update(playerId, leftVertices, rightVertices);
    }

	/** Registers one of the eight default articulated limb deformables by segment ownership. */
	public static void updateSegmentedCollider(UUID playerId, SegmentedColliderStore.LimbSegment segment,
			float[] vertices) {
		SegmentedColliderStore.update(playerId, segment, vertices);
	}

	/** Clears all articulated limb ownership for a player. */
	public static void clearSegmentedColliders(UUID playerId) {
		SegmentedColliderStore.remove(playerId);
	}

	/** Registers the player provider for segmented Frankly Animations colliders without enabling global deformable mode. */
	public static void registerSegmentedPlayer(net.minecraft.server.MinecraftServer server,
		    net.minecraft.server.level.ServerPlayer player) {
		if (server == null || player == null) return;
		FlexiColliderRegistry.register(player, PlayerBodyColliderProvider.INSTANCE);
	}

	/** Removes only this player's provider registration. */
	public static void unregisterSegmentedPlayer(net.minecraft.world.entity.Entity player) {
		FlexiColliderRegistry.unregister(player);
	}

	public static List<SegmentColliderContacts.Contact> segmentContacts(UUID playerId) {
		return SegmentColliderContacts.get(playerId);
	}
}
