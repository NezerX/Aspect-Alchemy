package nezerx.aspectalchemy.forge.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class AspectAlchemyForgeMixinPlugin implements IMixinConfigPlugin {
    private static final String CREATE_PIPE_RESOURCE =
            "com/simibubi/create/content/fluids/OpenEndedPipe.class";

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".FluidTypeMixin")
                || mixinClassName.endsWith(".VanillaFluidTargetsMixin")
                || mixinClassName.endsWith(".OpenEndedPipeMixin")
                || mixinClassName.endsWith(".OpenEndFluidHandlerMixin")) {
            return getClass().getClassLoader().getResource(CREATE_PIPE_RESOURCE) != null;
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
