package com.stellarclient.ui.render;

//? if >=1.21.9 || =1.21.2 || =1.21.4 {
//? if >=26.3
import com.mojang.blaze3d.pipeline.PipelineCache;
//? if !=1.21.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
//? if >=26.2
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//? if >=26.2
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
// RenderPipeline and VertexFormat are in renderpearl on 26.3 only (blaze3d on 26.4 and on 26.2 and older).
//? if >=26.4
/*import com.mojang.blaze3d.pipeline.RenderPipeline;*/
//? if =26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//? if <26.3
/*import com.mojang.blaze3d.pipeline.RenderPipeline;*/
//? if >=26.4
/*import com.mojang.blaze3d.vertex.VertexFormat;*/
//? if =26.3
import com.mojang.renderpearl.api.vertex.VertexFormat;
//? if <26.3
/*import com.mojang.blaze3d.vertex.VertexFormat;*/
import com.stellarclient.StellarClient;
//? if >=26.2
import net.minecraft.client.renderer.BindGroupLayouts;
//? if >=26.4
/*import net.minecraft.client.renderer.pipeline.RenderPipelines;*/
//? if <26.4
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
//?}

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
	//? if >=26.2 {
	public static final VertexFormat FORMAT = VertexFormat.builder(0)
		.addAttribute(DefaultVertexFormat.POSITION_SEMANTIC_NAME, GpuFormat.RGB32_FLOAT)
		.addAttribute(DefaultVertexFormat.COLOR_SEMANTIC_NAME, GpuFormat.RGBA8_UNORM)
		.addAttribute(DefaultVertexFormat.UV0_SEMANTIC_NAME, GpuFormat.RG32_FLOAT)
		.addAttribute(DefaultVertexFormat.UV1_SEMANTIC_NAME, GpuFormat.RG16_SINT)
		.addAttribute(DefaultVertexFormat.UV2_SEMANTIC_NAME, GpuFormat.RG16_SINT)
		//? if >=26.3 {
		.addAttribute(DefaultVertexFormat.UV3_SEMANTIC_NAME, GpuFormat.RG32_FLOAT)
		//?} else
		/*.addAttribute("UV3", GpuFormat.RG32_FLOAT)*/
		.build();
	//?}
//? if !=1.21.4 {

	//? if >=26.4 {
	/*// 26.4 draws GUI elements with a GuiPipeline; the pipeline itself is built (and compiled) when first used.
	public static final net.minecraft.client.gui.GuiPipeline FILL = net.minecraft.client.gui.GuiPipeline.of(() -> base("ui_fill").build());
	public static final net.minecraft.client.gui.GuiPipeline OUTLINE = net.minecraft.client.gui.GuiPipeline.of(() -> base("ui_outline").withShaderDefine("UI_OUTLINE").build());
	public static final net.minecraft.client.gui.GuiPipeline SHADOW = net.minecraft.client.gui.GuiPipeline.of(() -> base("ui_shadow").withShaderDefine("UI_SHADOW").build());
	public static final net.minecraft.client.gui.GuiPipeline TEXTURED = net.minecraft.client.gui.GuiPipeline.of(() -> base("ui_textured")
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0).withShaderDefine("UI_TEXTURED").build());

	private static final net.minecraft.client.gui.GuiPipeline[] ALL = {FILL, OUTLINE, SHADOW, TEXTURED};
	*///?} else if >=26.2 {
	public static final RenderPipeline FILL = optional(base("ui_fill").build());
	public static final RenderPipeline OUTLINE = optional(base("ui_outline").withShaderDefine("UI_OUTLINE").build());
	public static final RenderPipeline SHADOW = optional(base("ui_shadow").withShaderDefine("UI_SHADOW").build());
	public static final RenderPipeline TEXTURED = optional(base("ui_textured")
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0).withShaderDefine("UI_TEXTURED").build());

	private static final RenderPipeline[] ALL = {FILL, OUTLINE, SHADOW, TEXTURED};
	//?} else {
	/*public static final VertexFormat FORMAT = com.stellarclient.compat.UiShapePipelines.FORMAT;
	public static final RenderPipeline FILL = com.stellarclient.compat.UiShapePipelines.pipeline("ui_fill", null, false);
	public static final RenderPipeline OUTLINE = com.stellarclient.compat.UiShapePipelines.pipeline("ui_outline", "UI_OUTLINE", false);
	public static final RenderPipeline SHADOW = com.stellarclient.compat.UiShapePipelines.pipeline("ui_shadow", "UI_SHADOW", false);
	public static final RenderPipeline TEXTURED = com.stellarclient.compat.UiShapePipelines.pipeline("ui_textured", "UI_TEXTURED", true);

	private static final RenderPipeline[] ALL = {FILL, OUTLINE, SHADOW, TEXTURED};
	*///?}

	//? if >=26.3 {
	private static PipelineCache probed;
	//?} else if >=26.2 {
	/*private static boolean warned;
	*///?}
	private static boolean ok;
//?}

	private UiPipelines() {
	}

	// 26.3: an optional pipeline only logs when it fails to compile. 26.2 has no optional pipelines (a failing
	// registered one stops the resource reload), so there it stays unregistered and ready() compiles it.
	// Before 26.2 the pipelines come from compat/UiShapePipelines instead.
	//? if >=26.2 {
	private static RenderPipeline optional(RenderPipeline pipeline) {
		//? if >=26.4 {
		/*return pipeline; // unused: 26.4 builds GuiPipelines above
		*///?} else if >=26.3 {
		return RenderPipelines.registerOptional(pipeline);
		//?} else
		/*return pipeline;*/
	}

	private static RenderPipeline.Builder base(String name) {
		// Mirrors vanilla's GUI_SNIPPET with our own vertex format and shaders.
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(id("pipeline/" + name))
			//? if >=26.3 {
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexShader(id("core/ui_shape"))
			.withFragmentShader(id("core/ui_shape"))
			//?} else {
			/*.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
			.withVertexShader(id("core/ui_shape_legacy"))
			.withFragmentShader(id("core/ui_shape_legacy"))
			*///?}
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexBinding(0, FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}
	//?}

	/** Loads this class so the pipelines are registered before the first resource reload. */
	public static void init() {
	}

	/**
	 * True when all four shape pipelines compiled in the current shader set. Checked once per resource
	 * reload (the pipeline cache object changes on every reload). Render thread only.
	 */
	public static boolean ready() {
		//? if !=1.21.4 {
		//? if <26.2 {
		/*return com.stellarclient.compat.UiShapePipelines.ready(ALL);
		*///?} else if <26.3 {
		/*// The device caches each compiled pipeline (cleared on every resource reload), so this is a map lookup.
		boolean now = true;
		for (RenderPipeline p : ALL) {
			try {
				if (!RenderSystem.getDevice().precompilePipeline(p).isValid()) now = false;
			} catch (RuntimeException e) {
				now = false;
			}
		}
		if (!now && !warned) StellarClient.LOGGER.warn("Stellar UI shape shaders are unavailable; menus use simple shapes.");
		warned |= !now;
		return now;
		*///?} else {
		// RenderSystem has no getter for the current cache; swapping it out and straight back is a pure read.
		PipelineCache cache = RenderSystem.setCurrentPipelineCache(null);
		RenderSystem.setCurrentPipelineCache(cache);
		if (cache == null) return false;
		if (cache != probed) {
			probed = cache;
			ok = true;
			for (var p : ALL) {
				try {
					//? if >=26.4 {
					/*if (cache.get(p.pipeline(), net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY.subpass(0)) == null) ok = false;
					*///?} else
					if (cache.get(p) == null) ok = false;
				} catch (RuntimeException e) {
					ok = false;
				}
			}
			if (!ok) StellarClient.LOGGER.warn("Stellar UI shape shaders are unavailable; menus use simple shapes.");
		}
		return ok;
		//?}
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
		//?} else {
		/*return false;
		*///?}
	}
}
//?} elif =1.21.6 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;

// 1.21.6 to 1.21.8: the SDF shape shaders are not ported yet (vanilla keeps the snippets they need private),
// so ready() is false and Paint draws its fallback shapes.
public final class UiPipelines {
	public static final RenderPipeline FILL = null;
	public static final RenderPipeline OUTLINE = null;
	public static final RenderPipeline SHADOW = null;
	public static final RenderPipeline TEXTURED = null;

	private UiPipelines() {
	}

	public static void init() {
	}

	public static boolean ready() {
		return false;
	}
}
*///?} elif =1.21.2 {
/*import com.stellarclient.compat.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// 1.21.2: the SDF shape shaders are not ported yet, so Paint draws its plain-fill fallback (ready() is false).
public final class UiPipelines {
	public static final RenderPipeline FILL = null;
	public static final RenderPipeline OUTLINE = null;
	public static final RenderPipeline SHADOW = null;
	public static final RenderPipeline TEXTURED = null;

	private UiPipelines() {
	}

	public static void init() {
	}

	public static boolean ready() {
		return false;
	}

	static void draw(GuiGraphicsExtractor g, ShapeState s) {
	}
}
*///?} elif <1.21.2 {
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
*///?} else {
/*// 1.21.5: no GUI render states, so no SDF shape pipelines; Paint draws its simple fallback shapes.
public final class UiPipelines {
	private UiPipelines() {
	}

	public static void init() {
	}

	public static boolean ready() {
		return false;
	}
}
*///?}
