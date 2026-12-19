package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's render pipeline handle. 1.21 has none: the GUI draws with fixed shaders, so this only names the choice.
public final class RenderPipeline {
	public final String name;

	public RenderPipeline(String name) {
		this.name = name;
	}
}
*///?}
