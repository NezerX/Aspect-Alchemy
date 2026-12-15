package nezerx.aspectalchemy.compat.jade;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

public final class JadeClientElements {
    private JadeClientElements() {}

    public static Element mobEffect(Holder<MobEffect> effect, int size) {
        Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        Identifier spriteId = effectId != null
                ? Identifier.fromNamespaceAndPath(effectId.getNamespace(), "mob_effect/" + effectId.getPath())
                : Identifier.withDefaultNamespace("mob_effect/speed");
        return JadeUI.sprite(spriteId, size, size);
    }
}
