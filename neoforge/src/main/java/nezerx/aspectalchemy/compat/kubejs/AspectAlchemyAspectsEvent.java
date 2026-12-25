package nezerx.aspectalchemy.compat.kubejs;

import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Server-script event exposed as {@code AspectAlchemyEvents.aspects(event => { ... })}.
 * All mutations are recorded into a reload-cleared list and replayed deterministically inside
 * {@link nezerx.aspectalchemy.data.AspectReloadListener}'s post-resolve hook.
 */
public class AspectAlchemyAspectsEvent implements KubeEvent {
    @FunctionalInterface
    interface Mutation {
        void apply(
                Map<Item, List<Holder<MobEffect>>> aspects,
                Map<Holder<MobEffect>, Integer> namingWeights,
                List<AlchemyEngine.OpposingPair> opposingPairs
        );
    }

    private static final List<Mutation> PENDING_MUTATIONS = new ArrayList<>();

    static void clearMutations() {
        synchronized (PENDING_MUTATIONS) {
            PENDING_MUTATIONS.clear();
        }
    }

    static void applyMutations(
            Map<Item, List<Holder<MobEffect>>> aspects,
            Map<Holder<MobEffect>, Integer> namingWeights,
            List<AlchemyEngine.OpposingPair> opposingPairs
    ) {
        List<Mutation> snapshot;
        synchronized (PENDING_MUTATIONS) {
            if (PENDING_MUTATIONS.isEmpty()) {
                return;
            }
            snapshot = List.copyOf(PENDING_MUTATIONS);
        }
        for (Mutation mutation : snapshot) {
            mutation.apply(aspects, namingWeights, opposingPairs);
        }
    }

    private static void record(Mutation mutation) {
        synchronized (PENDING_MUTATIONS) {
            PENDING_MUTATIONS.add(mutation);
        }
    }

    /**
     * Replaces aspects on an item ID (e.g. {@code "minecraft:diamond"}) or item tag
     * (must start with {@code "#"}, e.g. {@code "#c:gems/ruby"}). Duplicate effect IDs are kept.
     */
    public void set(String itemOrTag, List<String> effects) {
        List<ResourceLocation> effIds = parseEffectIds(effects);
        record((aspects, weights, pairs) -> {
            List<Holder<MobEffect>> holders = resolveEffects(effIds);
            for (Item item : resolveItems(itemOrTag)) {
                if (holders.isEmpty()) {
                    aspects.remove(item);
                } else {
                    aspects.put(item, new ArrayList<>(holders));
                }
            }
        });
    }

    /**
     * Appends aspects to an item ID or {@code #tag}. Duplicate effect IDs are preserved.
     */
    public void add(String itemOrTag, List<String> effects) {
        List<ResourceLocation> effIds = parseEffectIds(effects);
        record((aspects, weights, pairs) -> {
            List<Holder<MobEffect>> holders = resolveEffects(effIds);
            if (holders.isEmpty()) {
                return;
            }
            for (Item item : resolveItems(itemOrTag)) {
                aspects.computeIfAbsent(item, k -> new ArrayList<>()).addAll(holders);
            }
        });
    }

    /**
     * Removes all aspects from an item ID or {@code #tag}.
     */
    public void remove(String itemOrTag) {
        record((aspects, weights, pairs) -> {
            for (Item item : resolveItems(itemOrTag)) {
                aspects.remove(item);
            }
        });
    }

    /**
     * Removes matching effect ID(s) from an item ID or {@code #tag}.
     */
    public void removeEffects(String itemOrTag, List<String> effects) {
        List<ResourceLocation> effIds = parseEffectIds(effects);
        record((aspects, weights, pairs) -> {
            Set<Holder<MobEffect>> toRemove = new HashSet<>(resolveEffects(effIds));
            if (toRemove.isEmpty()) {
                return;
            }
            for (Item item : resolveItems(itemOrTag)) {
                List<Holder<MobEffect>> list = aspects.get(item);
                if (list != null) {
                    list.removeIf(toRemove::contains);
                    if (list.isEmpty()) {
                        aspects.remove(item);
                    }
                }
            }
        });
    }

    /**
     * Sets or overrides the naming weight for a {@code MobEffect} ID.
     */
    public void setNamingWeight(String effectId, int weight) {
        ResourceLocation id = parseId(effectId, "effect");
        if (id == null) {
            return;
        }
        record((aspects, weights, pairs) -> {
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(id);
            if (holder.isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect '{}' in setNamingWeight", id);
                return;
            }
            weights.put(holder.get(), weight);
        });
    }

    /**
     * Adds a symmetric opposing pair if not already present.
     */
    public void addOpposingPair(String effectA, String effectB) {
        ResourceLocation idA = parseId(effectA, "effect");
        ResourceLocation idB = parseId(effectB, "effect");
        if (idA == null || idB == null || idA.equals(idB)) {
            return;
        }
        record((aspects, weights, pairs) -> {
            if (BuiltInRegistries.MOB_EFFECT.getHolder(idA).isEmpty()
                    || BuiltInRegistries.MOB_EFFECT.getHolder(idB).isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect in addOpposingPair({}, {})", idA, idB);
                return;
            }
            for (AlchemyEngine.OpposingPair existing : pairs) {
                if (matchesSymmetric(existing, idA, idB)) {
                    return;
                }
            }
            pairs.add(new AlchemyEngine.OpposingPair(idA, idB));
        });
    }

    /**
     * Removes a matching opposing pair symmetrically.
     */
    public void removeOpposingPair(String effectA, String effectB) {
        ResourceLocation idA = parseId(effectA, "effect");
        ResourceLocation idB = parseId(effectB, "effect");
        if (idA == null || idB == null) {
            return;
        }
        record((aspects, weights, pairs) -> pairs.removeIf(p -> matchesSymmetric(p, idA, idB)));
    }

    /**
     * Clears all active opposing pairs (call before adding a custom replacement set).
     */
    public void clearOpposingPairs() {
        record((aspects, weights, pairs) -> pairs.clear());
    }

    private static boolean matchesSymmetric(AlchemyEngine.OpposingPair pair, ResourceLocation a, ResourceLocation b) {
        return (pair.first().equals(a) && pair.second().equals(b))
                || (pair.first().equals(b) && pair.second().equals(a));
    }

    private static List<ResourceLocation> parseEffectIds(Collection<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<ResourceLocation> ids = new ArrayList<>(raw.size());
        for (String s : raw) {
            ResourceLocation id = parseId(s, "effect");
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static List<Holder<MobEffect>> resolveEffects(List<ResourceLocation> ids) {
        List<Holder<MobEffect>> result = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) {
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(id);
            if (holder.isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect '{}', skipping", id);
                continue;
            }
            result.add(holder.get());
        }
        return result;
    }

    private static List<Item> resolveItems(String itemOrTag) {
        if (itemOrTag == null || itemOrTag.isBlank()) {
            return List.of();
        }
        if (itemOrTag.startsWith("#")) {
            ResourceLocation tagId = parseId(itemOrTag.substring(1), "item tag");
            if (tagId == null) {
                return List.of();
            }
            Optional<HolderSet.Named<Item>> tagSet = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tagId));
            if (tagSet.isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown or empty item tag '#{}', skipping", tagId);
                return List.of();
            }
            List<Item> items = new ArrayList<>(tagSet.get().size());
            for (Holder<Item> holder : tagSet.get()) {
                if (holder.value() != Items.AIR) {
                    items.add(holder.value());
                }
            }
            return items;
        }
        ResourceLocation itemId = parseId(itemOrTag, "item");
        if (itemId == null) {
            return List.of();
        }
        Item item = BuiltInRegistries.ITEM.get(itemId);
        if (item == Items.AIR) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown item '{}', skipping", itemId);
            return List.of();
        }
        return List.of(item);
    }

    private static ResourceLocation parseId(String raw, String kind) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(raw.trim());
        if (id == null) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Invalid {} ID '{}', skipping", kind, raw);
        }
        return id;
    }
}
