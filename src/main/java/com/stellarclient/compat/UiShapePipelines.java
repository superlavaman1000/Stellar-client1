package com.stellarclient.compat;

// The Stellar UI shape pipelines (ui/render/UiPipelines) for Minecraft before 26.2, where pipelines declare
// uniforms and samplers by name and there is no UV3 vertex element. Same shaders, with two defines:
// STELLAR_OLD_TRANSFORMS (that era's DynamicTransforms layout) and STELLAR_SIGNED_UV2 (ShapeState puts the
// corner's sign in UV2 instead of writing UV3). Compiled lazily, so a broken shader only turns them off.
// The imports are written with the 26.3 names; build.gradle renames them for older versions.
//? if >1.21.2 && <26.2 && !=1.21.4 && !=1.21.5 {
/*import com.mojang.renderpearl.api.pipeline.BlendFunction;
//? if !=1.21.6
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.stellarclient.StellarClient;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class UiShapePipelines {
	// Position, Color, UV0 = texture uv, UV1 = (radius*16, param*16), UV2 = +-(halfW*16+1, halfH*16+1).
	public static final VertexFormat FORMAT = VertexFormat.builder()
		.add("Position", VertexFormatElement.POSITION)
		.add("Color", VertexFormatElement.COLOR)
		.add("UV0", VertexFormatElement.UV0)
		.add("UV1", VertexFormatElement.UV1)
		.add("UV2", VertexFormatElement.UV2)
		.build();

	private static boolean warned;

	private UiShapePipelines() {
	}

	public static RenderPipeline pipeline(String name, String define, boolean textured) {
		//? if !=1.21.6 {
		RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
		//?} else {
		/^// 1.21.6 to 1.21.8: that snippet is private; it is these two uniforms.
		RenderPipeline.Builder b = RenderPipeline.builder()
			.withUniform("DynamicTransforms", com.mojang.blaze3d.shaders.UniformType.UNIFORM_BUFFER)
			.withUniform("Projection", com.mojang.blaze3d.shaders.UniformType.UNIFORM_BUFFER)
		^///?}
			.withLocation(id("pipeline/" + name))
			.withVertexShader(id("core/ui_shape"))
			.withFragmentShader(id("core/ui_shape"))
			.withShaderDefine("STELLAR_OLD_TRANSFORMS")
			.withShaderDefine("STELLAR_SIGNED_UV2")
			//? if !=1.21.6 {
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			//?} else {
			/^.withBlend(BlendFunction.TRANSLUCENT) // the GUI is layered by depth there, as vanilla's own shapes are
			^///?}
			.withVertexFormat(FORMAT, VertexFormat.Mode.QUADS);
		if (define != null) b.withShaderDefine(define);
		if (textured) b.withSampler("Sampler0");
		return b.build();
	}

	// True when every pipeline compiled with the current shaders. The device caches compiled pipelines (until the
	// next resource reload), so after the first call this is a few map lookups. Render thread only.
	public static boolean ready(RenderPipeline... all) {
		try {
			for (RenderPipeline p : all) {
				if (!RenderSystem.getDevice().precompilePipeline(p).isValid()) return unavailable();
			}
			return true;
		} catch (RuntimeException e) {
			return unavailable();
		}
	}

	private static boolean unavailable() {
		if (!warned) {
			warned = true;
			StellarClient.LOGGER.warn("Stellar UI shape shaders are unavailable; menus use simple shapes.");
		}
		return false;
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
	}
}
*///?}
