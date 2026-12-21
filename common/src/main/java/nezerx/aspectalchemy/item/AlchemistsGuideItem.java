package nezerx.aspectalchemy.item;

import dev.architectury.platform.Platform;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconCompat;

public class AlchemistsGuideItem extends Item {
    public AlchemistsGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconCompat.openGuide(serverPlayer);
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable("message.aspectalchemy.modonomicon_missing"));
            }
        }

        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }
}
