package com.stellarclient.mixin.compat;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
//? if =1.21.2 {
/*import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.gen.Accessor;
*///?}

/** Empty on every family but 1.21.2: there the menus' player preview needs the player renderers (compat.GuiEntity). */
@Mixin(EntityRenderDispatcher.class)
public interface EntityRenderDispatcherCompatAccessor {
	//? if =1.21.2 {
	/*@Accessor("playerRenderers")
	Map<PlayerSkin.Model, EntityRenderer<?, ?>> stellar$playerRenderers();
	*///?}
}
