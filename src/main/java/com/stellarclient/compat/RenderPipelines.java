package com.stellarclient.compat;

//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;

/^*
 * The GUI pipelines Stellar draws with, under their 26.3 names: on 26.4 GUI drawing takes a GuiPipeline. The
 * build points Stellar's RenderPipelines imports here (see the replacements in build.gradle).
 ^/
public final class RenderPipelines {
	public static final GuiPipeline GUI = GuiPipeline.DEFAULT;
	public static final GuiPipeline GUI_TEXTURED = GuiPipeline.TEXTURED;
	public static final GuiPipeline CROSSHAIR = GuiPipeline.CROSSHAIR;

	private RenderPipelines() {
	}
}
*///?}

//? if =1.21.2 {
/*import net.minecraft.client.renderer.RenderType;

// The GUI pipelines Stellar names, as 1.21.2 RenderType functions (see RenderPipeline).
public final class RenderPipelines {
	public static final RenderPipeline GUI_TEXTURED = RenderType::guiTextured;
	public static final RenderPipeline GUI_TEXTURED_PREMULTIPLIED_ALPHA = RenderType::guiTextured;
	public static final RenderPipeline GUI = RenderType::guiTextured;

	private RenderPipelines() {
	}
}
*///?}
