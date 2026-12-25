package nezerx.aspectalchemy.client;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload.SlotEnchantment;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ClientEnchantmentPreviewCache {
    public record SlotPartition(
            @Nullable SlotEnchantment clueEntry,
            @Nullable Holder<Enchantment> vanillaClueHolder,
            int vanillaClueLevel,
            List<SlotEnchantment> extras
    ) {}
    private static int cachedContainerId = -1;
    private static List<List<SlotEnchantment>> cachedSlots = List.of();

    private ClientEnchantmentPreviewCache() {}

    public static void update(int containerId, List<List<SlotEnchantment>> slots) {
        cachedContainerId = containerId;
        cachedSlots = slots != null ? List.copyOf(slots) : List.of();
    }

    public static List<SlotEnchantment> getSlot(int containerId, int slotIndex) {
        if (containerId != cachedContainerId || slotIndex < 0 || slotIndex >= cachedSlots.size()) {
            return List.of();
        }
        return cachedSlots.get(slotIndex);
    }

    public static boolean matches(int containerId) {
        return containerId == cachedContainerId;
    }

    public static void clear() {
        cachedContainerId = -1;
        cachedSlots = List.of();
    }
}
