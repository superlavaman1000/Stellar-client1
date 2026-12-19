package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

// The 26.3 RenderTypes factory: on 1.21 the same render types are static methods of RenderType.
public final class RenderTypes {
	private RenderTypes() {
	}

	public static RenderType entitySolid(ResourceLocation t) {
		return RenderType.entitySolid(t);
	}

	public static RenderType entityCutout(ResourceLocation t) {
		return RenderType.entityCutout(t);
	}

	public static RenderType entityTranslucent(ResourceLocation t) {
		return RenderType.entityTranslucent(t);
	}

	public static RenderType entityTranslucentEmissive(ResourceLocation t) {
		return RenderType.entityTranslucentEmissive(t);
	}

	public static RenderType eyes(ResourceLocation t) {
		return RenderType.eyes(t);
	}

	public static RenderType debugQuads() {
		return RenderType.debugQuads();
	}

	public static RenderType linesTranslucent() {
		return RenderType.lines();
	}

	public static RenderType linesTranslucentNoDepthWrite() {
		return RenderType.lines();
	}

	public static RenderType patternedShieldGlint() {
		return RenderType.entityGlint();
	}

	public static RenderType armorTrim(ResourceLocation atlas, boolean decal) {
		return RenderType.armorCutoutNoCull(atlas);
	}
}
*///?}
