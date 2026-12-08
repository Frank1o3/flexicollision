package com.frank1o3.flexicollision.client.render;

import net.minecraft.client.model.player.PlayerModel;

import java.util.Map;
import java.util.WeakHashMap;

/** Current player identity and render origin for each reused vanilla player model. */
public final class PlayerModelPoseStore {
    private static final Map<PlayerModel, PlayerRenderContext> CONTEXTS = new WeakHashMap<>();

    private PlayerModelPoseStore() { }

    public static synchronized void update(PlayerModel model, PlayerRenderContext context) {
        if (context == null) CONTEXTS.remove(model);
        else CONTEXTS.put(model, context);
    }

    public static synchronized PlayerRenderContext get(PlayerModel model) {
        return CONTEXTS.get(model);
    }
}
