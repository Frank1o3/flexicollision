package com.frank1o3.flexicollision.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Set;

/** Emits one INFO log for each FlexiCollision mixin application attempt and success. */
public final class FlexiCollisionMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("flexicollision");

    @Override
    public void onLoad(String mixinPackage) {
        LOGGER.info("Mixin config active: {}", mixinPackage);
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName,
            IMixinInfo mixinInfo) {
        LOGGER.info("Applying mixin {} to {}", mixinClassName, targetClassName);
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName,
            IMixinInfo mixinInfo) {
        LOGGER.info("Applied mixin {} to {}", mixinClassName, targetClassName);
    }
}
