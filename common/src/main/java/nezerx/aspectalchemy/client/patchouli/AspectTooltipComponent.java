package nezerx.aspectalchemy.client.patchouli;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.ICustomComponent;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public class AspectTooltipComponent implements ICustomComponent {

    public String item_id;
    public int width = 18;
    public int height = 18;

    private transient int compX, compY;
    private transient ItemStack stack = ItemStack.EMPTY;

    @Override
    public void onVariablesAvailable(UnaryOperator<IVariable> lookup, HolderLookup.Provider registries) {
        if (item_id != null && !item_id.isEmpty()) {
            // Используем новый метод wrap с передачей registries, как в твоем IVariable.java
            IVariable wrappedId = IVariable.wrap(item_id, registries);
            String resolvedId = lookup.apply(wrappedId).asString();

            if (resolvedId != null && !resolvedId.isEmpty()) {
                Identifier id = Identifier.tryParse(resolvedId);
                if (id != null) {
                    var item = BuiltInRegistries.ITEM.getValue(id);
                    stack = new ItemStack(item);
                }
            }
        }
    }

    @Override
    public void build(int componentX, int componentY, int pageNum) {
        this.compX = componentX;
        this.compY = componentY;
    }

    @Override
    public void onDisplayed(IComponentRenderContext context) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, IComponentRenderContext context, float pticks, int mouseX, int mouseY) {
        if (stack.isEmpty()) return;
        context.renderItemStack(graphics, compX, compY, -1, -1, stack);
        if (!context.isAreaHovered(mouseX, mouseY, compX, compY, width, height)) return;
        context.setHoverTooltipComponents(buildTooltip());
    }

    private List<Component> buildTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(stack.getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));

        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(stack.getItem());
        if (aspects.isEmpty()) return lines;

        Identifier itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
        for (AspectAlchemyData.AspectEntry entry : aspects) {
            Identifier effectKey = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect().value());
            if (effectKey != null && ClientDiscoveryCache.isDiscovered(itemKey, effectKey)) {
                String power = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .append(entry.effect().value().getDisplayName())
                        .append(power)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.literal("- ???").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return lines;
    }
}