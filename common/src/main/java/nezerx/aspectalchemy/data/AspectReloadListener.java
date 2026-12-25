package nezerx.aspectalchemy.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.architectury.platform.Platform;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public class AspectReloadListener extends SimpleJsonResourceReloadListener {
    @FunctionalInterface
    public interface PostResolveHook {
        void apply(
                Map<Item, List<Holder<MobEffect>>> aspects,
                Map<Holder<MobEffect>, Integer> namingWeights,
                List<AlchemyEngine.OpposingPair> opposingPairs
        );
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static final List<PostResolveHook> POST_RESOLVE_HOOKS = new CopyOnWriteArrayList<>();
    private static volatile PendingSnapshot pendingSnapshot = PendingSnapshot.EMPTY;

    public static void registerPostResolveHook(PostResolveHook hook) {
        if (hook != null) {
            POST_RESOLVE_HOOKS.add(hook);
        }
    }

    private record PendingRule(
            ResourceLocation sourceFile,
            @Nullable Item item,
            @Nullable TagKey<Item> tag,
            List<Holder<MobEffect>> effects,
            boolean replace
    ) {}

    private record PendingSnapshot(
            List<PendingRule> rules,
            Map<Holder<MobEffect>, Integer> namingWeights
    ) {
        static final PendingSnapshot EMPTY = new PendingSnapshot(List.of(), Map.of());
    }

    public AspectReloadListener() {
        super(GSON, "aspects");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        List<PendingRule> rules = new ArrayList<>();
        Map<Holder<MobEffect>, Integer> weights = new LinkedHashMap<>();

        List<Map.Entry<ResourceLocation, JsonElement>> sorted = new ArrayList<>(files.entrySet());
        sorted.sort(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString)));

        for (Map.Entry<ResourceLocation, JsonElement> fileEntry : sorted) {
            ResourceLocation fileId = fileEntry.getKey();
            JsonElement root = fileEntry.getValue();

            try {
                if (root.isJsonArray()) {
                    for (JsonElement elem : root.getAsJsonArray()) {
                        if (elem.isJsonObject()) {
                            parseEntry(fileId, elem.getAsJsonObject(), rules);
                        } else {
                            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Ignoring non-object entry in aspects file {}", fileId);
                        }
                    }
                } else if (root.isJsonObject()) {
                    JsonObject obj = root.getAsJsonObject();
                    if (obj.has("naming_weights") && obj.get("naming_weights").isJsonObject()) {
                        parseNamingWeights(fileId, obj.getAsJsonObject("naming_weights"), weights);
                    }
                    if (obj.has("entries") && obj.get("entries").isJsonArray()) {
                        for (JsonElement elem : obj.getAsJsonArray("entries")) {
                            if (elem.isJsonObject()) {
                                parseEntry(fileId, elem.getAsJsonObject(), rules);
                            } else {
                                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Ignoring non-object entry in aspects file {}", fileId);
                            }
                        }
                    } else if (obj.has("item") || obj.has("tag")) {
                        parseEntry(fileId, obj, rules);
                    }
                } else {
                    AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Unexpected JSON root type in aspects file {}", fileId);
                }
            } catch (Exception e) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Failed to parse aspects file {}: {}", fileId, e.getMessage());
            }
        }

        pendingSnapshot = new PendingSnapshot(List.copyOf(rules), Map.copyOf(weights));
        resolveSnapshot(pendingSnapshot, false);
    }

    private static void parseNamingWeights(
            ResourceLocation fileId,
            JsonObject weightsObj,
            Map<Holder<MobEffect>, Integer> outWeights
    ) {
        for (Map.Entry<String, JsonElement> entry : weightsObj.entrySet()) {
            ResourceLocation effectId = ResourceLocation.tryParse(entry.getKey());
            if (effectId == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Invalid effect ID '{}' in naming_weights of {}", entry.getKey(), fileId);
                continue;
            }
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId);
            if (holder.isEmpty()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Unknown effect '{}' in naming_weights of {}", effectId, fileId);
                continue;
            }
            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isNumber()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Non-numeric weight for '{}' in {}", effectId, fileId);
                continue;
            }
            outWeights.put(holder.get(), entry.getValue().getAsInt());
        }
    }

    private static void parseEntry(ResourceLocation fileId, JsonObject obj, List<PendingRule> outRules) {
        boolean hasItem = obj.has("item");
        boolean hasTag = obj.has("tag");
        if (hasItem == hasTag) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Entry in {} must specify exactly one of 'item' or 'tag'", fileId);
            return;
        }

        boolean replace = GsonHelper.getAsBoolean(obj, "replace", false);
        List<Holder<MobEffect>> effects = parseEffects(fileId, obj);
        if (effects.isEmpty() && !replace) {
            return;
        }

        if (hasItem) {
            String rawItem = GsonHelper.getAsString(obj, "item");
            ResourceLocation itemId = ResourceLocation.tryParse(rawItem);
            if (itemId == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Invalid item ID '{}' in {}", rawItem, fileId);
                return;
            }
            String ns = itemId.getNamespace();
            if (!"minecraft".equals(ns) && !AspectAlchemyMod.MOD_ID.equals(ns) && !Platform.isModLoaded(ns)) {
                AspectAlchemyMod.LOGGER.debug("[AspectAlchemy] Skipping item '{}' in {} (mod '{}' not loaded)", itemId, fileId, ns);
                return;
            }
            Item item = BuiltInRegistries.ITEM.get(itemId);
            if (item == Items.AIR) {
                AspectAlchemyMod.LOGGER.debug("[AspectAlchemy] Skipping unknown item '{}' in {}", itemId, fileId);
                return;
            }
            outRules.add(new PendingRule(fileId, item, null, effects, replace));
        } else {
            String rawTag = GsonHelper.getAsString(obj, "tag");
            if (rawTag.startsWith("#")) {
                rawTag = rawTag.substring(1);
            }
            ResourceLocation tagId = ResourceLocation.tryParse(rawTag);
            if (tagId == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Invalid item tag '{}' in {}", rawTag, fileId);
                return;
            }
            outRules.add(new PendingRule(fileId, null, TagKey.create(Registries.ITEM, tagId), effects, replace));
        }
    }

    private static List<Holder<MobEffect>> parseEffects(ResourceLocation fileId, JsonObject obj) {
        if (!obj.has("effects") || !obj.get("effects").isJsonArray()) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Missing 'effects' array in entry of {}", fileId);
            return List.of();
        }
        JsonArray arr = obj.getAsJsonArray("effects");
        List<Holder<MobEffect>> effects = new ArrayList<>(arr.size());
        for (JsonElement elem : arr) {
            if (!elem.isJsonPrimitive() || !elem.getAsJsonPrimitive().isString()) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Non-string effect entry in {}", fileId);
                continue;
            }
            String rawEffect = elem.getAsString();
            ResourceLocation effectId = ResourceLocation.tryParse(rawEffect);
            if (effectId == null) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Invalid effect ID '{}' in {}", rawEffect, fileId);
                continue;
            }
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId);
            if (holder.isEmpty()) {
                AspectAlchemyMod.LOGGER.debug("[AspectAlchemy] Skipping unknown effect '{}' in {}", effectId, fileId);
                continue;
            }
            effects.add(holder.get());
        }
        return List.copyOf(effects);
    }

    public static void onTagsBoundAndReloaded(MinecraftServer server) {
        resolveSnapshot(pendingSnapshot, true);
        AspectAlchemyNetworking.broadcastToAll(server);
    }

    private static void resolveSnapshot(PendingSnapshot snapshot, boolean resolveTags) {
        Map<Item, List<Holder<MobEffect>>> resolved = new LinkedHashMap<>();

        for (PendingRule rule : snapshot.rules()) {
            if (rule.item() != null) {
                applyRuleToItem(resolved, rule.item(), rule.effects(), rule.replace());
            } else if (resolveTags && rule.tag() != null) {
                Optional<HolderSet.Named<Item>> tagSet = BuiltInRegistries.ITEM.getTag(rule.tag());
                if (tagSet.isEmpty() || tagSet.get().size() == 0) {
                    AspectAlchemyMod.LOGGER.debug("[AspectAlchemy] Skipping unknown or empty item tag '{}' in {}", rule.tag().location(), rule.sourceFile());
                    continue;
                }
                for (Holder<Item> itemHolder : tagSet.get()) {
                    Item item = itemHolder.value();
                    if (item != Items.AIR) {
                        applyRuleToItem(resolved, item, rule.effects(), rule.replace());
                    }
                }
            }
        }

        Map<Holder<MobEffect>, Integer> resolvedWeights = new LinkedHashMap<>(snapshot.namingWeights());
        List<AlchemyEngine.OpposingPair> resolvedPairs = new ArrayList<>(AlchemyEngine.DEFAULT_OPPOSING_PAIRS);
        if (resolveTags && !POST_RESOLVE_HOOKS.isEmpty()) {
            for (PostResolveHook hook : POST_RESOLVE_HOOKS) {
                try {
                    hook.apply(resolved, resolvedWeights, resolvedPairs);
                } catch (Exception e) {
                    AspectAlchemyMod.LOGGER.error("[AspectAlchemy] Post-resolve aspect hook failed", e);
                }
            }
        }

        if (resolveTags) {
            AlchemyEngine.replaceOpposingPairs(resolvedPairs);
        }
        AspectAlchemyData.replaceAll(resolved, resolvedWeights);
    }

    private static void applyRuleToItem(
            Map<Item, List<Holder<MobEffect>>> resolved,
            Item item,
            List<Holder<MobEffect>> effects,
            boolean replace
    ) {
        if (replace) {
            if (effects.isEmpty()) {
                resolved.remove(item);
            } else {
                resolved.put(item, new ArrayList<>(effects));
            }
        } else if (!effects.isEmpty()) {
            resolved.computeIfAbsent(item, k -> new ArrayList<>()).addAll(effects);
        }
    }
}
