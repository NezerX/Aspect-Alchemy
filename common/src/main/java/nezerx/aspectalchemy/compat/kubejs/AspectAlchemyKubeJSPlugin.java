package nezerx.aspectalchemy.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.ScriptType;
import nezerx.aspectalchemy.data.AspectReloadListener;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional cross-loader KubeJS 6 plugin (Fabric &amp; Forge 1.20.1).
 * Registered via {@code kubejs.plugins.txt}.
 *
 * <p>In KubeJS 6, {@code ServerScriptManager#wrapResourceManager} calls {@link #onServerReload()}
 * right after reloading server scripts and before vanilla datapack reload listeners and tag binding
 * complete. Mutations are therefore collected here and replayed inside
 * {@link AspectReloadListener#onTagsBoundAndReloaded}, guaranteeing clean {@code /reload} semantics
 * and immediate {@code AspectSyncPayload} sync to all connected clients.
 */
public class AspectAlchemyKubeJSPlugin extends KubeJSPlugin {
    private static final AtomicBoolean HOOK_REGISTERED = new AtomicBoolean(false);

    @Override
    public void init() {
        if (HOOK_REGISTERED.compareAndSet(false, true)) {
            AspectReloadListener.registerPostResolveHook(AspectAlchemyAspectsEvent::applyMutations);
        }
    }

    @Override
    public void registerEvents() {
        AspectAlchemyEvents.GROUP.register();
    }

    @Override
    public void onServerReload() {
        AspectAlchemyAspectsEvent.clearMutations();
        AspectAlchemyEvents.ASPECTS.post(ScriptType.SERVER, new AspectAlchemyAspectsEvent());
    }
}
