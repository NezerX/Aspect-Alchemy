package nezerx.aspectalchemy.compat.modonomicon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;

/**
 * {@link VertexConsumer} wrapper used for {@code aspectalchemy:*} Modonomicon multiblock previews.
 *
 * <p>Modonomicon's {@code GuiMultiblockRenderer} renders blocks through {@code Sheets.*BlockItemSheet()}
 * ({@code core/item.vsh}), which applies {@code minecraft_mix_light(Light0, Light1, Normal, Color)} on top
 * of {@code ModelBlockRenderer}'s {@code CardinalLighting} vertex brightness. That double-shades cauldron
 * and log sides and ignores {@code shade_direction_override: "up"} on campfire flames, darkening them
 * severely. This wrapper removes the redundant vertex brightness scaling, forces fullbright light coords,
 * and maps {@code UP}-overridden / emissive quads (e.g. campfire flames) to the UI light-facing normal
 * {@code (0, -0.8660254, 0.5)} so they render at full brightness at any preview rotation angle.
 */
public final class FullbrightMultiblockVertexConsumer implements VertexConsumer {
    // Normalized normal matching UP after GuiMultiblockRenderer's ZP(180) + XP(-30) transform;
    // evaluates to shade = 1.0 under ITEMS_3D, ITEMS_FLAT, and ENTITY_IN_UI regardless of yaw.
    private static final float FULLBRIGHT_NX = 0.0F;
    private static final float FULLBRIGHT_NY = -0.8660254F;
    private static final float FULLBRIGHT_NZ = 0.5F;

    private final VertexConsumer delegate;

    public FullbrightMultiblockVertexConsumer(VertexConsumer delegate) {
        this.delegate = delegate;
    }

    @Override
    public void putBakedQuad(PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
        instance.setBrightness((short) 255);
        instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);

        Direction shadeDir = quad.materialInfo().shadeDirectionOverride();
        if (shadeDir == null && quad.materialInfo().lightEmission() >= 10) {
            shadeDir = Direction.UP;
        }
        if (shadeDir == Direction.UP) {
            PoseStack.Pose upPose = pose.copy();
            Direction qd = quad.direction();
            float dx = qd.getStepX();
            float dy = qd.getStepY();
            float dz = qd.getStepZ();
            // For any unit axis-aligned face direction qd, M * qd = (FULLBRIGHT_NX, NY, NZ).
            upPose.normal().set(
                    dx * FULLBRIGHT_NX, dx * FULLBRIGHT_NY, dx * FULLBRIGHT_NZ,
                    dy * FULLBRIGHT_NX, dy * FULLBRIGHT_NY, dy * FULLBRIGHT_NZ,
                    dz * FULLBRIGHT_NX, dz * FULLBRIGHT_NY, dz * FULLBRIGHT_NZ
            );
            this.delegate.putBakedQuad(upPose, quad, instance);
            return;
        }
        this.delegate.putBakedQuad(pose, quad, instance);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.delegate.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        this.delegate.setColor(r, g, b, a);
        return this;
    }

    @Override
    public VertexConsumer setColor(int color) {
        this.delegate.setColor(color);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        this.delegate.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        this.delegate.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        this.delegate.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
        this.delegate.setUv3(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        this.delegate.setNormal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        this.delegate.setLineWidth(width);
        return this;
    }
}
