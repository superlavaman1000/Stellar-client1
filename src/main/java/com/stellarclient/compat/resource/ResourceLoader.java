//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.resource;

import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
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
