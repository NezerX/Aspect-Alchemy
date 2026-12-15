package nezerx.aspectalchemy.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class CauldronWorldSavedData extends SavedData {
    private static final String DATA_NAME = "aspectalchemy_cauldrons";
    private static final String TAG_CAULDRONS = "Cauldrons";
    private static final String TAG_X = "X";
    private static final String TAG_Y = "Y";
    private static final String TAG_Z = "Z";

    private final Map<BlockPos, CauldronState> cauldrons = new HashMap<>();
    private final Map<BlockPos, CauldronVisualState> lastSyncedVisuals = new HashMap<>();

    public static CauldronWorldSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(CauldronWorldSavedData::new, CauldronWorldSavedData::load, null),
                DATA_NAME
        );
    }

    public @Nullable CauldronState get(BlockPos pos) {
        return cauldrons.get(pos);
    }

    public @Nullable CauldronState getValid(ServerLevel level, BlockPos pos) {
        CauldronState state = cauldrons.get(pos);
        if (state != null && level.isLoaded(pos) && !level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
            remove(level, pos);
            return null;
        }
        return state;
    }

    public CauldronState getOrCreate(ServerLevel level, BlockPos pos) {
        BlockPos immutable = pos.immutable();
        CauldronState existing = cauldrons.get(immutable);
        if (existing != null) {
            return existing;
        }
        CauldronState created = new CauldronState();
        cauldrons.put(immutable, created);
        setDirty();
        return created;
    }

    public void putMigrated(ServerLevel level, BlockPos pos, CauldronState state) {
        BlockPos immutable = pos.immutable();
        cauldrons.put(immutable, state);
        markUpdated(level, immutable);
    }

    public void remove(ServerLevel level, BlockPos pos) {
        CauldronState removed = cauldrons.remove(pos);
        lastSyncedVisuals.remove(pos);
        if (removed != null) {
            setDirty();
            AspectAlchemyNetworking.broadcastCauldronRemoval(level, pos.immutable());
        }
    }

    public void markUpdated(ServerLevel level, BlockPos pos) {
        CauldronState state = cauldrons.get(pos);
        if (state == null) {
            remove(level, pos);
            return;
        }
        setDirty();
        BlockPos immutable = pos.immutable();
        CauldronVisualState current = CauldronVisualState.from(state);
        lastSyncedVisuals.put(immutable, current);
        AspectAlchemyNetworking.broadcastCauldronUpdate(level, immutable, current);
    }

    public void syncIfVisualChanged(ServerLevel level, BlockPos pos) {
        CauldronState state = cauldrons.get(pos);
        if (state == null) return;
        CauldronVisualState current = CauldronVisualState.from(state);
        if (!current.equals(lastSyncedVisuals.get(pos))) {
            BlockPos immutable = pos.immutable();
            lastSyncedVisuals.put(immutable, current);
            AspectAlchemyNetworking.broadcastCauldronUpdate(level, immutable, current);
        }
    }

    public Map<BlockPos, CauldronVisualState> snapshotVisuals(ServerLevel level) {
        Map<BlockPos, CauldronVisualState> snapshot = new HashMap<>();
        List<BlockPos> stale = null;
        for (Map.Entry<BlockPos, CauldronState> entry : cauldrons.entrySet()) {
            BlockPos pos = entry.getKey();
            if (level.isLoaded(pos) && !level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
                if (stale == null) stale = new ArrayList<>();
                stale.add(pos);
                continue;
            }
            snapshot.put(pos, CauldronVisualState.from(entry.getValue()));
        }
        if (stale != null) {
            for (BlockPos pos : stale) {
                cauldrons.remove(pos);
                lastSyncedVisuals.remove(pos);
            }
            setDirty();
        }
        return snapshot;
    }

    public void sendAllToPlayer(ServerPlayer player, ServerLevel level) {
        Map<BlockPos, CauldronVisualState> snapshot = snapshotVisuals(level);
        AspectAlchemyNetworking.sendFullCauldronSync(player, level, snapshot);
    }

    public void broadcastAll(ServerLevel level) {
        Map<BlockPos, CauldronVisualState> snapshot = snapshotVisuals(level);
        lastSyncedVisuals.clear();
        lastSyncedVisuals.putAll(snapshot);
        AspectAlchemyNetworking.broadcastFullCauldronSync(level, snapshot);
    }

    public List<Map.Entry<BlockPos, CauldronState>> copyLoadedEntries(ServerLevel level) {
        List<Map.Entry<BlockPos, CauldronState>> loaded = new ArrayList<>();
        Iterator<Map.Entry<BlockPos, CauldronState>> it = cauldrons.entrySet().iterator();
        List<BlockPos> removedPositions = null;

        while (it.hasNext()) {
            Map.Entry<BlockPos, CauldronState> entry = it.next();
            BlockPos pos = entry.getKey();
            if (!level.isLoaded(pos)) continue;

            if (!level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
                it.remove();
                lastSyncedVisuals.remove(pos);
                if (removedPositions == null) removedPositions = new ArrayList<>();
                removedPositions.add(pos);
                continue;
            }
            loaded.add(Map.entry(pos, entry.getValue()));
        }

        if (removedPositions != null) {
            setDirty();
            AspectAlchemyNetworking.broadcastCauldronRemovals(level, removedPositions);
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, CauldronState> entry : cauldrons.entrySet()) {
            BlockPos pos = entry.getKey();
            CompoundTag cauldronTag = new CompoundTag();
            cauldronTag.putInt(TAG_X, pos.getX());
            cauldronTag.putInt(TAG_Y, pos.getY());
            cauldronTag.putInt(TAG_Z, pos.getZ());
            entry.getValue().saveToTag(cauldronTag, registries);
            list.add(cauldronTag);
        }
        tag.put(TAG_CAULDRONS, list);
        return tag;
    }

    public static CauldronWorldSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CauldronWorldSavedData data = new CauldronWorldSavedData();
        ListTag list = tag.getList(TAG_CAULDRONS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag cauldronTag = list.getCompound(i);
            BlockPos pos = new BlockPos(
                    cauldronTag.getInt(TAG_X),
                    cauldronTag.getInt(TAG_Y),
                    cauldronTag.getInt(TAG_Z)
            );
            CauldronState state = new CauldronState();
            state.loadFromTag(cauldronTag, registries);
            data.cauldrons.put(pos, state);
        }
        return data;
    }
}
