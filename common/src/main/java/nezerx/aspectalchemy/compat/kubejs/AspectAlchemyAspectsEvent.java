package nezerx.aspectalchemy.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventJS;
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
 * KubeJS 6 server-script event exposed as {@code AspectAlchemyEvents.aspects(event => { ... })}.
 * All mutations are recorded into a reload-cleared list and replayed deterministically inside
 * {@link nezerx.aspectalchemy.data.AspectReloadListener}'s post-resolve hook after tags bind.
 */
public class AspectAlchemyAspectsEvent extends EventJS {
    @FunctionalInterface
    interface Mutation {
        void apply(
                Map<Item, List<MobEffect>> aspects,
                Map<MobEffect, Integer> namingWeights,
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
            Map<Item, List<MobEffect>> aspects,
            Map<MobEffect, Integer> namingWeights,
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
     * (must start with {@code "#"}, e.g. {@code "#forge:gems/ruby"}). Duplicate effect IDs are kept.
     */
    public void set(String itemOrTag, List<String> effects) {
        List<ResourceLocation> effIds = parseEffectIds(effects);
        record((aspects, weights, pairs) -> {
            List<MobEffect> resolved = resolveEffects(effIds);
            for (Item item : resolveItems(itemOrTag)) {
                if (resolved.isEmpty()) {
                    aspects.remove(item);
                } else {
                    aspects.put(item, new ArrayList<>(resolved));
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
            List<MobEffect> resolved = resolveEffects(effIds);
            if (resolved.isEmpty()) {
                return;
            }
            for (Item item : resolveItems(itemOrTag)) {
                aspects.computeIfAbsent(item, k -> new ArrayList<>()).addAll(resolved);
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
            Set<MobEffect> toRemove = new HashSet<>(resolveEffects(effIds));
            if (toRemove.isEmpty()) {
                return;
            }
            for (Item item : resolveItems(itemOrTag)) {
                List<MobEffect> list = aspects.get(item);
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
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
            if (effect == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect '{}' in setNamingWeight", id);
                return;
            }
            weights.put(effect, weight);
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
            if (BuiltInRegistries.MOB_EFFECT.get(idA) == null
                    || BuiltInRegistries.MOB_EFFECT.get(idB) == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect in addOpposingPair({}, {})", idA, idB);
                return;
            }
            addPairIfAbsent(pairs, idA, idB);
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
     * Clears all opposing pairs for this reload.
     */
    public void clearOpposingPairs() {
        record((aspects, weights, pairs) -> pairs.clear());
    }

    /**
     * Replaces all opposing pairs with the provided list of {@code [effectA, effectB]} tuples.
     */
    public void replaceOpposingPairs(List<List<String>> newPairs) {
        List<AlchemyEngine.OpposingPair> parsed = new ArrayList<>();
        if (newPairs != null) {
            for (List<String> pair : newPairs) {
                if (pair == null || pair.size() != 2) {
                    AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Ignoring malformed opposing pair entry in replaceOpposingPairs");
                    continue;
                }
                ResourceLocation idA = parseId(pair.get(0), "effect");
                ResourceLocation idB = parseId(pair.get(1), "effect");
                if (idA != null && idB != null && !idA.equals(idB)) {
                    parsed.add(new AlchemyEngine.OpposingPair(idA, idB));
                }
            }
        }
        List<AlchemyEngine.OpposingPair> snapshot = List.copyOf(parsed);
        record((aspects, weights, pairs) -> {
            pairs.clear();
            for (AlchemyEngine.OpposingPair pair : snapshot) {
                if (BuiltInRegistries.MOB_EFFECT.get(pair.first()) == null
                        || BuiltInRegistries.MOB_EFFECT.get(pair.second()) == null) {
                    AspectAlchemyMod.LOGGER.warn(
                            "[AspectAlchemy/KubeJS] Unknown effect in replaceOpposingPairs({}, {})",
                            pair.first(), pair.second()
                    );
                    continue;
                }
                addPairIfAbsent(pairs, pair.first(), pair.second());
            }
        });
    }

    private static void addPairIfAbsent(List<AlchemyEngine.OpposingPair> pairs, ResourceLocation a, ResourceLocation b) {
        for (AlchemyEngine.OpposingPair existing : pairs) {
            if (matchesSymmetric(existing, a, b)) {
                return;
            }
        }
        pairs.add(new AlchemyEngine.OpposingPair(a, b));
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

    private static List<MobEffect> resolveEffects(List<ResourceLocation> ids) {
        List<MobEffect> result = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
            if (effect == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy/KubeJS] Unknown effect '{}', skipping", id);
                continue;
            }
            result.add(effect);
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
