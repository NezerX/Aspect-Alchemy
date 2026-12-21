package nezerx.aspectalchemy.compat.modonomicon;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.Identifier;

/**
 * Isolated client-only advancement lookup so {@link AdvancementBookCondition} never
 * references client classes on a dedicated server.
 */
final class ClientAdvancementCheck {
    private ClientAdvancementCheck() {}

    static boolean isDone(Identifier advancementId) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) {
            return false;
        }
        ClientAdvancements advancements = connection.getAdvancements();
        AdvancementHolder holder = advancements.get(advancementId);
        if (holder == null) {
            return false;
        }
        AdvancementProgress progress = advancements.progress().get(holder);
        return progress != null && progress.isDone();
    }
}
