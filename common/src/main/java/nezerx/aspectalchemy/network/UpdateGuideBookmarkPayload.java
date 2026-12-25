package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.GuideBookmark;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public record UpdateGuideBookmarkPayload(
        Optional<BlockPos> lecternPos,
        boolean offHand,
        GuideBookmark bookmark
) implements CustomPacketPayload {

    private static final int MAX_PAGE_INDEX = 256;
    private static final long MIN_UPDATE_INTERVAL_TICKS = 2L;
    private static final Map<UUID, Long> LAST_UPDATE_TICK = new ConcurrentHashMap<>();

    public static void clearThrottle(UUID playerId) {
        LAST_UPDATE_TICK.remove(playerId);
    }

    public static final Type<UpdateGuideBookmarkPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "update_guide_bookmark")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateGuideBookmarkPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public UpdateGuideBookmarkPayload decode(RegistryFriendlyByteBuf buf) {
                    boolean hasLectern = buf.readBoolean();
                    Optional<BlockPos> lectern = hasLectern ? Optional.of(buf.readBlockPos()) : Optional.empty();
                    boolean offHand = buf.readBoolean();
                    GuideBookmark bookmark = GuideBookmark.STREAM_CODEC.decode(buf);
                    return new UpdateGuideBookmarkPayload(lectern, offHand, bookmark);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, UpdateGuideBookmarkPayload payload) {
                    if (payload.lecternPos().isPresent()) {
                        buf.writeBoolean(true);
                        buf.writeBlockPos(payload.lecternPos().get());
                    } else {
                        buf.writeBoolean(false);
                    }
                    buf.writeBoolean(payload.offHand());
                    GuideBookmark.STREAM_CODEC.encode(buf, payload.bookmark());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(UpdateGuideBookmarkPayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer player)) {
                return;
            }
            Identifier entryId = payload.bookmark().entryId();
            if (entryId == null || !AspectAlchemyMod.MOD_ID.equals(entryId.getNamespace())) {
                return;
            }
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            UUID uuid = player.getUUID();
            long now = level.getGameTime();
            Long lastTick = LAST_UPDATE_TICK.get(uuid);
            if (lastTick != null && now >= lastTick && (now - lastTick) < MIN_UPDATE_INTERVAL_TICKS) {
                return;
            }
            LAST_UPDATE_TICK.put(uuid, now);

            GuideBookmark clean = new GuideBookmark(entryId, Math.clamp(payload.bookmark().pageIndex(), 0, MAX_PAGE_INDEX));

            if (payload.lecternPos().isPresent()) {
                BlockPos pos = payload.lecternPos().get();
                if (!level.isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0D || !player.mayInteract(level, pos)) {
                    return;
                }
                if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern
                        && lectern.getBook().is(ModItems.ALCHEMISTS_GUIDE.get())) {
                    lectern.getBook().set(ModDataComponents.GUIDE_BOOKMARK.get(), clean);
                    lectern.setChanged();
                    BlockState state = level.getBlockState(pos);
                    level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
                }
            } else {
                InteractionHand hand = payload.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(ModItems.ALCHEMISTS_GUIDE.get())) {
                    stack.set(ModDataComponents.GUIDE_BOOKMARK.get(), clean);
                }
            }
        });
    }
}
