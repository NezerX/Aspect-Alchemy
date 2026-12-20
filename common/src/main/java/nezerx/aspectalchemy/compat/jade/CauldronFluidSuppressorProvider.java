package nezerx.aspectalchemy.compat.jade;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.Identifiers;
import snownee.jade.api.config.IPluginConfig;

public enum CauldronFluidSuppressorProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final ResourceLocation UID =
            new ResourceLocation("aspectalchemy", "cauldron_fluid_suppressor");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!accessor.getBlockState().is(Blocks.WATER_CAULDRON)) {
            return;
        }
        CauldronVisualState visual = ClientCauldronCache.get(
                accessor.getLevel().dimension().location(),
                accessor.getPosition()
        );
        if (visual != null && (visual.ingredientCount() > 0
                || visual.hasBrewedEffects()
                || visual.hasLoadedDye()
                || visual.hasCustomColor())) {
            tooltip.remove(Identifiers.UNIVERSAL_FLUID_STORAGE);
        }
    }

    @Override
    public int getDefaultPriority() {
        return 1500;
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
