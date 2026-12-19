package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

// Minecraft 26.3 draws the GUI through GuiGraphicsExtractor (it records render states); 1.21 draws right away
// through GuiGraphics with a 3D PoseStack. This stand-in has 26.3's method names and draws with 1.21's
// GuiGraphics, so Stellar's drawing code is the same on both. Get one with of(GuiGraphics).
public final class GuiGraphicsExtractor {
	private static GuiGraphics lastRaw;
	private static GuiGraphicsExtractor last;
	// Tooltip asked for this frame (26.3 draws it after everything else); drawn by flushDeferred().
	private static Runnable pendingTooltip;
	// Cursor asked for this frame (26.3 requestCursor); applied by the cursor stand-in at the end of a screen frame.
	public static com.stellarclient.compat.mc121.cursor.CursorType requestedCursor;

	public final GuiGraphics raw;
	public final Minecraft minecraft;
	private final Pose pose;
	public final Scissors scissorStack = new Scissors();

	private GuiGraphicsExtractor(GuiGraphics raw) {
		this.raw = raw;
		this.minecraft = Minecraft.getInstance();
		this.pose = new Pose(raw.pose());
	}

	// The stand-in for this frame's GuiGraphics (cached: 1.21 makes one GuiGraphics per frame).
	public static GuiGraphicsExtractor of(GuiGraphics raw) {
		if (raw != lastRaw || last == null) {
			lastRaw = raw;
			last = new GuiGraphicsExtractor(raw);
		}
		return last;
	}

	public GuiGraphics raw() {
		return raw;
	}

	public int guiWidth() {
		return raw.guiWidth();
	}

	public int guiHeight() {
		return raw.guiHeight();
	}

	// 26.3's 2D pose. Every change is made on 1.21's PoseStack too, so reading it gives the current 2D transform.
	public Pose pose() {
		pose.refresh();
		return pose;
	}

	// Later draws go on top of earlier ones (26.3 layers); here: draw what is batched and clear the depth buffer.
	public void nextStratum() {
		raw.flush();
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	public void blurBeforeThisStratum() {
		raw.flush();
		minecraft.gameRenderer.processBlurEffect(minecraft.getTimer().getGameTimeDeltaPartialTick(false));
		minecraft.getMainRenderTarget().bindWrite(false);
	}

	public void requestCursor(com.stellarclient.compat.mc121.cursor.CursorType type) {
		requestedCursor = type;
	}

	// ------------------------------------------------------------------ scissor

	public void enableScissor(int x0, int y0, int x1, int y1) {
		ScreenRectangle s = scissorStack.push(transform(x0, y0, x1, y1));
		raw.enableScissor(s.left(), s.top(), s.right(), s.bottom());
	}

	public void disableScissor() {
		scissorStack.pop();
		raw.disableScissor();
	}

	public boolean containsPointInScissor(int x, int y) {
		return raw.containsPointInScissor(x, y);
	}

	private ScreenRectangle transform(int x0, int y0, int x1, int y1) {
		Matrix3x2f m = pose();
		float ax = m.m00() * x0 + m.m10() * y0 + m.m20(), ay = m.m01() * x0 + m.m11() * y0 + m.m21();
		float bx = m.m00() * x1 + m.m10() * y1 + m.m20(), by = m.m01() * x1 + m.m11() * y1 + m.m21();
		int l = (int) Math.floor(Math.min(ax, bx)), t = (int) Math.floor(Math.min(ay, by));
		int r = (int) Math.ceil(Math.max(ax, bx)), b = (int) Math.ceil(Math.max(ay, by));
		return new ScreenRectangle(l, t, Math.max(0, r - l), Math.max(0, b - t));
	}

	// ------------------------------------------------------------------ fills

	public void horizontalLine(int x0, int x1, int y, int col) {
		if (x1 < x0) {
			int t = x0;
			x0 = x1;
			x1 = t;
		}
		fill(x0, y, x1 + 1, y + 1, col);
	}

	public void verticalLine(int x, int y0, int y1, int col) {
		if (y1 < y0) {
			int t = y0;
			y0 = y1;
			y1 = t;
		}
		fill(x, y0 + 1, x + 1, y1, col);
	}

	public void fill(int x0, int y0, int x1, int y1, int col) {
		if ((col >>> 24) == 0) return;
		raw.fill(x0, y0, x1, y1, col);
	}

	public void fill(RenderPipeline pipeline, int x0, int y0, int x1, int y1, int col) {
		fill(x0, y0, x1, y1, col);
	}

	public void fillGradient(int x0, int y0, int x1, int y1, int col1, int col2) {
		if ((col1 >>> 24) == 0 && (col2 >>> 24) == 0) return;
		raw.fillGradient(x0, y0, x1, y1, col1, col2);
	}

	public void outline(int x, int y, int width, int height, int color) {
		fill(x, y, x + width, y + 1, color);
		fill(x, y + height - 1, x + width, y + height, color);
		fill(x, y + 1, x + 1, y + height - 1, color);
		fill(x + width - 1, y + 1, x + width, y + height - 1, color);
	}

	public void textHighlight(int x0, int y0, int x1, int y1, boolean invertText) {
		raw.fill(net.minecraft.client.renderer.RenderType.guiTextHighlight(), x0, y0, x1, y1, 0xFF0000FF);
	}

	// ------------------------------------------------------------------ text

	// 26.3 skips fully transparent text; 1.21 would draw alpha below 4 opaque.
	private static boolean invisible(int color) {
		return (color & 0xFC000000) == 0;
	}

	public void text(Font font, String str, int x, int y, int color) {
		text(font, str, x, y, color, true);
	}

	public void text(Font font, String str, int x, int y, int color, boolean dropShadow) {
		if (str == null || invisible(color)) return;
		raw.drawString(font, str, x, y, color, dropShadow);
	}

	public void text(Font font, FormattedCharSequence str, int x, int y, int color) {
		text(font, str, x, y, color, true);
	}

	public void text(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow) {
		if (invisible(color)) return;
		raw.drawString(font, str, x, y, color, dropShadow);
	}

	public void text(Font font, Component str, int x, int y, int color) {
		text(font, str, x, y, color, true);
	}

	public void text(Font font, Component str, int x, int y, int color, boolean dropShadow) {
		if (invisible(color)) return;
		raw.drawString(font, str, x, y, color, dropShadow);
	}

	public void centeredText(Font font, String str, int x, int y, int color) {
		text(font, str, x - font.width(str) / 2, y, color);
	}

	public void centeredText(Font font, Component text, int x, int y, int color) {
		FormattedCharSequence seq = text.getVisualOrderText();
		text(font, seq, x - font.width(seq) / 2, y, color);
	}

	public void centeredText(Font font, FormattedCharSequence text, int x, int y, int color) {
		text(font, text, x - font.width(text) / 2, y, color);
	}

	public int textWithWordWrap(Font font, FormattedText string, int x, int y, int width, int col) {
		return textWithWordWrap(font, string, x, y, width, col, true);
	}

	public int textWithWordWrap(Font font, FormattedText string, int x, int y, int width, int col, boolean dropShadow) {
		for (FormattedCharSequence line : font.split(string, width)) {
			text(font, line, x, y, col, dropShadow);
			y += 9;
		}
		return y;
	}

	public void textWithBackdrop(Font font, Component str, int textX, int textY, int textWidth, int textColor) {
		raw.drawStringWithBackdrop(font, str, textX, textY, textWidth, textColor);
	}

	// ------------------------------------------------------------------ textures

	private static void tint(int color) {
		RenderSystem.setShaderColor(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
	}

	private static void untint() {
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}

	public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int textureWidth, int textureHeight, int color) {
		if ((color >>> 24) == 0) return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		tint(color);
		raw.blit(texture, x, y, u, v, width, height, textureWidth, textureHeight);
		untint();
		RenderSystem.disableBlend();
	}

	public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int textureWidth, int textureHeight) {
		blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight, 0xFFFFFFFF);
	}

	public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int srcWidth, int srcHeight, int textureWidth, int textureHeight) {
		blit(pipeline, texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, 0xFFFFFFFF);
	}

	public void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color) {
		if ((color >>> 24) == 0) return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		tint(color);
		raw.blit(texture, x, y, width, height, u, v, srcWidth, srcHeight, textureWidth, textureHeight);
		untint();
		RenderSystem.disableBlend();
	}

	// A texture region by UV (0..1).
	public void blit(ResourceLocation location, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1) {
		blitF(location, x0, y0, x1, y1, u0, u1, v0, v1, 0xFFFFFFFF);
	}

	// Float corners and a tint, by texture location (1.21 has no GpuTextureView).
	public void blitF(ResourceLocation location, float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int tint) {
		if ((tint >>> 24) == 0) return;
		raw.flush();
		RenderSystem.setShaderTexture(0, location);
		quad(x0, y0, x1, y1, u0, u1, v0, v1, tint);
	}

	// Float corners and a tint, by GL texture id (a DynamicTexture's getId()).
	public void blitF(int textureId, float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int tint) {
		if ((tint >>> 24) == 0) return;
		raw.flush();
		RenderSystem.setShaderTexture(0, textureId);
		quad(x0, y0, x1, y1, u0, u1, v0, v1, tint);
	}

	private void quad(float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int tint) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		Matrix4f m = raw.pose().last().pose();
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		b.addVertex(m, x0, y0, 0).setUv(u0, v0).setColor(tint);
		b.addVertex(m, x0, y1, 0).setUv(u0, v1).setColor(tint);
		b.addVertex(m, x1, y1, 0).setUv(u1, v1).setColor(tint);
		b.addVertex(m, x1, y0, 0).setUv(u1, v0).setColor(tint);
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.disableBlend();
	}

	public void blitSprite(RenderPipeline pipeline, ResourceLocation location, int x, int y, int width, int height) {
		blitSprite(pipeline, location, x, y, width, height, 0xFFFFFFFF);
	}

	public void blitSprite(RenderPipeline pipeline, ResourceLocation location, int x, int y, int width, int height, float alpha) {
		blitSprite(pipeline, location, x, y, width, height, (Math.round(Math.max(0f, Math.min(1f, alpha)) * 255) << 24) | 0xFFFFFF);
	}

	public void blitSprite(RenderPipeline pipeline, ResourceLocation location, int x, int y, int width, int height, int color) {
		if ((color >>> 24) == 0) return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		tint(color);
		raw.blitSprite(location, x, y, width, height);
		untint();
		RenderSystem.disableBlend();
	}

	public void blitSprite(RenderPipeline pipeline, ResourceLocation location, int spriteWidth, int spriteHeight, int textureX, int textureY,
			int x, int y, int width, int height) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		raw.blitSprite(location, spriteWidth, spriteHeight, textureX, textureY, x, y, width, height);
		RenderSystem.disableBlend();
	}

	public void blitSprite(RenderPipeline pipeline, ResourceLocation location, int spriteWidth, int spriteHeight, int textureX, int textureY,
		int x, int y, int width, int height, int color) {
		if ((color & 0xFC000000) == 0) return;
		tint(color);
		raw.blitSprite(location, spriteWidth, spriteHeight, textureX, textureY, x, y, width, height);
		untint();
	}

	public void blitSprite(RenderPipeline pipeline, TextureAtlasSprite sprite, int x, int y, int width, int height) {
		blitSprite(pipeline, sprite, x, y, width, height, 0xFFFFFFFF);
	}

	public void blitSprite(RenderPipeline pipeline, TextureAtlasSprite sprite, int x, int y, int width, int height, int color) {
		if ((color >>> 24) == 0) return;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		raw.blit(x, y, 0, width, height, sprite, ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f,
			(color >>> 24) / 255f);
		RenderSystem.disableBlend();
	}

	// ------------------------------------------------------------------ items

	// Draws a player from its render state (menu previews), see AvatarPreview.
	public void entity(com.stellarclient.compat.mc121.state.AvatarRenderState state, float size, org.joml.Vector3f translation,
		org.joml.Quaternionf rotation, org.joml.Quaternionf tilt, int x0, int y0, int x1, int y1) {
		AvatarPreview.draw(raw, state, size, translation, rotation, tilt, x0, y0, x1, y1);
	}

	public void item(ItemStack itemStack, int x, int y) {
		raw.renderItem(itemStack, x, y);
	}

	public void item(ItemStack itemStack, int x, int y, int seed) {
		raw.renderItem(itemStack, x, y, seed);
	}

	public void item(LivingEntity owner, ItemStack itemStack, int x, int y, int seed) {
		raw.renderItem(owner, itemStack, x, y, seed);
	}

	public void fakeItem(ItemStack itemStack, int x, int y) {
		raw.renderFakeItem(itemStack, x, y);
	}

	public void fakeItem(ItemStack itemStack, int x, int y, int seed) {
		raw.renderFakeItem(itemStack, x, y, seed);
	}

	public void itemDecorations(Font font, ItemStack itemStack, int x, int y) {
		raw.renderItemDecorations(font, itemStack, x, y);
	}

	public void itemDecorations(Font font, ItemStack itemStack, int x, int y, String countText) {
		raw.renderItemDecorations(font, itemStack, x, y, countText);
	}

	// ------------------------------------------------------------------ tooltips (drawn at the end of the frame)

	public void setTooltipForNextFrame(Font font, Component text, int xo, int yo) {
		pendingTooltip = () -> raw.renderTooltip(font, text, xo, yo);
	}

	public void setTooltipForNextFrame(Font font, ItemStack itemStack, int xo, int yo) {
		pendingTooltip = () -> raw.renderTooltip(font, itemStack, xo, yo);
	}

	public void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> image, int xo, int yo) {
		pendingTooltip = () -> raw.renderTooltip(font, texts, image, xo, yo);
	}

	public void setTooltipForNextFrame(Font font, List<? extends FormattedCharSequence> lines, int xo, int yo) {
		pendingTooltip = () -> raw.renderTooltip(font, lines, xo, yo);
	}

	public void setTooltipForNextFrame(List<? extends FormattedCharSequence> lines, int xo, int yo) {
		setTooltipForNextFrame(net.minecraft.client.Minecraft.getInstance().font, lines, xo, yo);
	}

	public void setComponentTooltipForNextFrame(Font font, List<Component> lines, int xo, int yo) {
		pendingTooltip = () -> raw.renderComponentTooltip(font, lines, xo, yo);
	}

	// Draws the tooltip asked for this frame, on top of everything.
	public static void flushDeferred(GuiGraphics raw) {
		Runnable r = pendingTooltip;
		pendingTooltip = null;
		if (r != null) {
			raw.flush();
			raw.pose().pushPose();
			raw.pose().translate(0f, 0f, 400f);
			r.run();
			raw.pose().popPose();
		}
	}

	// ------------------------------------------------------------------ helpers

	// 26.3's scissor stack (Stellar reads the current clip from it).
	public static final class Scissors {
		private final Deque<ScreenRectangle> stack = new ArrayDeque<>();

		ScreenRectangle push(ScreenRectangle r) {
			ScreenRectangle top = stack.peekLast();
			ScreenRectangle s = top == null ? r : java.util.Objects.requireNonNullElse(r.intersection(top), ScreenRectangle.empty());
			stack.addLast(s);
			return s;
		}

		void pop() {
			if (!stack.isEmpty()) stack.removeLast();
		}

		public ScreenRectangle peek() {
			return stack.peekLast();
		}
	}

	// 26.3's 2D pose stack, kept in step with 1.21's PoseStack.
	public static final class Pose extends Matrix3x2fStack {
		private final PoseStack stack;

		Pose(PoseStack stack) {
			super(16);
			this.stack = stack;
			refresh();
		}

		void refresh() {
			Matrix4f m = stack.last().pose();
			set(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31());
		}

		@Override
		public Matrix3x2fStack pushMatrix() {
			stack.pushPose();
			return this;
		}

		@Override
		public Matrix3x2fStack popMatrix() {
			stack.popPose();
			refresh();
			return this;
		}

		@Override
		public Matrix3x2f translate(float x, float y) {
			stack.translate(x, y, 0f);
			refresh();
			return this;
		}

		@Override
		public Matrix3x2f scale(float x, float y) {
			stack.scale(x, y, 1f);
			refresh();
			return this;
		}

		@Override
		public Matrix3x2f scale(float xy) {
			return scale(xy, xy);
		}

		@Override
		public Matrix3x2f rotate(float ang) {
			stack.mulPose(Axis.ZP.rotation(ang));
			refresh();
			return this;
		}
	}
}
*///?}
