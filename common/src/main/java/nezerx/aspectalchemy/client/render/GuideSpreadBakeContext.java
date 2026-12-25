package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-common active target context used strictly while {@code GuideSpreadBakery} runs its
 * dedicated {@code GuiRenderer} to bake a Modonomicon spread into an offscreen {@link RenderTarget}.
 */
public final class GuideSpreadBakeContext {
    private static @Nullable RenderTarget activeTarget = null;
    private static float activeLogicalWidth = 0.0F;
    private static float activeLogicalHeight = 0.0F;
    private static int activeGuiScale = 0;

    private GuideSpreadBakeContext() {}

    public static void begin(RenderTarget target, float logicalWidth, float logicalHeight, int guiScale) {
        activeTarget = target;
        activeLogicalWidth = logicalWidth;
        activeLogicalHeight = logicalHeight;
        activeGuiScale = Math.max(1, guiScale);
    }

    public static void end() {
        activeTarget = null;
        activeLogicalWidth = 0.0F;
        activeLogicalHeight = 0.0F;
        activeGuiScale = 0;
    }

    public static boolean isActive() {
        return activeTarget != null;
    }

    public static @Nullable RenderTarget getTarget() {
        return activeTarget;
    }

    public static float getLogicalWidth() {
        return activeLogicalWidth;
    }

    public static float getLogicalHeight() {
        return activeLogicalHeight;
    }

    public static int getGuiScale() {
        return activeGuiScale;
    }
}
