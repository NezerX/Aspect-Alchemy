package nezerx.aspectalchemy.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class AspectAlchemyMixinPlugin implements IMixinConfigPlugin {
    private static final String CREATE_POTION_HANDLER_RESOURCE =
            "com/simibubi/create/content/fluids/potion/PotionFluidHandler.class";
    private static final String SUPP_WATER_CAULDRON_RESOURCE =
            "net/mehvahdjukaar/supplementaries/common/block/faucet/WaterCauldronInteraction.class";

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".PotionFluidHandlerMixin")) {
            return getClass().getClassLoader().getResource(CREATE_POTION_HANDLER_RESOURCE) != null;
        }
        if (mixinClassName.endsWith(".WaterCauldronInteractionMixin")) {
            return getClass().getClassLoader().getResource(SUPP_WATER_CAULDRON_RESOURCE) != null;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
