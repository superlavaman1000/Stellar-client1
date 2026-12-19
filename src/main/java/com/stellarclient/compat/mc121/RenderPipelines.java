package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 pipelines Stellar names; on 1.21 they only pick the matching GuiGraphics call.
public final class RenderPipelines {
	private RenderPipelines() {
	}

	public static final RenderPipeline GUI = new RenderPipeline("gui");
	public static final RenderPipeline GUI_TEXTURED = new RenderPipeline("gui_textured");
	public static final RenderPipeline GUI_TEXTURED_PREMULTIPLIED_ALPHA = new RenderPipeline("gui_textured_premultiplied_alpha");
}
*///?}
