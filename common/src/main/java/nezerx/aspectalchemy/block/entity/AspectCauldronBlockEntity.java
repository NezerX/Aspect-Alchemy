package nezerx.aspectalchemy.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class AspectCauldronBlockEntity extends BlockEntity {

    private final CauldronState cauldronState = new CauldronState();

    public AspectCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASPECT_CAULDRON.get(), pos, state);
    }

    // ── Автомиграция в ванильный котёл ────────────────────────────────────────

    public static void tick(Level level, BlockPos pos, BlockState state, AspectCauldronBlockEntity be) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) return;

        int waterLevel = state.getOptionalValue(AspectCauldronBlock.LEVEL).orElse(0);
        if (waterLevel <= 0) {
            level.setBlock(pos, Blocks.CAULDRON.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }

        CauldronState migrated = new CauldronState();
        CompoundTag transfer = new CompoundTag();
        be.cauldronState.saveToTag(transfer, serverLevel.registryAccess());
        migrated.loadFromTag(transfer, serverLevel.registryAccess());

        int clampedLevel = Math.clamp(waterLevel, 1, 3);
        level.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(LayeredCauldronBlock.LEVEL, clampedLevel), Block.UPDATE_ALL);

        if (migrated.getIngredientCount() > 0 || migrated.hasLoadedDye() || migrated.isBoiling()
                || CauldronManager.hasHeatSourceBelow(serverLevel, pos)) {
            CauldronWorldSavedData.get(serverLevel).putMigrated(serverLevel, pos, migrated);
        }
    }

    // ── NBT ───────────────────────────────────────────────────────────────────

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cauldronState.loadFromTag(tag, registries);
        if (getLevel() != null && getLevel().isClientSide) {
            getLevel().sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        cauldronState.saveToTag(tag, registries);
    }

    // ── Делегаты состояния ────────────────────────────────────────────────────

    public boolean isBoiling() { return cauldronState.isBoiling(); }

    public boolean canAddIngredient() { return cauldronState.canAddIngredient(); }

    public int getIngredientCount() { return cauldronState.getIngredientCount(); }

    public boolean addIngredient(ItemStack stack) {
        if (!cauldronState.addIngredient(stack)) return false;
        syncToClients();
        return true;
    }

    public void clearInventory() {
        cauldronState.clearInventory();
        syncToClients();
    }

    public void clearForRemoval() {
        cauldronState.clearAll();
    }

    public boolean loadDye(ItemStack stack) {
        if (!cauldronState.loadDye(stack)) return false;
        syncToClients();
        return true;
    }

    public boolean hasLoadedDye() { return cauldronState.hasLoadedDye(); }

    public @Nullable DyeColor getLoadedDyeColor() { return cauldronState.getLoadedDyeColor(); }

    public ItemStack getLoadedDye() { return cauldronState.getLoadedDyeStack(); }

    public void clearLoadedDye() {
        if (cauldronState.hasLoadedDye()) {
            cauldronState.clearLoadedDye();
            syncToClients();
        }
    }

    public List<ItemStack> getInventory() { return cauldronState.getInventory(); }

    public int getWaterColor() { return cauldronState.getWaterColor(); }

    public List<MobEffectInstance> getActiveEffects() { return cauldronState.getActiveEffects(); }

    public boolean canTipArrows() { return cauldronState.canTipArrows(); }

    public int getRemainingArrows() { return cauldronState.getRemainingArrows(); }

    public boolean consumePendingLevelDecrease() { return cauldronState.consumePendingLevelDecrease(); }

    public int tipArrows(int count) {
        int tipped = cauldronState.tipArrows(count);
        if (tipped > 0) {
            syncToClients();
        }
        return tipped;
    }

    private void syncToClients() {
        super.setChanged();
        if (getLevel() != null && !getLevel().isClientSide) {
            getLevel().sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    // ── Создание предметов ────────────────────────────────────────────────────

    public ItemStack createPotionStack(Item targetPotionItem) {
        return createPotionStack(targetPotionItem, null);
    }

    public ItemStack createPotionStack(Item targetPotionItem, @Nullable Player player) {
        AlchemyEngine.BrewResult brew = cauldronState.getBrewResult();
        ItemStack bottle = PotionStackAdapter.createPotionStack(targetPotionItem, brew);
        if (!brew.isEmpty() && player instanceof ServerPlayer serverPlayer && getLevel() != null && !getLevel().isClientSide) {
            checkAndUnlockAspects(serverPlayer, brew.getBottleEffects());
        }
        return bottle;
    }

    public ItemStack createTippedArrowStack(int count) {
        return createTippedArrowStack(count, null);
    }

    public ItemStack createTippedArrowStack(int count, @Nullable Player player) {
        AlchemyEngine.BrewResult brew = cauldronState.getBrewResult();
        if (!brew.isEmpty() && player instanceof ServerPlayer serverPlayer && getLevel() != null && !getLevel().isClientSide) {
            checkAndUnlockAspects(serverPlayer, brew.activeEffects());
        }
        return PotionStackAdapter.createTippedArrowStack(count, brew);
    }

    public void unlockDiscoveries(@Nullable Player player) {
        AlchemyEngine.BrewResult brew = cauldronState.getBrewResult();
        if (!brew.isEmpty() && player instanceof ServerPlayer serverPlayer && getLevel() != null && !getLevel().isClientSide) {
            checkAndUnlockAspects(serverPlayer, brew.activeEffects());
        }
    }

    // ── Открытие аспектов ─────────────────────────────────────────────────────

    private void checkAndUnlockAspects(ServerPlayer player, List<MobEffectInstance> resultEffects) {
        CauldronManager.unlockBrewDiscoveries(player, cauldronState, resultEffects);
    }
}
