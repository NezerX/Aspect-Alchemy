package nezerx.aspectalchemy.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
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
    private static final Identifier DATA_ID = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "discoveries");
    private static final String LEGACY_DISCOVERY_PREFIX = "aspectalchemy:discovery/";

    public record DiscoveryKey(Identifier itemId, Identifier effectId) {
        public static final Codec<DiscoveryKey> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("Item").forGetter(DiscoveryKey::itemId),
                Identifier.CODEC.fieldOf("Effect").forGetter(DiscoveryKey::effectId)
        ).apply(instance, DiscoveryKey::new));
    }

    private record PlayerDiscoveryRecord(UUID player, List<DiscoveryKey> entries) {
        static final Codec<PlayerDiscoveryRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("Player").forGetter(PlayerDiscoveryRecord::player),
                DiscoveryKey.CODEC.listOf().optionalFieldOf("Entries", List.of()).forGetter(PlayerDiscoveryRecord::entries)
        ).apply(instance, PlayerDiscoveryRecord::new));
    }

    public static final Codec<DiscoverySavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PlayerDiscoveryRecord.CODEC.listOf().optionalFieldOf("PlayerDiscoveries", List.of()).forGetter(DiscoverySavedData::toPlayerRecords),
            UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("MigratedPlayers", List.of()).forGetter(d -> List.copyOf(d.migratedPlayers))
    ).apply(instance, DiscoverySavedData::fromCodec));

    public static final SavedDataType<DiscoverySavedData> TYPE =
            new SavedDataType<>(DATA_ID, DiscoverySavedData::new, CODEC, null);

    private final Map<UUID, Set<DiscoveryKey>> playerDiscoveries = new HashMap<>();
    private final Set<UUID> migratedPlayers = new HashSet<>();

    public static DiscoverySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isDiscovered(UUID playerId, Identifier itemId, Identifier effectId) {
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

        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(effects.get(0).value());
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
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !AspectAlchemyData.hasAspects(stack.getItem())) continue;
            unlockFirst(player, stack.getItem()).ifPresent(newlyUnlocked::add);
        }
        return newlyUnlocked;
    }

    public boolean unlockAll(ServerPlayer player, Item item, Collection<Holder<MobEffect>> effects) {
        return !unlockAndCollect(player, item, effects).isEmpty();
    }

    public List<DiscoveryKey> unlockAndCollect(ServerPlayer player, Item item, Collection<Holder<MobEffect>> effects) {
        if (effects.isEmpty()) return Collections.emptyList();
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());
        List<DiscoveryKey> newlyUnlocked = new ArrayList<>();

        for (Holder<MobEffect> effectHolder : effects) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(effectHolder.value());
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
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        Set<DiscoveryKey> set = playerDiscoveries.computeIfAbsent(player.getUUID(), id -> new LinkedHashSet<>());

        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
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
            Identifier itemId = BuiltInRegistries.ITEM.getKey(entry.getKey());
            for (Holder<MobEffect> effect : entry.getValue()) {
                Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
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
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        int count = 0;
        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId != null && grant(player, new DiscoveryKey(itemId, effectId))) {
                count++;
            }
        }
        return count;
    }

    public int revokeItem(ServerPlayer player, Item item) {
        Set<DiscoveryKey> set = playerDiscoveries.get(player.getUUID());
        if (set == null || set.isEmpty()) return 0;
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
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
        Path advFile = player.level().getServer().getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR)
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
                                Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
                                Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(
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
                        player.getName().getString(), e);
            }
        }

        migratedPlayers.add(playerId);
        setDirty();
        if (imported > 0) {
            AspectAlchemyMod.LOGGER.info("Migrated {} legacy aspect discoveries for {}",
                    imported, player.getName().getString());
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

    private List<PlayerDiscoveryRecord> toPlayerRecords() {
        List<PlayerDiscoveryRecord> records = new ArrayList<>();
        for (Map.Entry<UUID, Set<DiscoveryKey>> playerEntry : playerDiscoveries.entrySet()) {
            if (playerEntry.getValue().isEmpty()) continue;
            records.add(new PlayerDiscoveryRecord(playerEntry.getKey(), List.copyOf(playerEntry.getValue())));
        }
        return records;
    }

    private static DiscoverySavedData fromCodec(List<PlayerDiscoveryRecord> records, List<UUID> migrated) {
        DiscoverySavedData data = new DiscoverySavedData();
        for (PlayerDiscoveryRecord rec : records) {
            if (!rec.entries().isEmpty()) {
                data.playerDiscoveries.put(rec.player(), new LinkedHashSet<>(rec.entries()));
            }
        }
        data.migratedPlayers.addAll(migrated);
        return data;
    }
}
