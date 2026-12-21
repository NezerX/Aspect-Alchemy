package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.api.multiblock.Multiblock;
import com.klikli_dev.modonomicon.client.ClientTicks;
import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.button.VisualizeButton;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.MultiblockPreviewRenderer;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.klikli_dev.modonomicon.data.MultiblockDataManager;
import com.klikli_dev.modonomicon.platform.ClientServices;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.util.Collection;
import java.util.List;

/**
 * Client-side renderer for {@link CauldronBasicsPage}.
 * Embeds the live 3D {@code aspectalchemy:boiling_cauldron} multiblock preview,
 * heat sources with {@code 1x / 2x / 3x} speed badges (including 3D lava cauldron),
 * and a concise footer inside Modonomicon's 124x155 page bounds.
 */
public class CauldronBasicsPageRenderer extends BookPageRenderer<CauldronBasicsPage> {
    private static final ResourceLocation BOILING_CAULDRON_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "boiling_cauldron");

    private static final String KEY_HEAT = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat";
    private static final String KEY_HEAT_FIRE = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat_fire";
    private static final String KEY_HEAT_SOUL = "book.aspectalchemy.alchemists_guide.guide.intro.basics.heat_soul";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.intro.basics.footer";

    private static final int CARD_W = 88;
    private static final int CARD_H = 76;
    private static final int CARD_X = (BookEntryScreen.PAGE_WIDTH - CARD_W) / 2;
    private static final int CARD_Y = 14;

    private static final RandomSource RANDOM = RandomSource.create();

    private record HeatEntry(ItemStack stack, String badge, int badgeColor, String customTooltipKey, boolean lavaCauldron3D) {}

    private static final List<HeatEntry> HEAT_ENTRIES = List.of(
            new HeatEntry(new ItemStack(Items.CAMPFIRE), "1\u00D7", 0xFF5A4632, KEY_HEAT_FIRE, false),
            new HeatEntry(new ItemStack(Items.MAGMA_BLOCK), "1\u00D7", 0xFF5A4632, null, false),
            new HeatEntry(new ItemStack(Items.SOUL_CAMPFIRE), "2\u00D7", 0xFF287C88, KEY_HEAT_SOUL, false),
            new HeatEntry(new ItemStack(Items.LAVA_BUCKET), "3\u00D7", 0xFFB84C14, null, false),
            new HeatEntry(ItemStack.EMPTY, "3\u00D7", 0xFFB84C14, "block.minecraft.lava_cauldron", true)
    );

    private Multiblock multiblock;
    private Pair<BlockPos, Collection<Multiblock.SimulateResult>> multiblockSimulation;
    private VisualizeButton visualizeButton;

    public CauldronBasicsPageRenderer(CauldronBasicsPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        this.multiblock = MultiblockDataManager.get().getMultiblock(BOILING_CAULDRON_ID);
        if (this.multiblock != null) {
            this.multiblockSimulation = this.multiblock.simulate(null, BlockPos.ZERO, Rotation.NONE, true, true);
            this.visualizeButton = new VisualizeButton(
                    this.parentScreen,
                    CARD_X + 3,
                    CARD_Y + CARD_H - VisualizeButton.HEIGHT - 3,
                    button -> handleButtonVisualize()
            );
            this.addButton(this.visualizeButton);
        } else {
            this.multiblockSimulation = null;
            this.visualizeButton = null;
        }
    }

    private void handleButtonVisualize() {
        if (this.multiblock == null) {
            return;
        }
        Component label = this.page.hasTitle() ? this.page.getTitle().getComponent() : Component.empty();
        MultiblockPreviewRenderer.setMultiblock(this.multiblock, label, true);
        BookGuiManager.get().closeScreenStack(this.parentScreen);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }

        // 1. Large 3D boiling cauldron multiblock preview (y = 14..90)
        GuidePageRenderUtils.drawCard(graphics, CARD_X, CARD_Y, CARD_W, CARD_H);
        if (this.multiblock != null && this.multiblockSimulation != null) {
            renderMultiblock(graphics);
        }

        // 2. Heat sources row with 1x / 2x / 3x speed badges (y = 95..131)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_HEAT),
                BookEntryScreen.PAGE_WIDTH / 2, 95, 0.78f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );
        int heatSlot = 17;
        int heatStep = 21;
        int heatTotalW = (HEAT_ENTRIES.size() - 1) * heatStep + heatSlot;
        int heatStartX = (BookEntryScreen.PAGE_WIDTH - heatTotalW) / 2;
        int heatY = 104;
        for (int i = 0; i < HEAT_ENTRIES.size(); i++) {
            HeatEntry entry = HEAT_ENTRIES.get(i);
            int sx = heatStartX + i * heatStep;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, heatY, heatSlot, heatSlot);
            GuidePageRenderUtils.drawSlot(graphics, sx, heatY, heatSlot, hov, false);
            if (entry.lavaCauldron3D()) {
                renderMiniLavaCauldron(graphics, sx + heatSlot / 2, heatY + heatSlot / 2, heatSlot);
            } else {
                GuidePageRenderUtils.drawScaledItem(graphics, entry.stack(), sx, heatY, heatSlot, 0.85f);
            }
            GuidePageRenderUtils.drawScaledCenteredText(
                    graphics, this.font, Component.literal(entry.badge()),
                    sx + heatSlot / 2, heatY + heatSlot + 2, 0.72f, entry.badgeColor()
            );
            if (hov) {
                if (entry.customTooltipKey() != null) {
                    this.parentScreen.setTooltip(List.of(Component.translatable(entry.customTooltipKey())));
                } else {
                    this.parentScreen.setTooltipStack(entry.stack());
                }
            }
        }

        // 3. Concise centered footer (y = 140)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 140, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderMiniLavaCauldron(GuiGraphics graphics, int centerX, int centerY, int sizePx) {
        Minecraft mc = Minecraft.getInstance();
        float scale = sizePx / 1.55f;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        PoseStack ps = graphics.pose();
        ps.pushPose();
        ps.translate(centerX, centerY, 120.0f);
        ps.scale(-scale, -scale, -scale);
        ps.mulPose(Axis.XP.rotationDegrees(-28.0f));
        ps.mulPose(Axis.YP.rotationDegrees(40.0f));
        ps.translate(-0.5f, -0.5f, -0.5f);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        mc.getBlockRenderer().renderSingleBlock(
                Blocks.LAVA_CAULDRON.defaultBlockState(),
                ps, buffers, 0xF000F0, OverlayTexture.NO_OVERLAY
        );
        buffers.endBatch();
        ps.popPose();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
    }

    private void renderMultiblock(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        this.multiblock.setLevel(mc.level);

        Vec3i size = this.multiblock.getSize();
        int sizeX = size.getX();
        int sizeY = size.getY();
        int sizeZ = size.getZ();

        // Scale to stay cleanly inside the 88x76 card with top & bottom breathing room.
        float maxX = 78.0f;
        float maxY = 58.0f;
        float diag = (float) Math.sqrt(sizeX * sizeX + sizeZ * sizeZ);
        float scale = -Math.min(maxX / diag, maxY / sizeY);

        int xPos = BookEntryScreen.PAGE_WIDTH / 2;
        int yPos = CARD_Y + CARD_H / 2 + 1;

        PoseStack ps = guiGraphics.pose();
        ps.pushPose();
        ps.translate(xPos, yPos, 100.0f);
        ps.scale(scale, scale, scale);

        // Pitch first, then spin around the exact center of the (sizeX, sizeY, sizeZ) volume.
        ps.mulPose(Axis.XP.rotationDegrees(-30.0f));
        float time = this.parentScreen != null ? this.parentScreen.getTicksInBook() * 0.5f : 0.0f;
        if (!Screen.hasShiftDown()) {
            time += ClientTicks.partialTicks;
        }
        ps.mulPose(Axis.YP.rotationDegrees(time + 45.0f));
        ps.translate(-sizeX / 2.0f, -sizeY / 2.0f, -sizeZ / 2.0f);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        for (Multiblock.SimulateResult r : this.multiblockSimulation.getSecond()) {
            BlockState renderState = r.getStateMatcher().getDisplayedState(ClientTicks.ticks).rotate(Rotation.NONE);
            BlockPos pos = r.getWorldPosition();
            if (pos != null && !renderState.isAir()) {
                ps.pushPose();
                ps.translate(pos.getX(), pos.getY(), pos.getZ());
                ClientServices.MULTIBLOCK.renderBlock(renderState, pos, this.multiblock, ps, buffers, RANDOM);
                ps.popPose();
            }
        }
        buffers.endBatch();
        ps.popPose();
    }
}
