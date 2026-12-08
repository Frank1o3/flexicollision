package com.frank1o3.flexicollision.client.render;

import java.util.UUID;

public record PlayerRenderContext(UUID playerId, double x, double y, double z, float bodyYaw) { }
