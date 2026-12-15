package nezerx.aspectalchemy.client;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public final class ClientCauldronCache {
    private static final Map<ResourceLocation, Map<BlockPos, CauldronVisualState>> CACHE = new HashMap<>();
    private static @Nullable BiConsumer<ResourceLocation, Collection<BlockPos>> dirtyListener;

    private ClientCauldronCache() {}

    public static void setDirtyListener(@Nullable BiConsumer<ResourceLocation, Collection<BlockPos>> listener) {
        dirtyListener = listener;
    }

    public static @Nullable CauldronVisualState get(ResourceLocation dimension, BlockPos pos) {
        Map<BlockPos, CauldronVisualState> byPos = CACHE.get(dimension);
        return byPos == null ? null : byPos.get(pos);
    }

    public static void applySync(
            ResourceLocation dimension,
            boolean fullSync,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        List<BlockPos> changed = new ArrayList<>(updates.size() + removals.size());
        if (fullSync) {
            Map<BlockPos, CauldronVisualState> previous = CACHE.put(dimension, new HashMap<>(updates));
            if (previous != null) {
                changed.addAll(previous.keySet());
            }
            changed.addAll(updates.keySet());
        } else {
            Map<BlockPos, CauldronVisualState> byPos = CACHE.computeIfAbsent(dimension, d -> new HashMap<>());
            for (Map.Entry<BlockPos, CauldronVisualState> entry : updates.entrySet()) {
                BlockPos immutable = entry.getKey().immutable();
                byPos.put(immutable, entry.getValue());
                changed.add(immutable);
            }
            for (BlockPos pos : removals) {
                if (byPos.remove(pos) != null) {
                    changed.add(pos);
                }
            }
            if (byPos.isEmpty()) {
                CACHE.remove(dimension);
            }
        }

        if (dirtyListener != null && !changed.isEmpty()) {
            dirtyListener.accept(dimension, changed);
        }
    }

    public static void clear() {
        CACHE.clear();
    }
}
