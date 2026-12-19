package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

// 26.3 Fabric API's ResourceLoader (reload listeners by id); 1.21 has ResourceManagerHelper.
public final class ResourceLoader {
	private final ResourceManagerHelper helper;

	private ResourceLoader(ResourceManagerHelper helper) {
		this.helper = helper;
	}

	public static ResourceLoader get(PackType type) {
		return new ResourceLoader(ResourceManagerHelper.get(type));
	}

	public void registerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		helper.registerReloadListener(new IdentifiableResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return id;
			}

			@Override
			public CompletableFuture<Void> reload(PreparableReloadListener.PreparationBarrier barrier, ResourceManager manager,
					ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler, Executor prepareExecutor, Executor applyExecutor) {
				return listener.reload(barrier, manager, prepareProfiler, applyProfiler, prepareExecutor, applyExecutor);
			}
		});
	}
}
*///?}
