package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.PlacedBottleLayout;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.block.entity.PlacedBottlesBlockEntity;
import nezerx.aspectalchemy.init.ModBlocks;

public record PlaceBottlePayload(
        BlockPos clickedPos,
        Direction face,
        InteractionHand hand,
        float localX,
        float localZ
) {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "place_bottle");

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.clickedPos);
        buf.writeVarInt(this.face.get3DDataValue());
        buf.writeBoolean(this.hand == InteractionHand.MAIN_HAND);
        buf.writeFloat(this.localX);
        buf.writeFloat(this.localZ);
    }

    public static PlaceBottlePayload decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int faceId = buf.readVarInt();
        Direction face = (faceId >= 0 && faceId < 6) ? Direction.from3DDataValue(faceId) : null;
        InteractionHand hand = buf.readBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        float localX = buf.readFloat();
        float localZ = buf.readFloat();
        return new PlaceBottlePayload(pos, face, hand, localX, localZ);
    }

    public static void handleServer(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        PlaceBottlePayload payload = decode(buf);
        context.queue(() -> {
            if (payload.face() == null) {
                return;
            }
            if (!(context.getPlayer() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (player.isSpectator()) {
                return;
            }
            if (PlacedBottleLayout.isServerOnCooldown(player.getUUID(), level.getGameTime())) {
                return;
            }
            BlockPos clickedPos = payload.clickedPos();
            if (!level.isLoaded(clickedPos)
                    || player.distanceToSqr(clickedPos.getX() + 0.5, clickedPos.getY() + 0.5, clickedPos.getZ() + 0.5) > 64.0D) {
                return;
            }
            ItemStack held = player.getItemInHand(payload.hand());
            if (!PlacedBottlesBlock.isPlaceableBottle(held)) {
                return;
            }

            float lx = Float.isFinite(payload.localX()) ? Math.max(0.0f, Math.min(1.0f, payload.localX())) : 0.5f;
            float lz = Float.isFinite(payload.localZ()) ? Math.max(0.0f, Math.min(1.0f, payload.localZ())) : 0.5f;
            int preferred = PlacedBottlesBlock.quadrantFromLocal(lx, lz);
            float yaw = player.getDirection().toYRot();

            BlockState clickedState = level.getBlockState(clickedPos);
            BlockPos targetPos = clickedState.is(ModBlocks.PLACED_BOTTLES.get())
                    ? clickedPos
                    : clickedPos.relative(payload.face());

            if (!level.isLoaded(targetPos) || !level.mayInteract(player, targetPos)) {
                return;
            }

            BlockState targetState = level.getBlockState(targetPos);
            if (targetState.is(ModBlocks.PLACED_BOTTLES.get())) {
                if (!(level.getBlockEntity(targetPos) instanceof PlacedBottlesBlockEntity be)) {
                    return;
                }
                int slot = be.findEmptySlot(preferred, lx, lz);
                if (slot < 0) {
                    return;
                }
                if (be.setSlot(slot, held, yaw)) {
                    PlacedBottleLayout.markServerInteraction(player.getUUID(), level.getGameTime());
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, targetPos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.65F, 1.15F);
                    level.gameEvent(player, GameEvent.BLOCK_CHANGE, targetPos);
                }
                return;
            }

            if (!targetState.isAir() && !targetState.canBeReplaced()) {
                return;
            }
            if (!PlacedBottlesBlock.canSupportBottles(level, targetPos)) {
                return;
            }

            BlockState placedState = ModBlocks.PLACED_BOTTLES.get().defaultBlockState();
            if (!level.setBlock(targetPos, placedState, Block.UPDATE_ALL)) {
                return;
            }
            boolean placed = false;
            if (level.getBlockEntity(targetPos) instanceof PlacedBottlesBlockEntity be) {
                int slot = be.findEmptySlot(preferred, lx, lz);
                if (slot >= 0 && be.setSlot(slot, held, yaw)) {
                    placed = true;
                    PlacedBottleLayout.markServerInteraction(player.getUUID(), level.getGameTime());
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, targetPos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.65F, 1.05F);
                    level.gameEvent(player, GameEvent.BLOCK_PLACE, targetPos);
                }
            }
            if (!placed) {
                level.removeBlock(targetPos, false);
            }
        });
    }
}
