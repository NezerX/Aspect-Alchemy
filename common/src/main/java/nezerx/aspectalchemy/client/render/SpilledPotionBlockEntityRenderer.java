package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.block.SpilledPotionBlock;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.init.ModBlocks;

/**
 * Renders {@code aspectalchemy:spilled_potion} as a smooth, sloped water-like sheet using
 * animated {@code minecraft:block/water_still} and {@code minecraft:block/water_flow} sprites
 * tinted with the spill's live RGB color.
 *
 * <p>Uses 1.20.1 pixel-space {@code TextureAtlasSprite#getU(double)} / {@code getV(double)} (0..16)
 * and {@code VertexConsumer#endVertex()}.
 */
public class SpilledPotionBlockEntityRenderer implements BlockEntityRenderer<SpilledPotionBlockEntity> {
    private static final ResourceLocation WATER_STILL_SPRITE = new ResourceLocation("minecraft", "block/water_still");
    private static final ResourceLocation WATER_FLOW_SPRITE = new ResourceLocation("minecraft", "block/water_flow");

    private static final int ALPHA = 205;
    private static final float BOTTOM_LIFT = 0.001F;
    private static final float FLOW_FLAT_EPS = 0.001F;
    private static final int[][] NW_OFFSETS = {{0, 0}, {-1, -1}, {0, -1}, {-1, 0}};
    private static final int[][] NE_OFFSETS = {{0, 0}, {1, -1}, {0, -1}, {1, 0}};
    private static final int[][] SW_OFFSETS = {{0, 0}, {-1, 1}, {0, 1}, {-1, 0}};
    private static final int[][] SE_OFFSETS = {{0, 0}, {1, 1}, {0, 1}, {1, 0}};

    public SpilledPotionBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            SpilledPotionBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        if (!state.is(ModBlocks.SPILLED_POTION.get())) {
            return;
        }

        int rgb = be.getColor();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        TextureAtlasSprite stillSprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(WATER_STILL_SPRITE);
        TextureAtlasSprite flowSprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(WATER_FLOW_SPRITE);

        boolean spillAbove = level.getBlockState(pos.above()).is(ModBlocks.SPILLED_POTION.get());
        boolean isFalling = state.getValue(SpilledPotionBlock.FALLING);
        float ownHeight = getOwnHeight(level, pos, state);

        float nw;
        float ne;
        float sw;
        float se;
        if (spillAbove || isFalling) {
            nw = ne = sw = se = 1.0F;
        } else {
            BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
            nw = calculateCornerHeight(level, pos, NW_OFFSETS, samplePos);
            ne = calculateCornerHeight(level, pos, NE_OFFSETS, samplePos);
            sw = calculateCornerHeight(level, pos, SW_OFFSETS, samplePos);
            se = calculateCornerHeight(level, pos, SE_OFFSETS, samplePos);
        }

        BlockState belowState = level.getBlockState(pos.below());
        boolean solidBelow = belowState.isSolidRender(level, pos.below());
        float yBottom = solidBelow ? BOTTOM_LIFT : 0.0F;

        int light = LevelRenderer.getLightColor(level, pos);
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose pose = poseStack.last();

        // Top face (CCW when viewed from +Y)
        if (!spillAbove) {
            float flowX = 0.0F;
            float flowZ = 0.0F;
            if (!isFalling) {
                flowX = (nw + sw) - (ne + se);
                flowZ = (nw + ne) - (sw + se);
            }
            if (Math.abs(flowX) + Math.abs(flowZ) < FLOW_FLAT_EPS) {
                float u0 = stillSprite.getU0();
                float u1 = stillSprite.getU1();
                float v0 = stillSprite.getV0();
                float v1 = stillSprite.getV1();
                emitQuad(
                        vc, pose,
                        0.0F, nw, 0.0F, u0, v0,
                        0.0F, sw, 1.0F, u0, v1,
                        1.0F, se, 1.0F, u1, v1,
                        1.0F, ne, 0.0F, u1, v0,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        0.0F, 1.0F, 0.0F
                );
            } else {
                // 1.20.1 pixel-space UV rotation (0..16 center at 8.0, radius 4.0)
                float angle = (float) Mth.atan2(flowZ, flowX) - ((float) Math.PI / 2.0F);
                float sin = Mth.sin(angle) * 4.0F;
                float cos = Mth.cos(angle) * 4.0F;
                float u0 = flowSprite.getU(8.0D + (-cos - sin));
                float v0 = flowSprite.getV(8.0D + (-cos + sin));
                float u1 = flowSprite.getU(8.0D + (-cos + sin));
                float v1 = flowSprite.getV(8.0D + (cos + sin));
                float u2 = flowSprite.getU(8.0D + (cos + sin));
                float v2 = flowSprite.getV(8.0D + (cos - sin));
                float u3 = flowSprite.getU(8.0D + (cos - sin));
                float v3 = flowSprite.getV(8.0D + (-cos - sin));
                emitQuad(
                        vc, pose,
                        0.0F, nw, 0.0F, u0, v0,
                        0.0F, sw, 1.0F, u1, v1,
                        1.0F, se, 1.0F, u2, v2,
                        1.0F, ne, 0.0F, u3, v3,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        0.0F, 1.0F, 0.0F
                );
            }
        }

        // Bottom face (only when exposed, CCW when viewed from -Y)
        if (!solidBelow && !belowState.is(ModBlocks.SPILLED_POTION.get())) {
            float u0 = stillSprite.getU0();
            float u1 = stillSprite.getU1();
            float v0 = stillSprite.getV0();
            float v1 = stillSprite.getV1();
            emitQuad(
                    vc, pose,
                    0.0F, yBottom, 1.0F, u0, v1,
                    0.0F, yBottom, 0.0F, u0, v0,
                    1.0F, yBottom, 0.0F, u1, v0,
                    1.0F, yBottom, 1.0F, u1, v1,
                    r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                    0.0F, -1.0F, 0.0F
            );
        }

        // Side faces (downward-scrolling water_flow, 0..8 px slice in 1.20.1)
        float su0 = flowSprite.getU(0.0D);
        float su1 = flowSprite.getU(8.0D);
        float svBot = flowSprite.getV(8.0D);

        if (shouldRenderSide(level, pos, Direction.NORTH, ownHeight, isFalling)) {
            float vNE = flowSprite.getV((1.0F - ne) * 8.0D);
            float vNW = flowSprite.getV((1.0F - nw) * 8.0D);
            emitQuad(
                    vc, pose,
                    1.0F, ne, 0.0F, su0, vNE,
                    1.0F, yBottom, 0.0F, su0, svBot,
                    0.0F, yBottom, 0.0F, su1, svBot,
                    0.0F, nw, 0.0F, su1, vNW,
                    r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                    0.0F, 0.0F, -1.0F
            );
        }
        if (shouldRenderSide(level, pos, Direction.SOUTH, ownHeight, isFalling)) {
            float vSW = flowSprite.getV((1.0F - sw) * 8.0D);
            float vSE = flowSprite.getV((1.0F - se) * 8.0D);
            emitQuad(
                    vc, pose,
                    0.0F, sw, 1.0F, su0, vSW,
                    0.0F, yBottom, 1.0F, su0, svBot,
                    1.0F, yBottom, 1.0F, su1, svBot,
                    1.0F, se, 1.0F, su1, vSE,
                    r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                    0.0F, 0.0F, 1.0F
            );
        }
        if (shouldRenderSide(level, pos, Direction.WEST, ownHeight, isFalling)) {
            float vNW = flowSprite.getV((1.0F - nw) * 8.0D);
            float vSW = flowSprite.getV((1.0F - sw) * 8.0D);
            emitQuad(
                    vc, pose,
                    0.0F, nw, 0.0F, su0, vNW,
                    0.0F, yBottom, 0.0F, su0, svBot,
                    0.0F, yBottom, 1.0F, su1, svBot,
                    0.0F, sw, 1.0F, su1, vSW,
                    r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                    -1.0F, 0.0F, 0.0F
            );
        }
        if (shouldRenderSide(level, pos, Direction.EAST, ownHeight, isFalling)) {
            float vSE = flowSprite.getV((1.0F - se) * 8.0D);
            float vNE = flowSprite.getV((1.0F - ne) * 8.0D);
            emitQuad(
                    vc, pose,
                    1.0F, se, 1.0F, su0, vSE,
                    1.0F, yBottom, 1.0F, su0, svBot,
                    1.0F, yBottom, 0.0F, su1, svBot,
                    1.0F, ne, 0.0F, su1, vNE,
                    r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                    1.0F, 0.0F, 0.0F
            );
        }
    }

    private static boolean shouldRenderSide(
            Level level,
            BlockPos pos,
            Direction dir,
            float ownHeight,
            boolean isFalling
    ) {
        BlockPos neighborPos = pos.relative(dir);
        BlockState neighbor = level.getBlockState(neighborPos);
        if (neighbor.isSolidRender(level, neighborPos)) {
            return false;
        }
        if (neighbor.is(ModBlocks.SPILLED_POTION.get())) {
            float neighborHeight = getOwnHeight(level, neighborPos, neighbor);
            return !isFalling ? ownHeight > neighborHeight + 0.001F : neighborHeight < 0.999F;
        }
        return true;
    }

    private static float getOwnHeight(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.is(ModBlocks.SPILLED_POTION.get())) {
            return 0.0F;
        }
        if (state.getValue(SpilledPotionBlock.FALLING)
                || level.getBlockState(pos.above()).is(ModBlocks.SPILLED_POTION.get())) {
            return 1.0F;
        }
        return state.getValue(SpilledPotionBlock.LEVEL) / 9.0F;
    }

    private static float calculateCornerHeight(
            BlockGetter level,
            BlockPos origin,
            int[][] offsets,
            BlockPos.MutableBlockPos samplePos
    ) {
        float sum = 0.0F;
        int weight = 0;
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        for (int[] off : offsets) {
            samplePos.set(ox + off[0], oy, oz + off[1]);
            BlockState sampleState = level.getBlockState(samplePos);
            if (sampleState.is(ModBlocks.SPILLED_POTION.get())) {
                samplePos.setY(oy + 1);
                boolean hasAbove = level.getBlockState(samplePos).is(ModBlocks.SPILLED_POTION.get());
                if (hasAbove || sampleState.getValue(SpilledPotionBlock.FALLING)) {
                    return 1.0F;
                }
                float h = sampleState.getValue(SpilledPotionBlock.LEVEL) / 9.0F;
                if (h >= 0.8F) {
                    sum += h * 10.0F;
                    weight += 10;
                } else {
                    sum += h;
                    weight += 1;
                }
            } else if (!sampleState.blocksMotion()) {
                weight += 1;
            }
        }
        return weight == 0 ? 0.0F : sum / weight;
    }

    private static void emitQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int r, int g, int b, int a,
            int light, int overlay,
            float nx, float ny, float nz
    ) {
        vc.vertex(pose.pose(), x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(overlay).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x1, y1, z1).color(r, g, b, a).uv(u1, v1).overlayCoords(overlay).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x2, y2, z2).color(r, g, b, a).uv(u2, v2).overlayCoords(overlay).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x3, y3, z3).color(r, g, b, a).uv(u3, v3).overlayCoords(overlay).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }
}
