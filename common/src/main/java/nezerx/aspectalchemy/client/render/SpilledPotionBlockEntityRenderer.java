package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import nezerx.aspectalchemy.block.SpilledPotionBlock;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.init.ModBlocks;
import org.jetbrains.annotations.Nullable;

/**
 * Renders {@code aspectalchemy:spilled_potion} as a smooth, sloped water-like sheet using
 * animated {@code minecraft:block/water_still} and {@code minecraft:block/water_flow} sprites
 * tinted with the spill's live RGB color.
 */
public class SpilledPotionBlockEntityRenderer
        implements BlockEntityRenderer<SpilledPotionBlockEntity, SpilledPotionBlockEntityRenderer.SpilledPotionRenderState> {

    private static final Identifier WATER_STILL_SPRITE =
            Identifier.withDefaultNamespace("block/water_still");
    private static final Identifier WATER_FLOW_SPRITE =
            Identifier.withDefaultNamespace("block/water_flow");

    private static final int ALPHA = 205;
    private static final float BOTTOM_LIFT = 0.001F;
    private static final float FLOW_FLAT_EPS = 0.001F;
    private static final int[][] NW_OFFSETS = {{0, 0}, {-1, -1}, {0, -1}, {-1, 0}};
    private static final int[][] NE_OFFSETS = {{0, 0}, {1, -1}, {0, -1}, {1, 0}};
    private static final int[][] SW_OFFSETS = {{0, 0}, {-1, 1}, {0, 1}, {-1, 0}};
    private static final int[][] SE_OFFSETS = {{0, 0}, {1, 1}, {0, 1}, {1, 0}};

    public static final class SpilledPotionRenderState extends BlockEntityRenderState {
        public boolean valid;
        public int rgb;
        public boolean spillAbove;
        public boolean isFalling;
        public boolean renderBottom;
        public float yBottom;
        public float nw;
        public float ne;
        public float sw;
        public float se;
        public boolean renderNorth;
        public boolean renderSouth;
        public boolean renderWest;
        public boolean renderEast;
    }

    private final SpriteGetter sprites;

    public SpilledPotionBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public SpilledPotionRenderState createRenderState() {
        return new SpilledPotionRenderState();
    }

    @Override
    public void extractRenderState(
            SpilledPotionBlockEntity be,
            SpilledPotionRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        Level level = be.getLevel();
        BlockState blockState = be.getBlockState();
        if (level == null || !blockState.is(ModBlocks.SPILLED_POTION.get())) {
            state.valid = false;
            return;
        }
        BlockPos pos = be.getBlockPos();
        state.valid = true;
        state.rgb = be.getColor();
        state.spillAbove = level.getBlockState(pos.above()).is(ModBlocks.SPILLED_POTION.get());
        state.isFalling = blockState.getValue(SpilledPotionBlock.FALLING);
        float ownHeight = getOwnHeight(level, pos, blockState);

        if (state.spillAbove || state.isFalling) {
            state.nw = state.ne = state.sw = state.se = 1.0F;
        } else {
            BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
            state.nw = calculateCornerHeight(level, pos, NW_OFFSETS, samplePos);
            state.ne = calculateCornerHeight(level, pos, NE_OFFSETS, samplePos);
            state.sw = calculateCornerHeight(level, pos, SW_OFFSETS, samplePos);
            state.se = calculateCornerHeight(level, pos, SE_OFFSETS, samplePos);
        }

        BlockState belowState = level.getBlockState(pos.below());
        boolean solidBelow = belowState.isSolidRender();
        state.yBottom = solidBelow ? BOTTOM_LIFT : 0.0F;
        state.renderBottom = !solidBelow && !belowState.is(ModBlocks.SPILLED_POTION.get());
        state.renderNorth = shouldRenderSide(level, pos, Direction.NORTH, ownHeight, state.isFalling);
        state.renderSouth = shouldRenderSide(level, pos, Direction.SOUTH, ownHeight, state.isFalling);
        state.renderWest = shouldRenderSide(level, pos, Direction.WEST, ownHeight, state.isFalling);
        state.renderEast = shouldRenderSide(level, pos, Direction.EAST, ownHeight, state.isFalling);
    }

    @Override
    public void submit(
            SpilledPotionRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState
    ) {
        if (!state.valid) {
            return;
        }
        int r = (state.rgb >> 16) & 0xFF;
        int g = (state.rgb >> 8) & 0xFF;
        int b = state.rgb & 0xFF;
        int light = state.lightCoords;

        TextureAtlasSprite stillSprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, WATER_STILL_SPRITE));
        TextureAtlasSprite flowSprite = this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, WATER_FLOW_SPRITE));

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, vc) -> {
            float nw = state.nw;
            float ne = state.ne;
            float sw = state.sw;
            float se = state.se;
            float yBottom = state.yBottom;

            if (!state.spillAbove) {
                float flowX = state.isFalling ? 0.0F : ((nw + sw) - (ne + se));
                float flowZ = state.isFalling ? 0.0F : ((nw + ne) - (sw + se));
                if (Math.abs(flowX) + Math.abs(flowZ) < FLOW_FLAT_EPS) {
                    float u0 = stillSprite.getU0();
                    float u1 = stillSprite.getU1();
                    float v0 = stillSprite.getV0();
                    float v1 = stillSprite.getV1();
                    emitQuad(vc, pose,
                            0.0F, nw, 0.0F, u0, v0,
                            0.0F, sw, 1.0F, u0, v1,
                            1.0F, se, 1.0F, u1, v1,
                            1.0F, ne, 0.0F, u1, v0,
                            r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                            0.0F, 1.0F, 0.0F);
                } else {
                    float angle = (float) Mth.atan2(flowZ, flowX) - ((float) Math.PI / 2.0F);
                    float sin = Mth.sin(angle) * 0.25F;
                    float cos = Mth.cos(angle) * 0.25F;
                    float u0 = flowSprite.getU(0.5F + (-cos - sin));
                    float v0 = flowSprite.getV(0.5F + (-cos + sin));
                    float u1 = flowSprite.getU(0.5F + (-cos + sin));
                    float v1 = flowSprite.getV(0.5F + (cos + sin));
                    float u2 = flowSprite.getU(0.5F + (cos + sin));
                    float v2 = flowSprite.getV(0.5F + (cos - sin));
                    float u3 = flowSprite.getU(0.5F + (cos - sin));
                    float v3 = flowSprite.getV(0.5F + (-cos - sin));
                    emitQuad(vc, pose,
                            0.0F, nw, 0.0F, u0, v0,
                            0.0F, sw, 1.0F, u1, v1,
                            1.0F, se, 1.0F, u2, v2,
                            1.0F, ne, 0.0F, u3, v3,
                            r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                            0.0F, 1.0F, 0.0F);
                }
            }

            if (state.renderBottom) {
                float u0 = stillSprite.getU0();
                float u1 = stillSprite.getU1();
                float v0 = stillSprite.getV0();
                float v1 = stillSprite.getV1();
                emitQuad(vc, pose,
                        0.0F, yBottom, 1.0F, u0, v1,
                        0.0F, yBottom, 0.0F, u0, v0,
                        1.0F, yBottom, 0.0F, u1, v0,
                        1.0F, yBottom, 1.0F, u1, v1,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        0.0F, -1.0F, 0.0F);
            }

            float su0 = flowSprite.getU(0.0F);
            float su1 = flowSprite.getU(0.5F);
            float svBot = flowSprite.getV(0.5F);

            if (state.renderNorth) {
                float vNE = flowSprite.getV((1.0F - ne) * 0.5F);
                float vNW = flowSprite.getV((1.0F - nw) * 0.5F);
                emitQuad(vc, pose,
                        1.0F, ne, 0.0F, su0, vNE,
                        1.0F, yBottom, 0.0F, su0, svBot,
                        0.0F, yBottom, 0.0F, su1, svBot,
                        0.0F, nw, 0.0F, su1, vNW,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        0.0F, 0.0F, -1.0F);
            }
            if (state.renderSouth) {
                float vSW = flowSprite.getV((1.0F - sw) * 0.5F);
                float vSE = flowSprite.getV((1.0F - se) * 0.5F);
                emitQuad(vc, pose,
                        0.0F, sw, 1.0F, su0, vSW,
                        0.0F, yBottom, 1.0F, su0, svBot,
                        1.0F, yBottom, 1.0F, su1, svBot,
                        1.0F, se, 1.0F, su1, vSE,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        0.0F, 0.0F, 1.0F);
            }
            if (state.renderWest) {
                float vNW = flowSprite.getV((1.0F - nw) * 0.5F);
                float vSW = flowSprite.getV((1.0F - sw) * 0.5F);
                emitQuad(vc, pose,
                        0.0F, nw, 0.0F, su0, vNW,
                        0.0F, yBottom, 0.0F, su0, svBot,
                        0.0F, yBottom, 1.0F, su1, svBot,
                        0.0F, sw, 1.0F, su1, vSW,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        -1.0F, 0.0F, 0.0F);
            }
            if (state.renderEast) {
                float vSE = flowSprite.getV((1.0F - se) * 0.5F);
                float vNE = flowSprite.getV((1.0F - ne) * 0.5F);
                emitQuad(vc, pose,
                        1.0F, se, 1.0F, su0, vSE,
                        1.0F, yBottom, 1.0F, su0, svBot,
                        1.0F, yBottom, 0.0F, su1, svBot,
                        1.0F, ne, 0.0F, su1, vNE,
                        r, g, b, ALPHA, light, OverlayTexture.NO_OVERLAY,
                        1.0F, 0.0F, 0.0F);
            }
        });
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
        if (neighbor.isSolidRender()) {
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
            } else if (!sampleState.isAir() && !sampleState.canBeReplaced()) {
                // Solid/non-replaceable block does not add weight
            } else {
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
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
