package nezerx.aspectalchemy.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;

public final class CauldronClientEffects {
    private CauldronClientEffects() {}

    public static void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.is(Blocks.WATER_CAULDRON)) return;

        CauldronVisualState visual = ClientCauldronCache.get(level.dimension().identifier(), pos);
        boolean boiling = visual != null ? visual.boiling() : CauldronManager.hasHeatSourceBelow(level, pos);
        boolean hasBrewedEffects = visual != null && visual.hasBrewedEffects();
        if (!boiling && !hasBrewedEffects) return;

        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        double surfaceY = pos.getY() + (6.0 + fillLevel * 3.0) / 16.0;

        if (boiling) {
            for (int i = 0; i < 2; i++) {
                double bx = pos.getX() + 0.25 + random.nextDouble() * 0.5;
                double bz = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
                level.addParticle(ParticleTypes.BUBBLE_POP, bx, surfaceY, bz, 0.0, 0.04, 0.0);
            }
            if (random.nextInt(2) == 0) {
                double sx = pos.getX() + 0.3 + random.nextDouble() * 0.4;
                double sz = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
                level.addParticle(ParticleTypes.SMOKE, sx, surfaceY + 0.05, sz, 0.0, 0.03, 0.0);
            }
        }

        if (hasBrewedEffects) {
            int argb = 0xFF000000 | (visual.waterColor() & 0x00FFFFFF);
            double px = pos.getX() + 0.25 + random.nextDouble() * 0.5;
            double py = surfaceY + random.nextDouble() * 0.15;
            double pz = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
            level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, argb), px, py, pz, 0.0, 0.0, 0.0);
        }
    }
}
