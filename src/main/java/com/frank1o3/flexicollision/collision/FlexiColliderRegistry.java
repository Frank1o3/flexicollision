package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stores custom collider providers by entity UUID. */
public final class FlexiColliderRegistry {
    private static final Map<UUID, ColliderProvider> PROVIDERS = new ConcurrentHashMap<>();

    private FlexiColliderRegistry() { }

    public static void register(Entity entity, ColliderProvider provider) {
        if (entity == null || provider == null) throw new IllegalArgumentException("Entity and provider are required");
        PROVIDERS.put(entity.getUUID(), provider);
    }

    public static void unregister(Entity entity) {
        if (entity != null) PROVIDERS.remove(entity.getUUID());
    }

    public static ColliderProvider get(Entity entity) {
        return entity == null ? null : PROVIDERS.get(entity.getUUID());
    }

    public static void clear() { PROVIDERS.clear(); }
}
