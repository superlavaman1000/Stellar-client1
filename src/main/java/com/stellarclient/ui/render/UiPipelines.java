package com.stellarclient.ui.render;

//? if >=1.21.2 {
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.stellarclient.StellarClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The signed-distance-field shape pipelines (shaders/core/ui_shape.vsh/.fsh). They are registered as
 * optional, so a shader that fails to compile (a driver bug, a broken resource pack) only logs an error;
 * {@link #ready()} then reports false and {@link Paint} falls back to plain rectangles.
 */
public final class UiPipelines {
	/**
	 * loc0 Position, loc1 Color, loc2 UV0 = texture uv, loc3 UV1 = (radius*16, param*16),
	 * loc4 UV2 = (halfW*16, halfH*16), loc5 UV3 = position relative to the shape's centre (GUI px).
	 */
	public static final VertexFormat FORMAT = VertexFormat.builder(0)
		.addAttribute(DefaultVertexFormat.POSITION_SEMANTIC_NAME, GpuFormat.RGB32_FLOAT)
		.addAttribute(DefaultVertexFormat.COLOR_SEMANTIC_NAME, GpuFormat.RGBA8_UNORM)
		.addAttribute(DefaultVertexFormat.UV0_SEMANTIC_NAME, GpuFormat.RG32_FLOAT)
		.addAttribute(DefaultVertexFormat.UV1_SEMANTIC_NAME, GpuFormat.RG16_SINT)
		.addAttribute(DefaultVertexFormat.UV2_SEMANTIC_NAME, GpuFormat.RG16_SINT)
		.addAttribute(DefaultVertexFormat.UV3_SEMANTIC_NAME, GpuFormat.RG32_FLOAT)
		.build();

	public static final RenderPipeline FILL = RenderPipelines.registerOptional(base("ui_fill").build());
	public static final RenderPipeline OUTLINE = RenderPipelines.registerOptional(base("ui_outline").withShaderDefine("UI_OUTLINE").build());
	public static final RenderPipeline SHADOW = RenderPipelines.registerOptional(base("ui_shadow").withShaderDefine("UI_SHADOW").build());
	public static final RenderPipeline TEXTURED = RenderPipelines.registerOptional(base("ui_textured")
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0).withShaderDefine("UI_TEXTURED").build());

	private static final RenderPipeline[] ALL = {FILL, OUTLINE, SHADOW, TEXTURED};

	private static PipelineCache probed;
	private static boolean ok;

	private UiPipelines() {
	}

	private static RenderPipeline.Builder base(String name) {
		// Mirrors vanilla's GUI_SNIPPET with our own vertex format and shaders.
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(id("pipeline/" + name))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexShader(id("core/ui_shape"))
			.withFragmentShader(id("core/ui_shape"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexBinding(0, FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	/** Loads this class so the pipelines are registered before the first resource reload. */
	public static void init() {
	}

	/**
	 * True when all four shape pipelines compiled in the current shader set. Checked once per resource
	 * reload (the pipeline cache object changes on every reload). Render thread only.
	 */
	public static boolean ready() {
		// RenderSystem has no getter for the current cache; swapping it out and straight back is a pure read.
		PipelineCache cache = RenderSystem.setCurrentPipelineCache(null);
		RenderSystem.setCurrentPipelineCache(cache);
		if (cache == null) return false;
		if (cache != probed) {
			probed = cache;
			ok = true;
			for (RenderPipeline p : ALL) {
				try {
					if (cache.get(p) == null) ok = false;
				} catch (RuntimeException e) {
					ok = false;
				}
			}
			if (!ok) StellarClient.LOGGER.warn("Stellar UI shape shaders are unavailable; menus use simple shapes.");
		}
		return ok;
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
	}
}
//?} else {
/*// Minecraft 1.21 has no RenderPipeline: the SDF shapes are not ported yet, so Paint draws its fallback shapes.
public final class UiPipelines {
	public static final com.stellarclient.compat.mc121.RenderPipeline FILL = new com.stellarclient.compat.mc121.RenderPipeline("stellar/ui_fill");
	public static final com.stellarclient.compat.mc121.RenderPipeline OUTLINE = new com.stellarclient.compat.mc121.RenderPipeline("stellar/ui_outline");
	public static final com.stellarclient.compat.mc121.RenderPipeline SHADOW = new com.stellarclient.compat.mc121.RenderPipeline("stellar/ui_shadow");
	public static final com.stellarclient.compat.mc121.RenderPipeline TEXTURED = new com.stellarclient.compat.mc121.RenderPipeline("stellar/ui_textured");

	private UiPipelines() {
	}

	public static void init() {
	}

	public static boolean ready() {
		return false;
	}
}
*///?}
