package nezerx.aspectalchemy.compat.jade;

import net.minecraft.world.level.block.LayeredCauldronBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class AspectAlchemyJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(
                AspectCauldronDataProvider.INSTANCE,
                LayeredCauldronBlock.class
        );
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(
                AspectCauldronProvider.INSTANCE,
                LayeredCauldronBlock.class
        );
        registration.registerBlockComponent(
                CauldronFluidSuppressorProvider.INSTANCE,
                LayeredCauldronBlock.class
        );
    }
}
