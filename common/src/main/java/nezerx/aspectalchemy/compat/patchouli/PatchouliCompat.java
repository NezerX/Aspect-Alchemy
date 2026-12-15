package nezerx.aspectalchemy.compat.patchouli;

import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import vazkii.patchouli.api.PatchouliAPI;

/**
 * Isolated wrapper for Patchouli API calls so the common module does not classload
 * {@link PatchouliAPI} when Patchouli is not installed.
 */
public final class PatchouliCompat {
    private PatchouliCompat() {}

    public static void openBook(ResourceLocation bookId) {
        try {
            var api = PatchouliAPI.get();
            if (api.isStub()) {
                AspectAlchemyMod.LOGGER.warn("Patchouli API is stubbed; cannot open guide book {}", bookId);
                return;
            }
            api.openBookGUI(bookId);
        } catch (Exception e) {
            AspectAlchemyMod.LOGGER.error("Failed to open Patchouli guide book {}", bookId, e);
        }
    }
}
