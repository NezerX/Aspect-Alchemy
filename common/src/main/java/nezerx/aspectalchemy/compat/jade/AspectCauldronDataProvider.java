package nezerx.aspectalchemy.compat.jade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

public enum AspectCauldronDataProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final Identifier UID = Identifier.fromNamespaceAndPath("aspectalchemy", "cauldron");

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!accessor.getBlockState().is(Blocks.WATER_CAULDRON)) {
            return;
        }
        if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(serverLevel).getValid(serverLevel, accessor.getPosition());
        int heatMultiplier = CauldronManager.getHeatMultiplier(serverLevel, accessor.getPosition());
        boolean heatedBelow = heatMultiplier > 0;
        if (cauldron == null) {
            if (heatedBelow) {
                data.putBoolean("CauldronBoiling", true);
            }
            return;
        }

        int fillLevel = accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL);
        boolean hasBar = !cauldron.getActiveEffects().isEmpty()
                || cauldron.hasPumpedPotion()
                || cauldron.hasLoadedDye()
                || cauldron.getIngredientCount() > 0;
        if (hasBar) {
            int barColor = cauldron.getWaterColor() & 0x00FFFFFF;
            data.putInt("FluidBarColor", barColor);
            data.putInt("FluidBarLevel", fillLevel);
            Component fluidName;
            if (!cauldron.getActiveEffects().isEmpty()) {
                fluidName = cauldron.getBrewResult().buildBrewName(false);
            } else if (cauldron.hasLoadedDye()) {
                DyeColor dyeColor = cauldron.getLoadedDyeColor();
                fluidName = dyeColor == null
                        ? Component.translatable("jade.aspectalchemy.dyed_water_plain")
                        : Component.translatable(
                                "jade.aspectalchemy.dyed_water",
                                Component.translatable("color.minecraft." + dyeColor.getName())
                        );
            } else {
                fluidName = Component.translatable("block.minecraft.water");
            }
            data.store(
                    "FluidBarName",
                    ComponentSerialization.CODEC,
                    serverLevel.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    fluidName
            );
        }

        if (cauldron.isBoiling() || heatedBelow) {
            data.putBoolean("CauldronBoiling", true);
        }
        boolean activelyBrewing = heatedBelow
                && cauldron.getIngredientCount() > 0
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye();
        if (activelyBrewing && fillLevel < 3) {
            data.putBoolean("NeedsFullCauldron", true);
        } else if (activelyBrewing) {
            int remainingTicks = Math.max(0, AlchemyConstants.boilTicks() - cauldron.getHeatTicks());
            double effectiveTicksPerSecond = 20.0 * Math.max(1, heatMultiplier);
            data.putInt("RemainingBoilSeconds", Math.max(1, (int) Math.ceil(remainingTicks / effectiveTicksPerSecond)));
        }

        ListTag list = new ListTag();
        for (ItemStack stack : cauldron.getInventory()) {
            if (!stack.isEmpty()) {
                Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", stack.getCount());
                list.add(tag);
            }
        }
        data.put("CauldronContents", list);

        if (cauldron.hasLoadedDye()) {
            ItemStack dye = cauldron.getLoadedDyeStack();
            if (!dye.isEmpty()) {
                Identifier id = BuiltInRegistries.ITEM.getKey(dye.getItem());
                CompoundTag tag = new CompoundTag();
                tag.putString("id", id.toString());
                tag.putInt("count", dye.getCount());
                tag.putInt("color", cauldron.getWaterColor());
                data.put("JadeDye", tag);
            }
        }

        ListTag effectList = new ListTag();
        for (var effect : cauldron.getActiveEffects()) {
            var mobEffect = effect.getEffect().value();
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(mobEffect);
            CompoundTag eff = new CompoundTag();
            if (effectId != null) {
                eff.putString("id", effectId.toString());
            }
            eff.putString("descId", mobEffect.getDescriptionId());
            eff.putBoolean("beneficial", mobEffect.isBeneficial());
            eff.putInt("color", mobEffect.getColor());
            eff.putInt("amplifier", effect.getAmplifier());
            eff.putInt("duration", effect.getDuration());
            effectList.add(eff);
        }
        data.put("CauldronEffects", effectList);
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
