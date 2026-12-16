package nezerx.aspectalchemy.data;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AspectAlchemyData {

    public record AspectEntry(Holder<MobEffect> effect, int power) {}

    private static volatile Map<Item, List<Holder<MobEffect>>> aspectMap = Map.of();
    private static volatile Map<Holder<MobEffect>, Integer> namingWeights = Map.of();
    private static volatile int generation = 0;

    private AspectAlchemyData() {}

    public static boolean hasAspects(Item item) {
        return !getEffects(item).isEmpty();
    }

    public static List<Holder<MobEffect>> getEffects(Item item) {
        return aspectMap.getOrDefault(item, List.of());
    }

    public static List<AspectEntry> getGroupedAspects(Item item) {
        List<Holder<MobEffect>> raw = getEffects(item);
        if (raw.isEmpty()) return List.of();
        Map<Holder<MobEffect>, Integer> counts = new LinkedHashMap<>();
        for (Holder<MobEffect> eff : raw) {
            counts.merge(eff, 1, Integer::sum);
        }
        List<AspectEntry> grouped = new ArrayList<>(counts.size());
        for (Map.Entry<Holder<MobEffect>, Integer> entry : counts.entrySet()) {
            grouped.add(new AspectEntry(entry.getKey(), entry.getValue()));
        }
        return grouped;
    }

    public static int getNamingWeight(Holder<MobEffect> effect) {
        return namingWeights.getOrDefault(effect, 0);
    }

    public static Map<Item, List<Holder<MobEffect>>> getAspectMap() {
        return aspectMap;
    }

    public static Map<Holder<MobEffect>, Integer> getNamingWeights() {
        return namingWeights;
    }

    public static int getGeneration() {
        return generation;
    }

    public static synchronized void replaceAll(
            Map<Item, List<Holder<MobEffect>>> newAspects,
            Map<Holder<MobEffect>, Integer> newWeights
    ) {
        Map<Item, List<Holder<MobEffect>>> immutableAspects = new LinkedHashMap<>(newAspects.size());
        for (Map.Entry<Item, List<Holder<MobEffect>>> entry : newAspects.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                immutableAspects.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
        }
        aspectMap = Collections.unmodifiableMap(immutableAspects);
        namingWeights = Collections.unmodifiableMap(new LinkedHashMap<>(newWeights));
        generation++;
    }
}
