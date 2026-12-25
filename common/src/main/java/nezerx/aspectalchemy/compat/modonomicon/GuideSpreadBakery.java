package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.Book;
import com.klikli_dev.modonomicon.book.entries.BookContentEntry;
import com.klikli_dev.modonomicon.book.entries.BookEntry;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.bookstate.visual.BookVisualState;
import com.klikli_dev.modonomicon.client.gui.book.BookParentScreen;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryDoublePageScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.klikli_dev.modonomicon.networking.SyncBookUnlockStatesMessage;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Lazily bakes Modonomicon double-page spreads into cached offscreen {@link TextureTarget}s
 * (2x logical resolution: {@code 496x310} side-by-side atlas) so lecterns (and optionally
 * hand-held books) render real live guidebook pages with transparent backgrounds over the
 * user's {@code biblos_alchemeia_book.png} parchment.
 *
 * <p>All bakes happen strictly before world rendering ({@code LevelRenderer#renderLevel @At("HEAD")}),
 * never mid-way inside {@code LecternRenderer#render}.</p>
 */
final class GuideSpreadBakery implements ClientGuideState.SpreadBakeryBridge {
    private static final ResourceLocation GUIDE_BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");
    private static final int PAGE_W = 124;
    private static final int PAGE_H = 155;
    // Pad around each logical page so negative-Y titles (e.g. BookCraftingRecipePageRenderer title1 at y=-5,
    // GuideCatalogToggleButton at y=-1) and bottom text descenders never clip against the FBO edges.
    static final int PAD_X = 3;
    static final int PAD_TOP = 8;
    static final int PAD_BOTTOM = 4;
    static final int CELL_W = PAGE_W + PAD_X * 2;          // 130
    static final int CELL_H = PAGE_H + PAD_TOP + PAD_BOTTOM; // 167
    private static final int BAKE_SCALE = 2;
    private static final int SPREAD_LOGICAL_W = CELL_W * 2; // 260
    private static final int SPREAD_LOGICAL_H = CELL_H;     // 167
    private static final int FBO_W = SPREAD_LOGICAL_W * BAKE_SCALE; // 520
    private static final int FBO_H = SPREAD_LOGICAL_H * BAKE_SCALE; // 334
    private static final int MAX_CACHED_SPREADS = 32;
    private static final long EVICTED_COOLDOWN_MS = 1000L; // ~20 ticks when cache is saturated

    private static boolean bakingNow = false;

    private record CacheKey(
            ResourceLocation entryId,
            int pageIndex,
            int aspectGen,
            int discoveryVersion,
            String langCode
    ) {}

    private static final class BakedEntry {
        final TextureTarget target;
        final ResourceLocation textureId;
        final ClientGuideState.BakedSpread ref;

        BakedEntry(TextureTarget target, ResourceLocation textureId) {
            this.target = target;
            this.textureId = textureId;
            this.ref = new ClientGuideState.BakedSpread(textureId, target.width, target.height);
        }

        void releaseToPool(Deque<TextureTarget> pool) {
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            pool.addLast(this.target);
        }

        void destroy() {
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            this.target.destroyBuffers();
        }
    }

    private static final class TargetTexture extends AbstractTexture {
        private final TextureTarget target;

        TargetTexture(TextureTarget target) {
            this.target = target;
        }

        @Override
        public int getId() {
            return this.target.getColorTextureId();
        }

        @Override
        public void load(ResourceManager manager) {
            // Backed directly by TextureTarget; nothing to load from ResourceManager.
        }

        @Override
        public void close() {
            // Lifecycle owned by BakedEntry.destroy().
        }
    }

    private static final class DummyBookParent implements BookParentScreen {
        private final Book book;

        DummyBookParent(Book book) {
            this.book = book;
        }

        @Override
        public Book getBook() {
            return this.book;
        }

        @Override
        public void onDisplay() {}

        @Override
        public void onClose() {}

        @Override
        public void loadState(BookVisualState state) {}

        @Override
        public void saveState(BookVisualState state) {}

        @Override
        public void onSyncBookUnlockStatesMessage(SyncBookUnlockStatesMessage message) {}
    }

    private static final class HeadlessSpreadScreen extends BookEntryDoublePageScreen {
        HeadlessSpreadScreen(BookParentScreen parent, BookContentEntry entry) {
            super(parent, entry);
            this.width = SPREAD_LOGICAL_W;
            this.height = SPREAD_LOGICAL_H;
            this.bookLeft = 0;
            this.bookTop = 0;
        }

        List<BookPage> unlockedPages() {
            return this.unlockedPages;
        }

        int resolveLeftIndex(int pageIndex) {
            return this.getOpenPagesIndexForPage(Math.max(0, pageIndex));
        }

        @Override
        public int getBookLeft() {
            return 0;
        }

        @Override
        public int getBookTop() {
            return 0;
        }

        @Override
        public void setTooltip(List<Component> tooltip) {}

        @Override
        public void setTooltipStack(ItemStack stack) {}

        @Override
        public void setTooltipStack(com.klikli_dev.modonomicon.fluid.FluidHolder stack) {}

        @Override
        public <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget) {
            return widget;
        }

        @Override
        public void removeRenderableWidgets(Collection<? extends Renderable> renderables) {}
    }

    private final Map<CacheKey, BakedEntry> cache = new LinkedHashMap<>(48, 0.75F, true);
    private final Deque<TextureTarget> targetPool = new ArrayDeque<>();
    private final Map<CacheKey, Long> evictedCooldownUntilMs = new HashMap<>();
    private final LinkedHashSet<CacheKey> pending = new LinkedHashSet<>();
    private int textureCounter = 0;
    private boolean bakingDisabled = false;

    static boolean isBaking() {
        return bakingNow;
    }

    @Override
    public @Nullable ClientGuideState.BakedSpread requestOrGet(GuideBookmark bookmark) {
        if (this.bakingDisabled || bookmark == null || bookmark.entryId() == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        CacheKey key = makeKey(bookmark.entryId(), bookmark.pageIndex());
        BakedEntry existing = this.cache.get(key);
        if (existing != null) {
            this.evictedCooldownUntilMs.remove(key);
            return existing.ref;
        }
        Long cooldownUntil = this.evictedCooldownUntilMs.get(key);
        if (cooldownUntil != null) {
            if (System.currentTimeMillis() < cooldownUntil) {
                return null;
            }
            this.evictedCooldownUntilMs.remove(key);
        }
        this.pending.add(key);
        return null;
    }

    @Override
    public void processPendingBake() {
        if (this.bakingDisabled || this.pending.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Iterator<CacheKey> it = this.pending.iterator();
        CacheKey key = it.next();
        it.remove();
        if (this.cache.containsKey(key)) {
            return;
        }
        bakeOne(key, mc);
    }

    @Override
    public void clear() {
        this.pending.clear();
        this.evictedCooldownUntilMs.clear();
        for (BakedEntry entry : this.cache.values()) {
            entry.destroy();
        }
        this.cache.clear();
        while (!this.targetPool.isEmpty()) {
            this.targetPool.removeFirst().destroyBuffers();
        }
    }

    private static CacheKey makeKey(ResourceLocation entryId, int pageIndex) {
        String lang = Minecraft.getInstance().getLanguageManager().getSelected();
        return new CacheKey(
                entryId,
                Math.max(0, pageIndex),
                AspectAlchemyData.getGeneration(),
                ClientDiscoveryCache.getVersion(),
                lang == null ? "en_us" : lang
        );
    }

    private void bakeOne(CacheKey key, Minecraft mc) {
        TextureTarget target = null;
        ResourceLocation texId = null;
        BookPageRenderer<?> leftRenderer = null;
        BookPageRenderer<?> rightRenderer = null;
        HeadlessSpreadScreen headless = null;

        // Snapshot GL & RenderSystem state cleanly
        int prevFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);
        Matrix4f prevProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting prevSorting = RenderSystem.getVertexSorting();
        float[] prevColor = RenderSystem.getShaderColor().clone();
        boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int[] prevScissorBox = new int[4];
        if (prevScissor) {
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, prevScissorBox);
        }
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        int prevBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int prevBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int prevBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int prevBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int prevActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        boolean prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);

        bakingNow = true;
        try {
            Book book = BookDataManager.get().getBook(GUIDE_BOOK_ID);
            if (book == null) {
                return;
            }
            BookEntry rawEntry = book.getEntry(key.entryId());
            if (!(rawEntry instanceof BookContentEntry contentEntry)) {
                return;
            }

            headless = new HeadlessSpreadScreen(new DummyBookParent(book), contentEntry);
            List<BookPage> pages = headless.unlockedPages();
            if (pages.isEmpty()) {
                return;
            }
            int leftIdx = headless.resolveLeftIndex(key.pageIndex());
            BookPage leftPage = leftIdx < pages.size() ? pages.get(leftIdx) : null;
            BookPage rightPage = leftIdx + 1 < pages.size() ? pages.get(leftIdx + 1) : null;
            if (leftPage == null && rightPage == null) {
                return;
            }

            long nowMs = System.currentTimeMillis();
            evictIfNeeded(nowMs);
            target = this.targetPool.pollFirst();
            if (target == null) {
                target = new TextureTarget(FBO_W, FBO_H, true, Minecraft.ON_OSX);
            }
            target.setFilterMode(GL11.GL_LINEAR);
            target.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);

            if (prevScissor) {
                RenderSystem.disableScissor();
            }
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            Matrix4f ortho = new Matrix4f().setOrtho(0.0F, SPREAD_LOGICAL_W, SPREAD_LOGICAL_H, 0.0F, 1000.0F, 21000.0F);
            RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);

            Matrix4fStack mvStack = RenderSystem.getModelViewStack();
            mvStack.pushMatrix();
            mvStack.identity();
            mvStack.translate(0.0F, 0.0F, -11000.0F);
            RenderSystem.applyModelViewMatrix();

            GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());

            if (leftPage != null) {
                leftRenderer = PageRendererRegistry.getPageRenderer(leftPage.getType()).create(leftPage);
                leftRenderer.onBeginDisplayPage(headless, PAD_X, PAD_TOP);
                graphics.pose().pushPose();
                graphics.pose().translate(PAD_X, PAD_TOP, 0.0F);
                leftRenderer.render(graphics, -9999, -9999, 0.0F);
                graphics.pose().popPose();
            }
            if (rightPage != null) {
                rightRenderer = PageRendererRegistry.getPageRenderer(rightPage.getType()).create(rightPage);
                rightRenderer.onBeginDisplayPage(headless, CELL_W + PAD_X, PAD_TOP);
                graphics.pose().pushPose();
                graphics.pose().translate(CELL_W + PAD_X, PAD_TOP, 0.0F);
                rightRenderer.render(graphics, -9999, -9999, 0.0F);
                graphics.pose().popPose();
            }

            graphics.flush();
            mvStack.popMatrix();
            RenderSystem.applyModelViewMatrix();

            texId = ResourceLocation.fromNamespaceAndPath(
                    AspectAlchemyMod.MOD_ID,
                    "dynamic/guide_spread/" + (this.textureCounter++)
            );
            mc.getTextureManager().register(texId, new TargetTexture(target));

            this.evictedCooldownUntilMs.remove(key);
            this.cache.put(key, new BakedEntry(target, texId));
            target = null; // ownership transferred to cache
            texId = null;
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("Disabling 3D lectern guide page baking after error: {}", t.getMessage());
            this.bakingDisabled = true;
            if (texId != null) {
                mc.getTextureManager().release(texId);
            }
            if (target != null) {
                target.destroyBuffers();
            }
            clear();
        } finally {
            bakingNow = false;
            if (leftRenderer != null && headless != null) {
                try { leftRenderer.onEndDisplayPage(headless); } catch (Throwable ignored) {}
            }
            if (rightRenderer != null && headless != null) {
                try { rightRenderer.onEndDisplayPage(headless); } catch (Throwable ignored) {}
            }
            // Restore GL & RenderSystem state cleanly
            if (prevFbo == mc.getMainRenderTarget().frameBufferId || prevFbo == 0) {
                mc.getMainRenderTarget().bindWrite(true);
            } else {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
                GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            }
            RenderSystem.setProjectionMatrix(prevProj, prevSorting);
            RenderSystem.setShaderColor(prevColor[0], prevColor[1], prevColor[2], prevColor[3]);
            if (prevScissor) {
                RenderSystem.enableScissor(prevScissorBox[0], prevScissorBox[1], prevScissorBox[2], prevScissorBox[3]);
            } else {
                RenderSystem.disableScissor();
            }
            RenderSystem.activeTexture(prevActiveTexture);
            RenderSystem.blendFuncSeparate(prevBlendSrcRgb, prevBlendDstRgb, prevBlendSrcAlpha, prevBlendDstAlpha);
            if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (prevDepth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            RenderSystem.depthMask(prevDepthMask);
            if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        }
    }

    private void evictIfNeeded(long nowMs) {
        if (!this.evictedCooldownUntilMs.isEmpty()) {
            this.evictedCooldownUntilMs.values().removeIf(until -> nowMs >= until);
        }
        while (this.cache.size() >= MAX_CACHED_SPREADS) {
            Iterator<Map.Entry<CacheKey, BakedEntry>> it = this.cache.entrySet().iterator();
            if (!it.hasNext()) {
                break;
            }
            Map.Entry<CacheKey, BakedEntry> oldestEntry = it.next();
            CacheKey oldestKey = oldestEntry.getKey();
            BakedEntry oldest = oldestEntry.getValue();
            it.remove();
            this.evictedCooldownUntilMs.put(oldestKey, nowMs + EVICTED_COOLDOWN_MS);
            oldest.releaseToPool(this.targetPool);
        }
    }
}
