package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import java.util.List;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 1.21.5: a screen's vanilla widgets, so UiScreen can draw them without Screen.render drawing the background again.
@Mixin(Screen.class)
public interface ScreenRenderablesAccessor {
	@Accessor("renderables")
	List<Renderable> stellar$renderables();
}
*///?}
