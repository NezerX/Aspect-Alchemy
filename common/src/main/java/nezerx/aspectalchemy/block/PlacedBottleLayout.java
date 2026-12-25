package nezerx.aspectalchemy.block;

import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared deterministic candle-style asymmetric layout (in block units 0..1) and interaction
 * cooldown tracker for {@link PlacedBottlesBlock} and {@code PlacedBottlesBlockEntityRenderer}.
 */
public final class PlacedBottleLayout {
    public static final int INTERACTION_COOLDOWN_TICKS = 5;

    public record SlotTransform(float x, float z, float yawDeg) {}

    // Base asymmetric candle-style clusters in 16ths of a block: {xPx, zPx, baseYawDeg}
    private static final float[][][] BASE_LAYOUTS = new float[][][]{
            {},
            {{8.0f, 8.0f, 0.0f}},
            {{5.2f, 6.0f, -14.0f}, {10.8f, 10.2f, 16.0f}},
            {{4.8f, 5.2f, -16.0f}, {11.2f, 6.2f, 14.0f}, {8.2f, 11.4f, 8.0f}},
            {{4.2f, 4.4f, -15.0f}, {11.4f, 4.8f, 12.0f}, {4.6f, 11.6f, 18.0f}, {11.6f, 11.2f, -12.0f}}
    };

    private static final Map<UUID, Long> SERVER_COOLDOWNS = new ConcurrentHashMap<>();

    private PlacedBottleLayout() {}

    public static SlotTransform getSlotTransform(BlockPos pos, int occupiedRank, int occupiedCount) {
        int count = Math.max(1, Math.min(4, occupiedCount));
        int rank = Math.max(0, Math.min(count - 1, occupiedRank));
        float[] entry = BASE_LAYOUTS[count][rank];

        long hash = mix(pos.getX(), pos.getY(), pos.getZ());
        int quarterTurns = (int) (hash & 3L);

        float xPx = entry[0];
        float zPx = entry[1];
        float yaw = entry[2];

        if (count == 1) {
            float jx = (((hash >> 4) & 7L) - 3.5f) * 0.14f;
            float jz = (((hash >> 8) & 7L) - 3.5f) * 0.14f;
            float jy = (((hash >> 12) & 15L) - 7.5f) * 2.5f;
            xPx += jx;
            zPx += jz;
            yaw += jy;
        } else {
            long slotHash = mix(pos.getX() + rank * 31, pos.getY(), pos.getZ() - rank * 17);
            yaw += (((slotHash >> 2) & 7L) - 3.5f) * 1.4f;
        }

        float dx = xPx - 8.0f;
        float dz = zPx - 8.0f;
        float rx;
        float rz;
        switch (quarterTurns) {
            case 1 -> { rx = -dz; rz = dx; yaw += 90.0f; }
            case 2 -> { rx = -dx; rz = -dz; yaw += 180.0f; }
            case 3 -> { rx = dz; rz = -dx; yaw += 270.0f; }
            default -> { rx = dx; rz = dz; }
        }

        return new SlotTransform((8.0f + rx) / 16.0f, (8.0f + rz) / 16.0f, yaw);
    }

    public static boolean isServerOnCooldown(UUID playerId, long gameTime) {
        Long until = SERVER_COOLDOWNS.get(playerId);
        if (until == null) {
            return false;
        }
        if (gameTime >= until) {
            SERVER_COOLDOWNS.remove(playerId);
            return false;
        }
        return true;
    }

    public static void markServerInteraction(UUID playerId, long gameTime) {
        SERVER_COOLDOWNS.put(playerId, gameTime + INTERACTION_COOLDOWN_TICKS);
    }

    public static void clearServerCooldown(UUID playerId) {
        SERVER_COOLDOWNS.remove(playerId);
    }

    private static long mix(int x, int y, int z) {
        long h = x * 3129871L ^ (long) z * 116129781L ^ (long) y;
        h = h * h * 42317861L + h * 11L;
        return h ^ (h >>> 16);
    }
}
