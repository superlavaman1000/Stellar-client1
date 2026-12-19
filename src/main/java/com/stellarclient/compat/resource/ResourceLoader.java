package com.stellarclient.compat.resource;

//? if =1.21.5 {
/*import com.stellarclient.compat.resource.pack.PackActivationType;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;

// 26.3's Fabric resource-loader v1 calls Stellar makes, on 1.21.5's Fabric API (resource-loader v0, ResourceManagerHelper).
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
					Executor background, Executor game) {
				return listener.reload(barrier, manager, background, game);
			}
		});
	}

	public static boolean registerBuiltinPack(ResourceLocation id, ModContainer mod, Component name, PackActivationType type) {
		return ResourceManagerHelper.registerBuiltinResourcePack(id, mod, name, ResourcePackActivationType.valueOf(type.name()));
	}
}
*///?} else if =1.21.4 {
/*import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

// Fabric's resource loader v1 for older Minecraft, on top of v0's ResourceManagerHelper.
public final class ResourceLoader {
	private final PackType type;

	private ResourceLoader(PackType type) {
		this.type = type;
	}

	public static ResourceLoader get(PackType type) {
		return new ResourceLoader(type);
	}

	public void registerReloadListener(Identifier id, ResourceManagerReloadListener listener) {
		ResourceManagerHelper.get(type).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return id;
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				listener.onResourceManagerReload(manager);
			}
		});
	}

	public static boolean registerBuiltinPack(Identifier id, ModContainer mod, Component name, PackActivationType activation) {
		ResourcePackActivationType type = switch (activation) {
			case DEFAULT_ENABLED -> ResourcePackActivationType.DEFAULT_ENABLED;
			case ALWAYS_ENABLED -> ResourcePackActivationType.ALWAYS_ENABLED;
			default -> ResourcePackActivationType.NORMAL;
		};
		return ResourceManagerHelper.registerBuiltinResourcePack(id, mod, name, type);
	}
}
*///?}
