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
            int fallbackWaterColor,
            long gameTime
    ) {
        int cleanTarget = targetRgb & 0x00FFFFFF;
        Map<BlockPos, DyeTransition> byPos = DYE_TRANSITIONS.get(dimension);
        if (byPos == null) {
            return cleanTarget;
        }
        DyeTransition transition = byPos.get(pos);
        if (transition == null) {
            return cleanTarget;
        }
        long elapsed = gameTime - transition.startGameTime();
        if (elapsed >= DYE_TRANSITION_TICKS || elapsed < 0L) {
            byPos.remove(pos);
            if (byPos.isEmpty()) {
                DYE_TRANSITIONS.remove(dimension);
            }
            return transition.targetRgb();
        }
        int start = transition.startRgb() >= 0 ? transition.startRgb() : (fallbackWaterColor & 0x00FFFFFF);
        float progress = (float) elapsed / DYE_TRANSITION_TICKS;
        return CauldronState.lerpColor(start, transition.targetRgb(), progress);
    }

    public static List<BlockPos> getActiveTransitionPositions(ResourceLocation dimension, long gameTime) {
        Map<BlockPos, DyeTransition> byPos = DYE_TRANSITIONS.get(dimension);
        if (byPos == null || byPos.isEmpty()) {
            return List.of();
        }
        List<BlockPos> active = new ArrayList<>(byPos.size());
        Iterator<Map.Entry<BlockPos, DyeTransition>> it = byPos.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, DyeTransition> entry = it.next();
            long elapsed = gameTime - entry.getValue().startGameTime();
            active.add(entry.getKey());
            if (elapsed >= DYE_TRANSITION_TICKS || elapsed < 0L) {
                it.remove();
            }
        }
        if (byPos.isEmpty()) {
            DYE_TRANSITIONS.remove(dimension);
        }
        return active;
    }

    public static void applySync(
            ResourceLocation dimension,
            boolean fullSync,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        List<BlockPos> changed = new ArrayList<>(updates.size() + removals.size());
        if (fullSync) {
            DYE_TRANSITIONS.remove(dimension);
            Map<BlockPos, CauldronVisualState> previous = CACHE.put(dimension, new HashMap<>(updates));
            if (previous != null) {
                changed.addAll(previous.keySet());
            }
            changed.addAll(updates.keySet());
        } else {
            long now = currentGameTime(dimension);
            Map<BlockPos, CauldronVisualState> byPos = CACHE.computeIfAbsent(dimension, d -> new HashMap<>());
            for (Map.Entry<BlockPos, CauldronVisualState> entry : updates.entrySet()) {
                BlockPos immutable = entry.getKey().immutable();
                CauldronVisualState next = entry.getValue();
                CauldronVisualState previous = byPos.put(immutable, next);
                recordDyeTransition(dimension, immutable, previous, next, now);
                changed.add(immutable);
            }
            Map<BlockPos, DyeTransition> transitions = DYE_TRANSITIONS.get(dimension);
            for (BlockPos pos : removals) {
                if (byPos.remove(pos) != null) {
                    changed.add(pos);
                }
                if (transitions != null) {
                    transitions.remove(pos);
                }
            }
            if (transitions != null && transitions.isEmpty()) {
                DYE_TRANSITIONS.remove(dimension);
            }
            if (byPos.isEmpty()) {
                CACHE.remove(dimension);
            }
        }

        if (dirtyListener != null && !changed.isEmpty()) {
            dirtyListener.accept(dimension, changed);
        }
    }

    private static void recordDyeTransition(
            ResourceLocation dimension,
            BlockPos pos,
            @Nullable CauldronVisualState previous,
            CauldronVisualState next,
            long now
    ) {
        if (!next.hasLoadedDye() || now < 0L) {
            Map<BlockPos, DyeTransition> transitions = DYE_TRANSITIONS.get(dimension);
            if (transitions != null) {
                transitions.remove(pos);
                if (transitions.isEmpty()) {
                    DYE_TRANSITIONS.remove(dimension);
                }
            }
            return;
        }
        int targetRgb = next.waterColor() & 0x00FFFFFF;
        if (previous != null && previous.hasLoadedDye() && (previous.waterColor() & 0x00FFFFFF) == targetRgb) {
            return;
        }
        int startRgb = -1;
        if (previous != null && previous.hasLoadedDye()) {
            startRgb = resolveDyeColor(dimension, pos, previous.waterColor(), -1, now);
        }
        DYE_TRANSITIONS
                .computeIfAbsent(dimension, d -> new HashMap<>())
                .put(pos, new DyeTransition(startRgb, targetRgb, now));
    }

    public static void clear() {
        CACHE.clear();
        DYE_TRANSITIONS.clear();
    }
}
