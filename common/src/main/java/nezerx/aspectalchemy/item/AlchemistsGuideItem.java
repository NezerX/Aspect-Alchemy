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
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class AlchemistsGuideItem extends Item {

    public AlchemistsGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (Platform.isModLoaded("modonomicon")) {
            if (level.isClientSide) {
                nezerx.aspectalchemy.client.ClientGuideState.setActiveSource(null, hand);
                ModonomiconCompat.openGuideAtBookmarkClient(GuideBookmark.get(stack));
            }
        } else if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.aspectalchemy.modonomicon_missing"),
                    true
            );
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.aspectalchemy.alchemists_guide_alias")
                .withStyle(ChatFormatting.GRAY));
    }
}