package nezerx.aspectalchemy.compat.modonomicon.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Pure-Java optional mixin guard for Modonomicon integration.
 * Contains zero imports from Modonomicon, Fabric, or NeoForge.
 */
public class ModonomiconMixinPlugin implements IMixinConfigPlugin {
    private static final String BOOK_CATEGORY_NODE_SCREEN_RESOURCE =
            "com/klikli_dev/modonomicon/client/gui/book/node/BookCategoryNodeScreen.class";

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return ModonomiconMixinPlugin.class.getClassLoader()
                .getResource(BOOK_CATEGORY_NODE_SCREEN_RESOURCE) != null;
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
