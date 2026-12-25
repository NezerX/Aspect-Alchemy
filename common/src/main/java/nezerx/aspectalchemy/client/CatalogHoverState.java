package nezerx.aspectalchemy.client;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;

/**
 * Pure-common bridge exposing the currently hovered Aspect Catalog slot (stack + screen-space
 * rectangle) to optional recipe viewer integrations ({@code EMI}, {@code JEI}, {@code REI})
 * without introducing any Modonomicon or viewer imports into common code.
 * <p>
 * Tracks left and right spread halves independently so the unhovered half rendering in the same
 * frame never wipes out the hovered slot reported by the other half.
 */
public final class CatalogHoverState {
    public record HoveredSlot(ItemStack stack, int x, int y, int width, int height) {
        public HoveredSlot {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    private static WeakReference<Object> activeScreen = new WeakReference<>(null);
    private static @Nullable HoveredSlot leftSlot = null;
    private static @Nullable HoveredSlot rightSlot = null;

    private CatalogHoverState() {}

    public static void setHovered(
            Object screen,
            boolean rightHalf,
            ItemStack stack,
            int x,
            int y,
            int width,
            int height
    ) {
        if (screen == null || stack == null || stack.isEmpty()) {
            clearHalf(screen, rightHalf);
            return;
        }
        if (activeScreen.get() != screen) {
            activeScreen = new WeakReference<>(screen);
            leftSlot = null;
            rightSlot = null;
        }
        HoveredSlot slot = new HoveredSlot(stack, x, y, width, height);
        if (rightHalf) {
            rightSlot = slot;
        } else {
            leftSlot = slot;
        }
    }

    public static void clearHalf(@Nullable Object screen, boolean rightHalf) {
        if (screen != null && activeScreen.get() != screen) {
            return;
        }
        if (rightHalf) {
            rightSlot = null;
        } else {
            leftSlot = null;
        }
    }

    public static @Nullable HoveredSlot getHoveredSlot(@Nullable Object currentScreen) {
        if (currentScreen == null || activeScreen.get() != currentScreen) {
            return null;
        }
        if (leftSlot != null) {
            return leftSlot;
        }
        return rightSlot;
    }

    public static void clearAll() {
        activeScreen = new WeakReference<>(null);
        leftSlot = null;
        rightSlot = null;
    }
}
