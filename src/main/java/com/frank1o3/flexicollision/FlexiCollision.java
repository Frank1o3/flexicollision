package com.frank1o3.flexicollision;

import net.fabricmc.api.ModInitializer;
import com.frank1o3.flexicollision.command.FlexiCollisionCommands;
import com.frank1o3.flexicollision.network.FlexiCollisionNetworking;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FlexiCollision implements ModInitializer {
	public static final String MOD_ID = "flexicollision";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		FlexiCollisionNetworking.registerCommon();
		FlexiCollisionCommands.register();
		LOGGER.info("FlexiCollision initialized");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
