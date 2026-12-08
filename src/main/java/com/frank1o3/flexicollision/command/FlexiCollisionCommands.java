package com.frank1o3.flexicollision.command;

import com.frank1o3.flexicollision.collision.ColliderSettings;
import com.frank1o3.flexicollision.network.FlexiCollisionNetworking;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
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
                .then(Commands.literal("on").executes(context -> {
                    FlexiCollisionNetworking.setEnabled(context.getSource().getServer(), true);
                    context.getSource().sendSuccess(() -> Component.literal("FlexiCollision body colliders on."), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(context -> {
                    FlexiCollisionNetworking.setEnabled(context.getSource().getServer(), false);
                    context.getSource().sendSuccess(() -> Component.literal("FlexiCollision body colliders off."), true);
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
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "FlexiCollision static reference colliders on."), true);
                            return 1;
                        })))
                .then(Commands.literal("root-scale")
                        .then(Commands.argument("scale", FloatArgumentType.floatArg(0.05f, 1.0f))
                                .executes(context -> {
                                    float scale = FloatArgumentType.getFloat(context, "scale");
                                    FlexiCollisionNetworking.setRootScale(context.getSource().getServer(), scale);
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "FlexiCollision foot support scale set to " + scale + "."), true);
                                    return 1;
                                }))));
    }
}
