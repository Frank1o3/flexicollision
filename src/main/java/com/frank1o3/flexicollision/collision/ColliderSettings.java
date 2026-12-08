package com.frank1o3.flexicollision.collision;

/** Runtime settings shared by the server movement path and client prediction. */
public final class ColliderSettings {
    private static volatile boolean enabled;
    private static volatile float rootScale = 0.5f;
    private static volatile boolean deformable = true;

    private ColliderSettings() { }

    public static boolean enabled() { return enabled; }
    public static float rootScale() { return rootScale; }
    public static boolean deformable() { return deformable; }

    public static void apply(boolean isEnabled, float scale, boolean useDeformable) {
        enabled = isEnabled;
        rootScale = Math.max(0.05f, Math.min(1.0f, scale));
        deformable = useDeformable;
    }
}
