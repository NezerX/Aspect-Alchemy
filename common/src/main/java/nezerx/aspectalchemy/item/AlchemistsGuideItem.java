package nezerx.aspectalchemy.item;

import dev.architectury.platform.Platform;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;

import java.util.function.Consumer;

public class AlchemistsGuideItem extends Item {
    public AlchemistsGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            ClientGuideState.setActiveSource(null, hand);
        } else if (player instanceof ServerPlayer serverPlayer) {
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconCompat.openGuide(serverPlayer);
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable("message.aspectalchemy.modonomicon_missing"));
            }
        }

        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(
                Component.translatable("tooltip.aspectalchemy.alchemists_guide_alias")
                        .withStyle(ChatFormatting.GRAY)
        );
    }
}
