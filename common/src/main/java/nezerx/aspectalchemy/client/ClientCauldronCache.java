package nezerx.aspectalchemy.client;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ClientCauldronCache {
    public static final long DYE_TRANSITION_TICKS = 20L;

    private record DyeTransition(int startRgb, int targetRgb, long startGameTime) {}

    private static final Map<ResourceLocation, Map<BlockPos, CauldronVisualState>> CACHE = new HashMap<>();
    private static final Map<ResourceLocation, Map<BlockPos, DyeTransition>> DYE_TRANSITIONS = new HashMap<>();
    private static @Nullable BiConsumer<ResourceLocation, Collection<BlockPos>> dirtyListener;
    private static @Nullable Function<ResourceLocation, Long> gameTimeSupplier;

    private ClientCauldronCache() {}

    public static void setDirtyListener(@Nullable BiConsumer<ResourceLocation, Collection<BlockPos>> listener) {
        dirtyListener = listener;
    }

    public static void setGameTimeSupplier(@Nullable Function<ResourceLocation, Long> supplier) {
        gameTimeSupplier = supplier;
    }

    public static @Nullable CauldronVisualState get(ResourceLocation dimension, BlockPos pos) {
        Map<BlockPos, CauldronVisualState> byPos = CACHE.get(dimension);
        return byPos == null ? null : byPos.get(pos);
    }

    private static long currentGameTime(ResourceLocation dimension) {
        if (gameTimeSupplier != null) {
            Long time = gameTimeSupplier.apply(dimension);
            return time != null ? time : -1L;
        }
        return -1L;
    }

    public static int resolveDyeColor(
            ResourceLocation dimension,
            BlockPos pos,
            int targetRgb,
            int fallbackRgb,
            long gameTime
    ) {
        Map<BlockPos, DyeTransition> byPos = DYE_TRANSITIONS.get(dimension);
        if (byPos == null) {
            return targetRgb & 0x00FFFFFF;
        }
        DyeTransition transition = byPos.get(pos);
        if (transition == null) {
            return targetRgb & 0x00FFFFFF;
        }
        long elapsed = gameTime - transition.startGameTime();
        if (elapsed <= 0L) {
            return (transition.startRgb() >= 0 ? transition.startRgb() : fallbackRgb) & 0x00FFFFFF;
        }
        if (elapsed >= DYE_TRANSITION_TICKS) {
            return transition.targetRgb() & 0x00FFFFFF;
        }
        float progress = (float) elapsed / (float) DYE_TRANSITION_TICKS;
        int start = transition.startRgb() >= 0 ? transition.startRgb() : fallbackRgb;
        return CauldronState.lerpColor(start & 0x00FFFFFF, transition.targetRgb() & 0x00FFFFFF, progress);
    }

    public static void tickDyeTransitions(ResourceLocation dimension, long gameTime) {
        Map<BlockPos, DyeTransition> byPos = DYE_TRANSITIONS.get(dimension);
        if (byPos == null || byPos.isEmpty()) {
            return;
        }
        List<BlockPos> toRefresh = new ArrayList<>();
        Iterator<Map.Entry<BlockPos, DyeTransition>> iterator = byPos.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, DyeTransition> entry = iterator.next();
            DyeTransition transition = entry.getValue();
            long elapsed = gameTime - transition.startGameTime();
            toRefresh.add(entry.getKey());
            if (elapsed >= DYE_TRANSITION_TICKS) {
                iterator.remove();
            }
        }
        if (byPos.isEmpty()) {
            DYE_TRANSITIONS.remove(dimension);
        }
        if (dirtyListener != null && !toRefresh.isEmpty()) {
            dirtyListener.accept(dimension, toRefresh);
        }
    }

    public static void applySync(
            ResourceLocation dimension,
            boolean fullSync,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        List<BlockPos> changed = new ArrayList<>(updates.size() + removals.size());
        long now = currentGameTime(dimension);
        if (fullSync) {
            Map<BlockPos, CauldronVisualState> previous = CACHE.put(dimension, new HashMap<>(updates));
            DYE_TRANSITIONS.remove(dimension);
            if (previous != null) {
                changed.addAll(previous.keySet());
            }
            changed.addAll(updates.keySet());
        } else {
            Map<BlockPos, CauldronVisualState> byPos = CACHE.computeIfAbsent(dimension, d -> new HashMap<>());
            for (Map.Entry<BlockPos, CauldronVisualState> entry : updates.entrySet()) {
                BlockPos immutable = entry.getKey().immutable();
                CauldronVisualState prev = byPos.get(immutable);
                CauldronVisualState next = entry.getValue();
                byPos.put(immutable, next);
                changed.add(immutable);

                if (now >= 0L && next.hasLoadedDye()) {
                    int newTarget = next.waterColor() & 0x00FFFFFF;
                    boolean prevWasDye = prev != null && prev.hasLoadedDye();
                    int oldTarget = prevWasDye ? (prev.waterColor() & 0x00FFFFFF) : -1;
                    if (!prevWasDye || oldTarget != newTarget) {
                        int startRgb = prevWasDye
                                ? resolveDyeColor(dimension, immutable, oldTarget, -1, now)
                                : (prev != null && prev.hasCustomColor() ? (prev.waterColor() & 0x00FFFFFF) : -1);
                        DYE_TRANSITIONS.computeIfAbsent(dimension, d -> new HashMap<>())
                                .put(immutable, new DyeTransition(startRgb, newTarget, now));
                    }
                } else {
                    Map<BlockPos, DyeTransition> trans = DYE_TRANSITIONS.get(dimension);
                    if (trans != null) {
                        trans.remove(immutable);
                        if (trans.isEmpty()) {
                            DYE_TRANSITIONS.remove(dimension);
                        }
                    }
                }
            }
            for (BlockPos pos : removals) {
                if (byPos.remove(pos) != null) {
                    changed.add(pos);
                }
                Map<BlockPos, DyeTransition> trans = DYE_TRANSITIONS.get(dimension);
                if (trans != null) {
                    trans.remove(pos);
                    if (trans.isEmpty()) {
                        DYE_TRANSITIONS.remove(dimension);
                    }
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
        DYE_TRANSITIONS.clear();
    }
}
