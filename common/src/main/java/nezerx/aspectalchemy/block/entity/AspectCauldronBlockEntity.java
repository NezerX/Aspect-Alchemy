package nezerx.aspectalchemy.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.DiscoverySavedData;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AspectCauldronBlockEntity extends BlockEntity {

    private final CauldronState cauldronState = new CauldronState();
    private final AABB itemCollectionBox;

    public AspectCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASPECT_CAULDRON.get(), pos, state);
        this.itemCollectionBox = new AABB(
                pos.getX() + 0.2, pos.getY() + 0.3, pos.getZ() + 0.2,
                pos.getX() + 0.8, pos.getY() + 0.9, pos.getZ() + 0.8
        );
    }

    // ── Тик ──────────────────────────────────────────────────────────────────

    public static void tick(Level level, BlockPos pos, BlockState state, AspectCauldronBlockEntity be) {
        if (level.isClientSide || level.getGameTime() % AlchemyConstants.HEAT_CHECK_INTERVAL != 0) return;

        BlockState below = level.getBlockState(pos.below());
        boolean hasHeat = (below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE))
                ? below.getOptionalValue(CampfireBlock.LIT).orElse(false)
                : below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE)
                        || below.is(Blocks.LAVA) || below.is(Blocks.MAGMA_BLOCK);

        CauldronState.HeatUpdate heatUpdate = be.cauldronState.tickHeat(hasHeat);
        if (heatUpdate.dirty()) {
            be.setChanged();
        }
        if (heatUpdate.boilingChanged()) {
            boolean shouldBoil = be.isBoiling();
            if (!state.getValue(AspectCauldronBlock.BOILING).equals(shouldBoil)) {
                level.setBlock(pos, state.setValue(AspectCauldronBlock.BOILING, shouldBoil), Block.UPDATE_CLIENTS);
            }
        }

        boolean canProcessItems = (be.isBoiling() && be.canAddIngredient() && !be.hasLoadedDye())
                || be.getIngredientCount() == 0
                || be.hasLoadedDye()
                || be.canTipArrows()
                || (AlchemyConfig.get().enableArmorInfusion && !be.getActiveEffects().isEmpty());
        if (!canProcessItems) return;

        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, be.itemCollectionBox,
                e -> !e.getItem().isEmpty());

        for (ItemEntity itemEntity : items) {
            ItemStack stack = itemEntity.getItem();

            // Ингредиенты
            if (AspectAlchemyData.hasAspects(stack.getItem())) {
                if (!be.isBoiling() || !be.canAddIngredient() || be.hasLoadedDye()) continue;
                if (be.addIngredient(stack)) {
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.0f);
                }
                continue;
            }

            // Краситель
            if (stack.getItem() instanceof DyeItem dyeItem && be.getIngredientCount() == 0) {
                if (!be.hasLoadedDye() || dyeItem.getDyeColor().getFireworkColor() != be.getWaterColor()) {
                    if (be.loadDye(stack)) {
                        stack.shrink(1);
                        if (stack.isEmpty()) itemEntity.discard();
                        else itemEntity.setItem(stack);
                        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                    }
                }
                continue;
            }

            // Насыщение кожаной брони эффектами (-1 уровень)
            if (AlchemyConfig.get().enableArmorInfusion
                    && !be.hasLoadedDye()
                    && !be.getActiveEffects().isEmpty()
                    && PotionStackAdapter.isLeatherArmor(stack)) {
                List<MobEffectInstance> infused = AlchemyEngine.computeArmorInfusionEffects(be.getActiveEffects());
                int cauldronColor = be.getWaterColor();
                if (!infused.isEmpty()
                        && !PotionStackAdapter.hasMatchingInfusion(stack, infused, cauldronColor)
                        && level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock block) {
                    ItemStack result = PotionStackAdapter.infuseArmor(stack, infused, cauldronColor);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    ItemEntity output = new ItemEntity(level,
                            itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), result);
                    output.setDeltaMovement(0, 0.1, 0);
                    level.addFreshEntity(output);
                    block.decreaseCauldronLevel(level, pos, be);
                    level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.0f);
                    if (!(level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock)) {
                        break;
                    }
                }
                continue;
            }

            // Покраска кожаной / конской / волчьей брони
            if (be.hasLoadedDye() && stack.is(ItemTags.DYEABLE)) {
                int cauldronColor = be.getWaterColor();
                Integer existingColor = PotionStackAdapter.getDyedArmorColor(stack);
                if ((existingColor == null || existingColor != (cauldronColor & 0x00FFFFFF))
                        && level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock block) {
                    ItemStack result = PotionStackAdapter.applyArmorDye(stack, cauldronColor);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    ItemEntity output = new ItemEntity(level,
                            itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), result);
                    output.setDeltaMovement(0, 0.1, 0);
                    level.addFreshEntity(output);
                    block.decreaseCauldronLevel(level, pos, be);
                    level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                    if (!(level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock)) {
                        break;
                    }
                }
                continue;
            }

            // Окрашивание
            if (be.hasLoadedDye() && AspectAlchemyMod.DYEABLE_ITEMS.contains(stack.getItem())) {
                DyeColor color = be.getLoadedDyeColor();
                if (color != null && level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock block) {
                    Item dyedItem = block.getDyedItem(stack.getItem(), color);
                    if (dyedItem != Items.AIR && dyedItem != stack.getItem()) {
                        int toDye = Math.min(stack.getCount(), AspectCauldronBlock.getMaxDyeCount(stack.getItem()));
                        ItemStack result = PotionStackAdapter.createDyedBlockStack(stack, dyedItem, toDye);
                        stack.shrink(toDye);
                        if (stack.isEmpty()) itemEntity.discard();
                        else itemEntity.setItem(stack);
                        ItemEntity output = new ItemEntity(level,
                                itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), result);
                        output.setDeltaMovement(0, 0.1, 0);
                        level.addFreshEntity(output);
                        block.decreaseCauldronLevel(level, pos, be);
                        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                        if (!(level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock)) {
                            break;
                        }
                    }
                }
                continue;
            }

            // Стрелы
            if (stack.is(Items.ARROW) && be.canTipArrows()) {
                int tipped = be.tipArrows(stack.getCount());
                if (tipped > 0) {
                    ItemStack tippedStack = be.createTippedArrowStack(tipped);
                    stack.shrink(tipped);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    ItemEntity output = new ItemEntity(level,
                            itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), tippedStack);
                    output.setDeltaMovement(0, 0.1, 0);
                    level.addFreshEntity(output);
                    if (be.consumePendingLevelDecrease()) {
                        if (level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock block) {
                            block.decreaseCauldronLevel(level, pos, be);
                        }
                    }
                    level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.2f);
                    if (!(level.getBlockState(pos).getBlock() instanceof AspectCauldronBlock)) {
                        break;
                    }
                    continue;
                }
            }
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
        if (resultEffects.isEmpty() || player.server == null) return;

        Set<MobEffect> manifested = new HashSet<>();
        for (MobEffectInstance effect : resultEffects) {
            manifested.add(effect.getEffect().value());
        }

        DiscoverySavedData data = DiscoverySavedData.get(player.server);
        List<DiscoverySavedData.DiscoveryKey> allNewlyUnlocked = new ArrayList<>();

        for (ItemStack ingredient : cauldronState.getInventory()) {
            if (ingredient.isEmpty()) continue;
            Item item = ingredient.getItem();
            List<AspectAlchemyData.AspectEntry> entries = AspectAlchemyData.getGroupedAspects(item);
            if (entries.isEmpty()) continue;

            List<Holder<MobEffect>> matchingEffects = new ArrayList<>();
            for (AspectAlchemyData.AspectEntry entry : entries) {
                if (manifested.contains(entry.effect().value())) {
                    matchingEffects.add(entry.effect());
                }
            }
            if (!matchingEffects.isEmpty()) {
                allNewlyUnlocked.addAll(data.unlockAndCollect(player, item, matchingEffects));
            }
        }

        if (!allNewlyUnlocked.isEmpty()) {
            AspectAlchemyNetworking.sendIncrementalDiscoverySync(player, allNewlyUnlocked);
        }
    }
}
