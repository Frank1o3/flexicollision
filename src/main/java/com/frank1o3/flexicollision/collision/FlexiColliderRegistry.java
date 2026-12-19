package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Stores custom collider providers by entity UUID. */
public final class FlexiColliderRegistry {
    private static final Map<UUID, ColliderProvider> PROVIDERS = new ConcurrentHashMap<>();
    private static final Set<UUID> DISABLED_PLAYERS = ConcurrentHashMap.newKeySet();

    private FlexiColliderRegistry() { }

    public static void register(Entity entity, ColliderProvider provider) {
        if (entity == null || provider == null) throw new IllegalArgumentException("Entity and provider are required");
        PROVIDERS.put(entity.getUUID(), provider);
    }

    public static void unregister(Entity entity) {
        if (entity != null) PROVIDERS.remove(entity.getUUID());
    }

    public static ColliderProvider get(Entity entity) {
        return entity == null || !isPlayerEnabled(entity.getUUID()) ? null : PROVIDERS.get(entity.getUUID());
    }

    /** Enables or disables custom collision processing for this entity UUID. */
    public static void setPlayerEnabled(UUID playerId, boolean enabled) {
        if (playerId == null) return;
        if (enabled) DISABLED_PLAYERS.remove(playerId);
        else DISABLED_PLAYERS.add(playerId);
    }

    public static boolean isPlayerEnabled(UUID playerId) {
        return playerId != null && !DISABLED_PLAYERS.contains(playerId);
    }

    public static void clearPlayerState(UUID playerId) {
        if (playerId != null) {
            PROVIDERS.remove(playerId);
            DISABLED_PLAYERS.remove(playerId);
            MovementCollisionDiagnostics.clear(playerId);
            SegmentedColliderStore.remove(playerId);
            SegmentColliderContacts.clear(playerId);
        }
    }

    public static void clear() {
        PROVIDERS.clear();
        DISABLED_PLAYERS.clear();
        MovementCollisionDiagnostics.clear();
        SegmentedColliderStore.clear();
        SegmentColliderContacts.clear();
    }
}
