//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.resources.PlayerSkin;

// 1.21.4: the player renderers by skin model (EntityRenderDispatcher keeps them private; EntityRenderDispatcherMixin exposes them).
public interface PlayerRenderers {
	EntityRenderer<?, ?> stellar$playerRenderer(PlayerSkin.Model model);

	static EntityRenderer<?, ?> of(PlayerSkin.Model model) {
		return ((PlayerRenderers) Minecraft.getInstance().getEntityRenderDispatcher()).stellar$playerRenderer(model);
	}
}
*///?}
