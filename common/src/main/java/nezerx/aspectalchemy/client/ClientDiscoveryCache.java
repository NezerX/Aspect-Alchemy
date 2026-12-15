package nezerx.aspectalchemy.client;

import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public final class ClientDiscoveryCache {
    private static final Set<DiscoveryKey> DISCOVERED = new HashSet<>();

    private ClientDiscoveryCache() {}

    public static void replaceAll(Collection<DiscoveryKey> entries) {
        DISCOVERED.clear();
        DISCOVERED.addAll(entries);
    }

    public static void addAll(Collection<DiscoveryKey> entries) {
        DISCOVERED.addAll(entries);
    }

    public static boolean isDiscovered(Identifier itemId, Identifier effectId) {
        return DISCOVERED.contains(new DiscoveryKey(itemId, effectId));
    }

    public static void clear() {
        DISCOVERED.clear();
    }
}
