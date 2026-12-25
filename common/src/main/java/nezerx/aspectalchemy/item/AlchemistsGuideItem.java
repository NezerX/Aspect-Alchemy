package nezerx.aspectalchemy.item;

import dev.architectury.platform.Platform;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;

import java.util.List;

public class AlchemistsGuideItem extends Item {

    public AlchemistsGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide) {
            ClientGuideState.setActiveSource(null, hand);
        } else if (player instanceof ServerPlayer serverPlayer) {
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconCompat.openGuide(serverPlayer);
            } else {
                serverPlayer.displayClientMessage(
                        Component.translatable("message.aspectalchemy.modonomicon_missing"),
                        true
                );
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(
                Component.translatable("tooltip.aspectalchemy.alchemists_guide_alias")
                        .withStyle(ChatFormatting.GRAY)
        );
    }
}
