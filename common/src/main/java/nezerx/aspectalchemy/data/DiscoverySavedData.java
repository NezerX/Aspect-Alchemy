package nezerx.aspectalchemy.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class DiscoverySavedData extends SavedData {
    private static final String DATA_NAME = "aspectalchemy_discoveries";
    private static final String TAG_PLAYER_DISCOVERIES = "PlayerDiscoveries";
    private static final String TAG_PLAYER = "Player";
    private static final String TAG_ENTRIES = "Entries";
    private static final String TAG_ITEM = "Item";
    private static final String TAG_EFFECT = "Effect";
    private static final String TAG_MIGRATED_PLAYERS = "MigratedPlayers";
    private static final String LEGACY_DISCOVERY_PREFIX = "aspectalchemy:discovery/";

    public record DiscoveryKey(ResourceLocation itemId, ResourceLocation effectId) {
    }

    private final Map<UUID, Set<DiscoveryKey>> playerDiscoveries = new HashMap<>();
    private final Set<UUID> migratedPlayers = new HashSet<>();

    public static DiscoverySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DiscoverySavedData::new, DiscoverySavedData::load, null),
                DATA_NAME
        );
    }

    public boolean isDiscovered(UUID playerId, ResourceLocation itemId, ResourceLocation effectId) {
        Set<DiscoveryKey> keys = playerDiscoveries.get(playerId);
        return keys != null && keys.contains(new DiscoveryKey(itemId, effectId));
    }

    public Set<DiscoveryKey> getDiscoveries(UUID playerId) {
        Set<DiscoveryKey> keys = playerDiscoveries.get(playerId);
        return keys == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(keys));
    }

    public boolean isMigrated(UUID playerId) {
        return migratedPlayers.contains(playerId);
    }

    public Optional<DiscoveryKey> unlockFirst(ServerPlayer player, Item item) {
        List<Holder<MobEffect>> effects = AspectAlchemyData.getEffects(item);
        if (effects.isEmpty()) return Optional.empty();

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(effects.get(0).value());
        if (effectId == null) return Optional.empty();

        DiscoveryKey key = new DiscoveryKey(itemId, effectId);
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        if (set.add(key)) {
            setDirty();
            return Optional.of(key);
        }
        return Optional.empty();
    }

    public List<DiscoveryKey> unlockFirstForInventory(ServerPlayer player) {
        List<DiscoveryKey> newlyUnlocked = new ArrayList<>();
        var inventory = player.getInventory();
        collectFirstUnlocks(player, inventory.items, newlyUnlocked);
        collectFirstUnlocks(player, inventory.offhand, newlyUnlocked);
        collectFirstUnlocks(player, inventory.armor, newlyUnlocked);
        return newlyUnlocked;
    }

    private void collectFirstUnlocks(ServerPlayer player, List<ItemStack> slots, List<DiscoveryKey> out) {
        for (ItemStack stack : slots) {
            if (stack.isEmpty() || !AspectAlchemyData.hasAspects(stack.getItem())) continue;
            unlockFirst(player, stack.getItem()).ifPresent(out::add);
        }
    }

    public boolean unlockAll(ServerPlayer player, Item item, Collection<Holder<MobEffect>> effects) {
        return !unlockAndCollect(player, item, effects).isEmpty();
    }

    public List<DiscoveryKey> unlockAndCollect(ServerPlayer player, Item item, Collection<Holder<MobEffect>> effects) {
        if (effects.isEmpty()) return Collections.emptyList();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        List<DiscoveryKey> newlyUnlocked = new ArrayList<>();

        for (Holder<MobEffect> effectHolder : effects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(effectHolder.value());
            if (effectId == null) continue;
            DiscoveryKey key = new DiscoveryKey(itemId, effectId);
            if (set.add(key)) {
                newlyUnlocked.add(key);
            }
        }

        if (!newlyUnlocked.isEmpty()) {
            setDirty();
        }
        return newlyUnlocked;
    }

    public Optional<DiscoveryKey> unlockNextUnknownFromTop(ServerPlayer player, Item item) {
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
        if (aspects.isEmpty()) return Optional.empty();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());

        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId == null) continue;
            DiscoveryKey key = new DiscoveryKey(itemId, effectId);
            if (set.add(key)) {
                setDirty();
                return Optional.of(key);
            }
        }
        return Optional.empty();
    }

    public void grantAll(ServerPlayer player) {
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        boolean changed = false;
        for (Map.Entry<Item, List<Holder<MobEffect>>> entry : AspectAlchemyData.getAspectMap().entrySet()) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(entry.getKey());
            for (Holder<MobEffect> effect : entry.getValue()) {
                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
                if (effectId != null && set.add(new DiscoveryKey(itemId, effectId))) {
                    changed = true;
                }
            }
        }
        if (changed) {
            setDirty();
        }
    }

    public void revokeAll(ServerPlayer player) {
        Set<DiscoveryKey> removed = playerDiscoveries.remove(player.getUUID());
        if (removed != null && !removed.isEmpty()) {
            setDirty();
        }
    }

    public boolean grant(ServerPlayer player, DiscoveryKey key) {
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        if (set.add(key)) {
            setDirty();
            return true;
        }
        return false;
    }

    public boolean revoke(ServerPlayer player, DiscoveryKey key) {
        Set<DiscoveryKey> set = playerDiscoveries.get(player.getUUID());
        if (set != null && set.remove(key)) {
            if (set.isEmpty()) {
                playerDiscoveries.remove(player.getUUID());
            }
            setDirty();
            return true;
        }
        return false;
    }

    public int grantItem(ServerPlayer player, Item item) {
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
        if (aspects.isEmpty()) return 0;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        int count = 0;
        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId != null && grant(player, new DiscoveryKey(itemId, effectId))) {
                count++;
            }
        }
        return count;
    }

    public int revokeItem(ServerPlayer player, Item item) {
        Set<DiscoveryKey> set = playerDiscoveries.get(player.getUUID());
        if (set == null || set.isEmpty()) return 0;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        int before = set.size();
        set.removeIf(key -> key.itemId().equals(itemId));
        int removed = before - set.size();
        if (removed > 0) {
            if (set.isEmpty()) {
                playerDiscoveries.remove(player.getUUID());
            }
            setDirty();
        }
        return removed;
    }

    public boolean migrateLegacyAdvancements(ServerPlayer player) {
        UUID playerId = player.getUUID();
        if (migratedPlayers.contains(playerId)) {
            return false;
        }

        int imported = 0;
        Path advFile = player.server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR)
                .resolve(playerId + ".json");

        if (Files.isRegularFile(advFile)) {
            try (Reader reader = Files.newBufferedReader(advFile, StandardCharsets.UTF_8)) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed.isJsonObject()) {
                    JsonObject root = parsed.getAsJsonObject();
                    Map<String, List<Item>> itemsByPath = indexItemsByPath();

                    for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                        String advKey = entry.getKey();
                        if (!advKey.startsWith(LEGACY_DISCOVERY_PREFIX)) continue;
                        if (!entry.getValue().isJsonObject()) continue;
                        JsonObject advObj = entry.getValue().getAsJsonObject();
                        if (!advObj.has("done") || !advObj.get("done").getAsBoolean()) continue;

                        String suffix = advKey.substring(LEGACY_DISCOVERY_PREFIX.length());
                        int lastUnderscore = suffix.lastIndexOf('_');
                        if (lastUnderscore <= 0 || lastUnderscore >= suffix.length() - 1) continue;

                        String itemPath = suffix.substring(0, lastUnderscore);
                        int index;
                        try {
                            index = Integer.parseInt(suffix.substring(lastUnderscore + 1));
                        } catch (NumberFormatException ignored) {
                            continue;
                        }

                        List<Item> matchingItems = itemsByPath.get(itemPath);
                        if (matchingItems == null) continue;

                        for (Item item : matchingItems) {
                            List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
                            if (index >= 0 && index < aspects.size()) {
                                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
                                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(
                                        aspects.get(index).effect().value());
                                if (effectId != null && grant(player, new DiscoveryKey(itemId, effectId))) {
                                    imported++;
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                AspectAlchemyMod.LOGGER.warn("Failed to migrate legacy discovery advancements for {}",
                        player.getGameProfile().getName(), e);
            }
        }

        migratedPlayers.add(playerId);
        setDirty();
        if (imported > 0) {
            AspectAlchemyMod.LOGGER.info("Migrated {} legacy aspect discoveries for {}",
                    imported, player.getGameProfile().getName());
        }
        return true;
    }

    private static Map<String, List<Item>> indexItemsByPath() {
        Map<String, List<Item>> byPath = new HashMap<>();
        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            byPath.computeIfAbsent(path, k -> new ArrayList<>()).add(item);
        }
        return byPath;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag playersList = new ListTag();
        for (Map.Entry<UUID, Set<DiscoveryKey>> playerEntry : playerDiscoveries.entrySet()) {
            if (playerEntry.getValue().isEmpty()) continue;
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID(TAG_PLAYER, playerEntry.getKey());

            ListTag entriesList = new ListTag();
            for (DiscoveryKey key : playerEntry.getValue()) {
                CompoundTag entryTag = new CompoundTag();
                entryTag.putString(TAG_ITEM, key.itemId().toString());
                entryTag.putString(TAG_EFFECT, key.effectId().toString());
                entriesList.add(entryTag);
            }
            playerTag.put(TAG_ENTRIES, entriesList);
            playersList.add(playerTag);
        }
        tag.put(TAG_PLAYER_DISCOVERIES, playersList);

        ListTag migratedList = new ListTag();
        for (UUID uuid : migratedPlayers) {
            migratedList.add(StringTag.valueOf(uuid.toString()));
        }
        tag.put(TAG_MIGRATED_PLAYERS, migratedList);
        return tag;
    }

    public static DiscoverySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DiscoverySavedData data = new DiscoverySavedData();

        ListTag playersList = tag.getList(TAG_PLAYER_DISCOVERIES, Tag.TAG_COMPOUND);
        for (int i = 0; i < playersList.size(); i++) {
            CompoundTag playerTag = playersList.getCompound(i);
            if (!playerTag.hasUUID(TAG_PLAYER)) continue;
            UUID playerId = playerTag.getUUID(TAG_PLAYER);

            Set<DiscoveryKey> entries = data.playerDiscoveries.computeIfAbsent(playerId, id -> new LinkedHashSet<>());
            ListTag entriesList = playerTag.getList(TAG_ENTRIES, Tag.TAG_COMPOUND);
            for (int j = 0; j < entriesList.size(); j++) {
                CompoundTag entryTag = entriesList.getCompound(j);
                ResourceLocation itemId = ResourceLocation.tryParse(entryTag.getString(TAG_ITEM));
                ResourceLocation effectId = ResourceLocation.tryParse(entryTag.getString(TAG_EFFECT));
                if (itemId != null && effectId != null) {
                    entries.add(new DiscoveryKey(itemId, effectId));
                }
            }
        }

        ListTag migratedList = tag.getList(TAG_MIGRATED_PLAYERS, Tag.TAG_STRING);
        for (int i = 0; i < migratedList.size(); i++) {
            try {
                data.migratedPlayers.add(UUID.fromString(migratedList.getString(i)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }
}
