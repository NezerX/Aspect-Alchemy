package nezerx.aspectalchemy.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("useUiLightmap")
    boolean aspectalchemy$isUseUiLightmap();

    @Accessor("useUiLightmap")
    void aspectalchemy$setUseUiLightmap(boolean value);

    @Accessor("fogRenderer")
    FogRenderer aspectalchemy$getFogRenderer();
}
