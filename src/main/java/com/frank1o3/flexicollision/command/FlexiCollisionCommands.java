package com.frank1o3.flexicollision.command;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.collision.FlexiColliderRegistry;
import com.frank1o3.flexicollision.collision.MovementCollisionDiagnostics;
import com.frank1o3.flexicollision.collision.PlayerPartPoseStore;
import com.frank1o3.flexicollision.collision.SupplementalColliderStore;
import com.frank1o3.flexicollision.network.FlexiCollisionNetworking;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class FlexiCollisionCommands {
    private FlexiCollisionCommands() { }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("flexicollision")
                .then(Commands.literal("status").executes(context -> {
                    var entity = context.getSource().getEntity();
                    boolean providerRegistered = entity != null && FlexiColliderRegistry.get(entity) != null;
                    int integrationBoxes = entity == null ? 0 : SupplementalColliderStore.boxCount(entity.getUUID());
                    int nativeAabbs = entity == null || !providerRegistered ? 0
                            : FlexiColliderRegistry.get(entity).aabbColliders(entity).size();
                    int customMeshes = entity == null || !providerRegistered ? 0
                            : FlexiColliderRegistry.get(entity).colliders(entity).size();
                    boolean capturedPose = entity != null && PlayerPartPoseStore.hasPose(entity.getUUID());
                    int capturedParts = entity == null ? 0 : PlayerPartPoseStore.capturedPartCount(entity.getUUID());
                    String source = !providerRegistered ? "inactive"
                            : integrationBoxes >= SupplementalColliderStore.BODY_BOX_COUNT ? "integration boxes"
                            : ColliderSettings.deformable() && capturedParts > 0 ? "captured pose"
                            : ColliderSettings.deformable() ? "static fallback (pose missing)" : "static reference";
                    String message = "FlexiCollision enabled=" + ColliderSettings.enabled()
                            + ", deformable=" + ColliderSettings.deformable()
                            + ", provider=" + (providerRegistered ? "registered" : "not registered")
                            + ", source=" + source
                            + ", nativeAABBs=" + nativeAabbs
                            + ", customMeshes=" + customMeshes
                            + ", pose=" + (capturedPose ? "available" : "partial/missing")
                            + " (" + capturedParts + "/" + PlayerPartPoseStore.PART_COUNT + " parts)"
                            + ", integrationBoxes=" + integrationBoxes
                            + ", " + MovementCollisionDiagnostics.describe(entity) + ".";
                    context.getSource().sendSuccess(() -> Component.literal(message), false);
                    return 1;
                }))
                .then(Commands.literal("on").executes(context -> {
                    FlexiCollisionNetworking.setEnabled(context.getSource().getServer(), true);
                    context.getSource().sendSuccess(() -> Component.literal("FlexiCollision body colliders on."), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(context -> {
                    FlexiCollisionNetworking.setEnabled(context.getSource().getServer(), false);
                    String message = ColliderSettings.enabled()
                            ? "FlexiCollision remains on because an integration requires it."
                            : "FlexiCollision body colliders off.";
                    context.getSource().sendSuccess(() -> Component.literal(message), true);
                    return 1;
                }))
                .then(Commands.literal("deformable")
                        .then(Commands.literal("on").executes(context -> {
                            FlexiCollisionNetworking.setDeformable(context.getSource().getServer(), true);
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "FlexiCollision animated deformable colliders on."), true);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(context -> {
                            FlexiCollisionNetworking.setDeformable(context.getSource().getServer(), false);
                            String message = ColliderSettings.deformable()
                                    ? "Deformable mode remains on because FlexiCollision's global setting is active."
                                    : "FlexiCollision static reference colliders on.";
                            context.getSource().sendSuccess(() -> Component.literal(message), true);
                            return 1;
                        })))
                .then(Commands.literal("root-scale")
                        .then(Commands.literal("reset").executes(context -> {
                            FlexiCollisionNetworking.setRootScale(context.getSource().getServer(), 0.5f);
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "FlexiCollision foot support scale reset to 0.5."), true);
                            return 1;
                        }))
                        .then(Commands.literal("half").executes(context -> {
                            FlexiCollisionNetworking.setRootScale(context.getSource().getServer(), 0.5f);
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "FlexiCollision foot support scale set to 0.5."), true);
                            return 1;
                        }))
                        .then(Commands.literal("full").executes(context -> {
                            FlexiCollisionNetworking.setRootScale(context.getSource().getServer(), 1.0f);
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "FlexiCollision foot support scale set to 1.0."), true);
                            return 1;
                        }))));
    }
}
