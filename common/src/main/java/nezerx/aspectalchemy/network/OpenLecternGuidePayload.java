package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;
import nezerx.aspectalchemy.item.GuideBookmark;

import java.util.Optional;

public record OpenLecternGuidePayload(
        BlockPos lecternPos,
        Optional<GuideBookmark> bookmark
) {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "open_lectern_guide");

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.lecternPos);
        if (this.bookmark.isPresent()) {
            buf.writeBoolean(true);
            this.bookmark.get().encode(buf);
        } else {
            buf.writeBoolean(false);
        }
    }

    public static OpenLecternGuidePayload decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean hasBm = buf.readBoolean();
        Optional<GuideBookmark> bm = hasBm ? Optional.of(GuideBookmark.decode(buf)) : Optional.empty();
        return new OpenLecternGuidePayload(pos, bm);
    }

    public static void handleClient(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        OpenLecternGuidePayload payload = decode(buf);
        context.queue(() -> {
            ClientGuideState.setActiveSource(payload.lecternPos(), null);
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconClientCompat.openGuideAtBookmark(payload.bookmark().orElse(null));
            } else if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.aspectalchemy.modonomicon_missing"),
                        true
                );
            }
        });
    }
}
