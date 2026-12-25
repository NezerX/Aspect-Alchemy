package nezerx.aspectalchemy.client;

import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class ClientDiscoveryCache {
    private static final Set<DiscoveryKey> DISCOVERED = new HashSet<>();
    private static final Set<ResourceLocation> UNSEEN_ITEMS = new HashSet<>();
    private static int version = 0;
    private static @Nullable Consumer<List<DiscoveryKey>> newDiscoveryListener;

    private ClientDiscoveryCache() {}

    public static int getVersion() {
        return version;
    }

    public static void setNewDiscoveryListener(@Nullable Consumer<List<DiscoveryKey>> listener) {
        newDiscoveryListener = listener;
    }

    public static void replaceAll(Collection<DiscoveryKey> entries) {
        DISCOVERED.clear();
        DISCOVERED.addAll(entries);
        UNSEEN_ITEMS.clear();
        version++;
    }

    public static void addAll(Collection<DiscoveryKey> entries) {
        if (entries.isEmpty()) return;
        List<DiscoveryKey> newlyAdded = new ArrayList<>();
        for (DiscoveryKey entry : entries) {
            if (DISCOVERED.add(entry)) {
                newlyAdded.add(entry);
                UNSEEN_ITEMS.add(entry.itemId());
            }
        }
        if (!newlyAdded.isEmpty()) {
            version++;
            if (newDiscoveryListener != null) {
                newDiscoveryListener.accept(newlyAdded);
            }
        }
    }

    public static boolean isDiscovered(ResourceLocation itemId, ResourceLocation effectId) {
        return DISCOVERED.contains(new DiscoveryKey(itemId, effectId));
    }

    public static boolean isUnseen(ResourceLocation itemId) {
        return UNSEEN_ITEMS.contains(itemId);
    }

    public static void markSeen(ResourceLocation itemId) {
        UNSEEN_ITEMS.remove(itemId);
    }

    public static void clear() {
        DISCOVERED.clear();
        UNSEEN_ITEMS.clear();
        version++;
    }
}
