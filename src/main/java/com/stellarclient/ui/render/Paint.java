package com.stellarclient.ui.render;

//? if !=1.21.4 {
//? if !=1.21.2 && !=1.21.5 {
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
//?}
//? if >=1.21.11
import com.mojang.renderpearl.api.textures.GpuSampler;
//? if >1.21.2 && !=1.21.5 {
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
//?}
//?}
import com.stellarclient.ui.Tokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if !=1.21.4 {
//? if =1.21.2 || >=1.21.6 || =1.21.4
import net.minecraft.client.gui.render.TextureSetup;
//? if >=26.4
/*import net.minecraft.client.renderer.texture.TextureHandle;*/
//? if <1.21.2
/*import net.minecraft.client.renderer.texture.AbstractTexture;*/
//? if >=1.21.6 <26.4 || =1.21.4
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Every shape Stellar's UI draws: anti-aliased rounded rectangles, outlines, soft shadows and glows,
 * gradients, circles, pills and textures clipped to a rounded rectangle. Each call is one quad drawn by
 * the SDF shader ({@link UiPipelines}); coordinates are floats in GUI pixels and follow {@code g.pose()}
 * and the current scissor.
 *
 * <p><b>Group opacity:</b> 26.3's GUI has none, so Paint keeps an alpha stack. {@link #pushAlpha} multiplies
 * every colour drawn by Paint, {@link com.stellarclient.ui.text.Text} and {@link com.stellarclient.ui.Icons}
 * until the matching {@link #popAlpha}. Use it to fade a whole page, popover or card.
 *
 * <p><b>Fallback:</b> when the shader is unavailable or "Smooth shapes" is off, the same calls draw with
 * vanilla fills (blocky corners, no blur), so screens keep working.
 */
public final class Paint {
	private static final float[] ALPHA = new float[64];
	private static int depth;

	static {
		ALPHA[0] = 1f;
	}

	private Paint() {
	}

	// ------------------------------------------------------------------ alpha stack

	/** Multiplies the opacity of everything drawn until {@link #popAlpha()}. Nests. */
	public static void pushAlpha(float alpha) {
		float a = Math.max(0f, Math.min(1f, alpha));
		if (depth + 1 < ALPHA.length) {
			ALPHA[depth + 1] = ALPHA[depth] * a;
			depth++;
		}
	}

	public static void popAlpha() {
		if (depth > 0) depth--;
	}

	/** The current group opacity, 0..1. */
	public static float alpha() {
		return ALPHA[depth];
	}

	/** Clears the alpha stack; called at the start of every UI frame (in case a draw threw halfway). */
	public static void resetAlpha() {
		depth = 0;
	}

	/** The colour with the current group opacity applied. */
	public static int fade(int argb) {
		float a = ALPHA[depth];
		//? if !=1.21.4 {
		return a >= 1f ? argb : ARGB.multiplyAlpha(argb, a);
		//?} else {
		/*return a >= 1f ? argb : alphaTimes(argb, a);
	}
	public static int alphaTimes(int argb, float a) {
		return ARGB.color(Math.round(ARGB.alpha(argb) * a), argb);
		*///?}
	}

	/** True when the shader path is in use this frame. */
	public static boolean smooth() {
		return Tokens.smoothShapes() && UiPipelines.ready();
	}

	// ------------------------------------------------------------------ fills

	/** A filled rounded rectangle. {@code r} is the corner radius (clamped to half the short side). */
	public static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int argb) {
		corners(g, x, y, w, h, r, argb, argb, argb, argb);
	}

	/** A plain rectangle (no rounding). */
	public static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, int argb) {
		corners(g, x, y, w, h, 0, argb, argb, argb, argb);
	}

	/** Top-to-bottom gradient inside a rounded rectangle. */
	public static void gradientV(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int top, int bottom) {
		corners(g, x, y, w, h, r, top, bottom, bottom, top);
	}

	/** Left-to-right gradient inside a rounded rectangle. */
	public static void gradientH(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int left, int right) {
		corners(g, x, y, w, h, r, left, left, right, right);
	}

	/** A rounded rectangle with a colour per corner (top-left, bottom-left, bottom-right, top-right). */
	public static void corners(GuiGraphicsExtractor g, float x, float y, float w, float h, float r,
			int tl, int bl, int br, int tr) {
		if (w <= 0 || h <= 0) return;
		tl = fade(tl);
		bl = fade(bl);
		br = fade(br);
		tr = fade(tr);
		if (ARGB.alpha(tl) == 0 && ARGB.alpha(bl) == 0 && ARGB.alpha(br) == 0 && ARGB.alpha(tr) == 0) return;
		//? if !=1.21.5 {
		if (smooth()) {
			//? if >=1.21.2 {
			//? if !=1.21.4 {
			submit(g, ShapeState.of(g, UiPipelines.FILL, TextureSetup.noTexture(), x, y, x + w, y + h, r, 0, 0,
				tl, bl, br, tr, 0, 0, 0, 0));
			//?}
			//?}
		} else {
		//?} else
		/*{*/
			Fallback.rect(g, x, y, w, h, r, tl, bl, br, tr);
		}
	}

	/** A pill: fully rounded ends. */
	public static void pill(GuiGraphicsExtractor g, float x, float y, float w, float h, int argb) {
		rect(g, x, y, w, h, Math.min(w, h) / 2f, argb);
	}

	/** A filled circle. */
	public static void circle(GuiGraphicsExtractor g, float cx, float cy, float radius, int argb) {
		rect(g, cx - radius, cy - radius, radius * 2, radius * 2, radius, argb);
	}

	/** A 1 px (or thinner/thicker) horizontal line, e.g. a separator. */
	public static void hline(GuiGraphicsExtractor g, float x, float y, float w, float thickness, int argb) {
		rect(g, x, y, w, thickness, 0, argb);
	}

	public static void vline(GuiGraphicsExtractor g, float x, float y, float h, float thickness, int argb) {
		rect(g, x, y, thickness, h, 0, argb);
	}

	// ------------------------------------------------------------------ outlines

	/** An outline drawn inside the rounded rectangle's edge, {@code width} GUI px thick. */
	public static void outline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float width, int argb) {
		if (w <= 0 || h <= 0) return;
		argb = fade(argb);
		if (ARGB.alpha(argb) == 0) return;
		//? if !=1.21.5 {
		if (smooth()) {
			//? if >=1.21.2 {
			//? if !=1.21.4 {
			submit(g, ShapeState.of(g, UiPipelines.OUTLINE, TextureSetup.noTexture(), x, y, x + w, y + h, r, width, 0,
				argb, argb, argb, argb, 0, 0, 0, 0));
			//?}
			//?}
		} else {
		//?} else
		/*{*/
			Fallback.outline(g, x, y, w, h, r, width, argb);
		}
	}

	/** A ring (circle outline). */
	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float radius, float width, int argb) {
		outline(g, cx - radius, cy - radius, radius * 2, radius * 2, radius, width, argb);
	}

	// ------------------------------------------------------------------ shadows and glows

	/**
	 * A soft drop shadow for a rounded rectangle: {@code blur} is the softness in GUI px, {@code dy} moves it
	 * down. Draw it before the shape it belongs to.
	 */
	public static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, float dy, int argb) {
		argb = fade(argb);
		if (ARGB.alpha(argb) == 0 || w <= 0 || h <= 0) return;
		//? if !=1.21.5 {
		if (smooth()) {
			float b = Math.max(0.5f, blur);
			//? if >=1.21.2 {
			//? if !=1.21.4 {
			submit(g, ShapeState.of(g, UiPipelines.SHADOW, TextureSetup.noTexture(), x, y + dy, x + w, y + h + dy, r, b, b,
				argb, argb, argb, argb, 0, 0, 0, 0));
			//?}
			//?}
		} else {
		//?} else
		/*{*/
			Fallback.shadow(g, x, y + dy, w, h, r, blur, argb);
		}
	}

	/** A soft round glow centred on (cx, cy) reaching about rx by ry GUI px. Decorative: skipped by the fallback. */
	public static void glow(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int argb) {
		if (!smooth()) return;
		float core = Math.min(rx, ry) * 0.45f;
		float blur = Math.max(rx, ry) * 0.55f;
		float hw = Math.max(0.5f, rx - blur);
		float hh = Math.max(0.5f, ry - blur);
		shadow(g, cx - hw, cy - hh, hw * 2, hh * 2, Math.min(hw, Math.max(hh, core)), blur, 0, argb);
	}

	// ------------------------------------------------------------------ textures

	/**
	 * A texture region drawn into a rounded rectangle. UVs are 0..1 of the texture. {@code tint} multiplies the
	 * texture (use 0xFFFFFFFF for none, or {@code ARGB.white(alpha)} to fade it).
	 */
	public static void image(GuiGraphicsExtractor g, Identifier texture, float x, float y, float w, float h, float r,
			float u0, float v0, float u1, float v1, int tint) {
		//? if =1.21.2 {
		/*tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		if (smooth()) {
			submit(g, ShapeState.of(g, UiPipelines.TEXTURED, TextureSetup.singleTexture(texture), x, y, x + w, y + h, r, 0, 0,
				tint, tint, tint, tint, u0, v0, u1, v1));
			return;
		}
		final int color = tint;
		org.joml.Matrix4f m = g.pose().last().pose();
		g.drawSpecial(buffers -> {
			com.mojang.blaze3d.vertex.VertexConsumer v = buffers.getBuffer(net.minecraft.client.renderer.RenderType.guiTextured(texture));
			v.addVertex(m, x, y, 0).setUv(u0, v0).setColor(color);
			v.addVertex(m, x, y + h, 0).setUv(u0, v1).setColor(color);
			v.addVertex(m, x + w, y + h, 0).setUv(u1, v1).setColor(color);
			v.addVertex(m, x + w, y, 0).setUv(u1, v0).setColor(color);
		});
		*///?}
		//? if !=1.21.4 {
		//? if >=26.4 {
		/*TextureHandle tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
		image(g, tex.textureView(), tex.sampler(), x, y, w, h, r, u0, v0, u1, v1, tint);
		*///?} elif <1.21.2 {
		/*tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		g.blitF(texture, x, y, x + w, y + h, u0, u1, v0, v1, tint); // 1.21: no SDF clip, a plain quad
		*///?} elif =1.21.6 {
		/*AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
		image(g, tex.getTextureView(), x, y, w, h, r, u0, v0, u1, v1, tint); // no samplers before 1.21.9
		*///?} elif =1.21.5 {
		/*// 1.21.5 draws the GUI straight away: a tinted blit in a virtual 65536 px texture gives 0..1 UVs.
		tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		int n = 65536;
		int x0 = Math.round(x), y0 = Math.round(y);
		g.pose().pushPose();
		g.pose().translate(x0, y0, 0);
		g.pose().scale((Math.round(x + w) - x0) / 256f, (Math.round(y + h) - y0) / 256f, 1f);
		g.blit(net.minecraft.client.renderer.RenderType::guiTextured, texture, 0, 0, u0 * n, v0 * n, 256, 256,
			Math.max(1, Math.round((u1 - u0) * n)), Math.max(1, Math.round((v1 - v0) * n)), n, n, tint);
		g.pose().popPose();
		*///?} elif >1.21.2 {
		AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
		//? if >=1.21.11 {
		image(g, tex.getTextureView(), tex.getSampler(), x, y, w, h, r, u0, v0, u1, v1, tint);
		//?} else
		/*image(g, tex.getTextureView(), x, y, w, h, r, u0, v0, u1, v1, tint);*/
		//?}
	}

	//? if <1.21.2 {
	/*// Same, from a GL texture id (1.21's DynamicTexture.getId()).
	public static void image(GuiGraphicsExtractor g, int textureId, float x, float y, float w, float h,
			float r, float u0, float v0, float u1, float v1, int tint) {
		tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		g.blitF(textureId, x, y, x + w, y + h, u0, u1, v0, v1, tint);
	}
	*///?}

	//? if >=1.21.6 || =1.21.4 {
	/** Same, from a texture view and sampler (e.g. a {@code DynamicTexture}). */
	// (1.21.10 and older have no samplers: the filter is part of the texture)
	//? if >=1.21.11 {
	public static void image(GuiGraphicsExtractor g, GpuTextureView view, GpuSampler sampler, float x, float y, float w, float h,
	//?} else
	/*public static void image(GuiGraphicsExtractor g, GpuTextureView view, float x, float y, float w, float h,*/
			float r, float u0, float v0, float u1, float v1, int tint) {
		tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		if (smooth()) {
			submit(g, ShapeState.of(g, UiPipelines.TEXTURED, TextureSetup.singleTexture(/*? if >=1.21.11 {*/view, sampler/*?} else {*//*view*//*?}*/), x, y, x + w, y + h, r, 0, 0,
				tint, tint, tint, tint, u0, v0, u1, v1));
		} else {
			// Vanilla's public blit has no tint, so submit the tinted blit it uses inside (keeps fades working).
			g.guiRenderState.addGuiElement(new BlitRenderState(RenderPipelines.GUI_TEXTURED, TextureSetup.singleTexture(/*? if >=1.21.11 {*/view, sampler/*?} else {*//*view*//*?}*/),
				new Matrix3x2f(g.pose()), Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), u0, u1, v0, v1, tint,
				g.scissorStack.peek()));
		}
	}

	//?}

	//? if =1.21.2 || >=1.21.6 || =1.21.4 {
	private static void submit(GuiGraphicsExtractor g, ShapeState s) {
		//? if =1.21.2 {
		/*if (s != null) s.draw(g);
		*///?} else
		if (s != null) g.guiRenderState.addGuiElement(s);
	}
	//?}
		//?} else {
		/*tint = fade(tint);
		if (ARGB.alpha(tint) == 0 || w <= 0 || h <= 0) return;
		com.stellarclient.compat.GuiDraw.image(g, texture, x, y, w, h, u0, v0, u1, v1, tint);
	}
		*///?}

	/** Vanilla-fill versions of the shapes, used when the shader can't be used. */
	private static final class Fallback {
		private Fallback() {
		}

		static void rect(GuiGraphicsExtractor g, float fx, float fy, float fw, float fh, float r, int tl, int bl, int br, int tr) {
			int x = Math.round(fx);
			int y = Math.round(fy);
			int w = Math.max(1, Math.round(fw));
			int h = Math.max(1, Math.round(fh));
			if (tl != tr || bl != br) {
				// Horizontal gradient: thin vertical strips.
				for (int i = 0; i < w; i += 2) {
					float t = i / (float) Math.max(1, w - 1);
					int top = mix(tl, tr, t);
					int bottom = mix(bl, br, t);
					int inset = inset(Math.min(i, w - 1 - i), r, h);
					g.fillGradient(x + i, y + inset, Math.min(x + w, x + i + 2), y + h - inset, top, bottom);
				}
				return;
			}
			int rr = Math.min(Math.round(r), Math.min(w, h) / 2);
			if (rr <= 0) {
				if (tl == bl) g.fill(x, y, x + w, y + h, tl);
				else g.fillGradient(x, y, x + w, y + h, tl, bl);
				return;
			}
			for (int i = 0; i < rr; i++) {
				int in = rowInset(i, rr);
				g.fill(x + in, y + i, x + w - in, y + i + 1, tl);
				g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, bl);
			}
			if (tl == bl) g.fill(x, y + rr, x + w, y + h - rr, tl);
			else g.fillGradient(x, y + rr, x + w, y + h - rr, tl, bl);
		}

		static void outline(GuiGraphicsExtractor g, float fx, float fy, float fw, float fh, float r, float width, int c) {
			int x = Math.round(fx);
			int y = Math.round(fy);
			int w = Math.round(fw);
			int h = Math.round(fh);
			int t = Math.max(1, Math.round(width));
			int rr = Math.min(Math.round(r), Math.min(w, h) / 2);
			g.fill(x + rr, y, x + w - rr, y + t, c);
			g.fill(x + rr, y + h - t, x + w - rr, y + h, c);
			g.fill(x, y + rr, x + t, y + h - rr, c);
			g.fill(x + w - t, y + rr, x + w, y + h - rr, c);
			if (rr > 0) {
				g.fill(x + 1, y + 1, x + 1 + t, y + 1 + t, c);
				g.fill(x + w - 1 - t, y + 1, x + w - 1, y + 1 + t, c);
				g.fill(x + 1, y + h - 1 - t, x + 1 + t, y + h - 1, c);
				g.fill(x + w - 1 - t, y + h - 1 - t, x + w - 1, y + h - 1, c);
			}
		}

		static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, int c) {
			int steps = 3;
			int a = ARGB.alpha(c) / (steps + 1);
			for (int i = 1; i <= steps; i++) {
				float grow = blur * i / steps;
				rect(g, x - grow / 2, y - grow / 2, w + grow, h + grow, r + grow / 2, ARGB.color(a, c), ARGB.color(a, c),
					ARGB.color(a, c), ARGB.color(a, c));
			}
		}

		private static int rowInset(int row, int r) {
			double dy = r - row - 0.5;
			return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
		}

		private static int inset(int col, float r, int h) {
			int rr = Math.min(Math.round(r), h / 2);
			if (col >= rr) return 0;
			return rowInset(col, rr);
		}

		private static int mix(int a, int b, float t) {
			return com.stellarclient.hud.Theme.mix(a, b, t);
		}
	}
}
