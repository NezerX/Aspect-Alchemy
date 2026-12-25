package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.compat.modonomicon.ModonomiconClientCompat;
import nezerx.aspectalchemy.item.GuideBookmark;

import java.util.Optional;

public record OpenLecternGuidePayload(
        BlockPos lecternPos,
        Optional<GuideBookmark> bookmark
) implements CustomPacketPayload {

    public static final Type<OpenLecternGuidePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "open_lectern_guide")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenLecternGuidePayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public OpenLecternGuidePayload decode(RegistryFriendlyByteBuf buf) {
                    BlockPos pos = buf.readBlockPos();
                    boolean hasBm = buf.readBoolean();
                    Optional<GuideBookmark> bm = hasBm ? Optional.of(GuideBookmark.STREAM_CODEC.decode(buf)) : Optional.empty();
                    return new OpenLecternGuidePayload(pos, bm);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, OpenLecternGuidePayload payload) {
                    buf.writeBlockPos(payload.lecternPos());
                    if (payload.bookmark().isPresent()) {
                        buf.writeBoolean(true);
                        GuideBookmark.STREAM_CODEC.encode(buf, payload.bookmark().get());
                    } else {
                        buf.writeBoolean(false);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(OpenLecternGuidePayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ClientGuideState.setActiveSource(payload.lecternPos(), null);
            if (Platform.isModLoaded("modonomicon")) {
                ModonomiconClientCompat.openGuideAtBookmark(payload.bookmark().orElse(null));
            } else {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.aspectalchemy.modonomicon_missing"),
                        true
                );
            }
        });
    }
}
