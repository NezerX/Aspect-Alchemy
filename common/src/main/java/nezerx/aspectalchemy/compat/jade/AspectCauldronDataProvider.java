package nezerx.aspectalchemy.compat.jade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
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
        boolean heatedBelow = CauldronManager.hasHeatSourceBelow(serverLevel, accessor.getPosition());
        if (cauldron == null) {
            if (heatedBelow) {
                data.putBoolean("CauldronBoiling", true);
            }
            return;
        }

        if (cauldron.isBoiling() || heatedBelow) {
            data.putBoolean("CauldronBoiling", true);
        }
        if (heatedBelow
                && cauldron.getIngredientCount() > 0
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye()
                && accessor.getBlockState().getValue(LayeredCauldronBlock.LEVEL) < 3) {
            data.putBoolean("NeedsFullCauldron", true);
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
