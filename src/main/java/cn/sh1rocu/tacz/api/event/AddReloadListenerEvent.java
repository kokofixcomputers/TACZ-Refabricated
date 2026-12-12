package cn.sh1rocu.tacz.api.event;

import com.google.common.collect.ImmutableList;
import com.tacz.guns.GunMod;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class AddReloadListenerEvent extends BaseEvent {
    private final List<PreparableReloadListener> listeners = new ArrayList<>();
    private final ReloadableServerResources serverResources;
    private final HolderLookup.Provider registryAccess;

    public static Event<Callback> CALLBACK = EventFactory.createArrayBacked(Callback.class, callbacks -> ((event) -> {
        for (Callback e : callbacks) {
            e.post(event);
        }
    }));

    public interface Callback {
        void post(AddReloadListenerEvent event);
    }

    public AddReloadListenerEvent(ReloadableServerResources serverResources, HolderLookup.Provider registryAccess) {
        this.serverResources = serverResources;
        this.registryAccess = registryAccess;
    }

    public ReloadableServerResources getServerResources() {
        return serverResources;
    }

    public HolderLookup.Provider getRegistryAccess() {
        return registryAccess;
    }

    public void addListener(PreparableReloadListener listener) {
        listeners.add(new WrappedStateAwareListener(listener));
    }

    public List<PreparableReloadListener> getListeners() {
        return ImmutableList.copyOf(listeners);
    }

    private static class WrappedStateAwareListener implements PreparableReloadListener {
        private final PreparableReloadListener wrapped;

        private WrappedStateAwareListener(final PreparableReloadListener wrapped) {
            this.wrapped = wrapped;
        }

        @Override
        public void prepareSharedState(final SharedState currentReload) {
            wrapped.prepareSharedState(currentReload);
        }

        @Override
        public String getName() {
            return wrapped.getName();
        }

        @Override
        public CompletableFuture<Void> reload(final SharedState currentReload, final Executor taskExecutor, final PreparationBarrier preparationBarrier, final Executor reloadExecutor) {
            if (FabricLoader.getInstance().isModLoaded(GunMod.MOD_ID))
                return wrapped.reload(currentReload, taskExecutor, preparationBarrier, reloadExecutor);
            else
                return CompletableFuture.completedFuture(null);
        }
    }
}
