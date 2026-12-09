package com.frank1o3.flexicollision.collision;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Keeps a compact per-player trace of the active movement mixin paths. */
public final class MovementCollisionDiagnostics {
    private static final ConcurrentHashMap<UUID, Stats> STATS = new ConcurrentHashMap<>();

    private MovementCollisionDiagnostics() { }

    public static void record(Entity entity, String hook, Vec3 requested, Vec3 resolved) {
        if (entity == null || entity.getUUID() == null) return;
        Stats stats = STATS.computeIfAbsent(entity.getUUID(), ignored -> new Stats());
        SideStats side = entity.level().isClientSide() ? stats.client : stats.server;
        if ("collide".equals(hook)) side.collideCalls.increment();
        else side.boundingBoxCalls.increment();
        if (requested != null && requested.lengthSqr() > 1.0e-12) {
            side.nonZeroCalls.increment();
            side.lastHook = hook;
            side.lastRequested = format(requested);
            side.lastResolved = format(resolved);
            side.lastClipped = resolved != null && !requested.equals(resolved);
            if (side.lastClipped) side.clippedCalls.increment();
        }
    }

    public static void recordPacketValidation(Entity entity, boolean colliding) {
        if (entity == null || entity.getUUID() == null) return;
        SideStats stats = STATS.computeIfAbsent(entity.getUUID(), ignored -> new Stats()).server;
        stats.packetValidationCalls.increment();
        if (colliding) stats.packetValidationCollisions.increment();
        stats.lastPacketValidation = colliding ? "custom-collision" : "clear";
    }

    public static String describe(Entity entity) {
        if (entity == null) return "movementHooks=unavailable";
        Stats stats = STATS.get(entity.getUUID());
        if (stats == null) return "movementHooks=not observed";
        return "movementHooks={client:" + describe(stats.client)
                + "; server:" + describe(stats.server)
                + ", packetValidation:" + stats.server.packetValidationCalls.sum()
                + ", packetValidationCollisions:" + stats.server.packetValidationCollisions.sum()
                + ", lastPacketValidation:" + stats.server.lastPacketValidation + "}";
    }

    private static String describe(SideStats stats) {
        return "collide:" + stats.collideCalls.sum()
                + ", box:" + stats.boundingBoxCalls.sum()
                + ", nonzero:" + stats.nonZeroCalls.sum()
                + ", clipped:" + stats.clippedCalls.sum()
                + ", last=" + stats.lastHook + " " + stats.lastRequested + " -> " + stats.lastResolved
                + (stats.lastClipped ? " (clipped)" : " (unchanged)");
    }

    public static void clear(UUID playerId) {
        if (playerId != null) STATS.remove(playerId);
    }

    public static void clear() {
        STATS.clear();
    }

    private static String format(Vec3 vector) {
        if (vector == null) return "vanilla-fallback";
        return String.format(Locale.ROOT, "(%.3f,%.3f,%.3f)", vector.x, vector.y, vector.z);
    }

    private static final class Stats {
        private final SideStats client = new SideStats();
        private final SideStats server = new SideStats();
    }

    private static final class SideStats {
        private final LongAdder collideCalls = new LongAdder();
        private final LongAdder boundingBoxCalls = new LongAdder();
        private final LongAdder nonZeroCalls = new LongAdder();
        private final LongAdder clippedCalls = new LongAdder();
        private final LongAdder packetValidationCalls = new LongAdder();
        private final LongAdder packetValidationCollisions = new LongAdder();
        private volatile String lastHook = "none";
        private volatile String lastRequested = "(none)";
        private volatile String lastResolved = "(none)";
        private volatile boolean lastClipped;
        private volatile String lastPacketValidation = "not observed";
    }
}
