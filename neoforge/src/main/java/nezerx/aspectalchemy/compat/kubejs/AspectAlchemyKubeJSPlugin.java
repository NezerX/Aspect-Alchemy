package nezerx.aspectalchemy.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.ScriptManager;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import nezerx.aspectalchemy.data.AspectReloadListener;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional NeoForge-only KubeJS plugin (KubeJS 2101.x on MC 1.21.1 has no Fabric builds).
 * Registered via {@code kubejs.plugins.txt}.
 */
public class AspectAlchemyKubeJSPlugin implements KubeJSPlugin {
    private static final AtomicBoolean HOOK_REGISTERED = new AtomicBoolean(false);

    @Override
    public void init() {
        if (HOOK_REGISTERED.compareAndSet(false, true)) {
            AspectReloadListener.registerPostResolveHook(AspectAlchemyAspectsEvent::applyMutations);
        }
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(AspectAlchemyEvents.GROUP);
    }

    @Override
    public void afterScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType != ScriptType.SERVER) {
            return;
        }
        AspectAlchemyAspectsEvent.clearMutations();
        AspectAlchemyEvents.ASPECTS.post(ScriptType.SERVER, new AspectAlchemyAspectsEvent());

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            // Ensure a single /reload always updates server data, opposing pairs, and connected clients
            AspectReloadListener.onTagsBoundAndReloaded(server);
        }
    }
}
