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

	private RenderPipelines() {
	}
}
*///?}
