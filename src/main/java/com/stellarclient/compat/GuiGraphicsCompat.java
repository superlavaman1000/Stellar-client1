package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.stellarclient.compat.cursor.CursorType;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

// 26.3's GuiGraphicsExtractor method names on 1.21.5's GuiGraphics (injected by Loom, versions/1.21.5/gradle.properties
// stellar.injected_interfaces; added at runtime by mixin.compat.GuiGraphicsCompatMixin). Each one calls the 1.21.5 method.
// 1.21.5 draws the GUI straight away in paint order, so the 26.3 "strata" are flushes and RenderPipelines map to
// the matching RenderType.
public interface GuiGraphicsCompat {
	private GuiGraphics self() {
		return (GuiGraphics) (Object) this;
	}

	static Function<ResourceLocation, RenderType> type(RenderPipeline pipeline) {
		return pipeline == RenderPipelines.GUI_TEXTURED_OVERLAY ? RenderType::guiTexturedOverlay : RenderType::guiTextured;
	}

	// ---- text
	default void text(Font font, @Nullable String str, int x, int y, int color) {
		self().drawString(font, str, x, y, color);
	}

	default void text(Font font, @Nullable String str, int x, int y, int color, boolean dropShadow) {
		self().drawString(font, str, x, y, color, dropShadow);
	}

	default void text(Font font, FormattedCharSequence str, int x, int y, int color) {
		self().drawString(font, str, x, y, color);
	}

	default void text(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow) {
		self().drawString(font, str, x, y, color, dropShadow);
	}

	default void text(Font font, Component str, int x, int y, int color) {
		self().drawString(font, str, x, y, color);
	}

	default void text(Font font, Component str, int x, int y, int color, boolean dropShadow) {
		self().drawString(font, str, x, y, color, dropShadow);
	}

	default void centeredText(Font font, String str, int x, int y, int color) {
		self().drawCenteredString(font, str, x, y, color);
	}

	default void centeredText(Font font, Component str, int x, int y, int color) {
		self().drawCenteredString(font, str, x, y, color);
	}

	default void centeredText(Font font, FormattedCharSequence str, int x, int y, int color) {
		self().drawCenteredString(font, str, x, y, color);
	}

	default void textWithWordWrap(Font font, FormattedText str, int x, int y, int width, int color) {
		self().drawWordWrap(font, str, x, y, width, color);
	}

	default void textWithWordWrap(Font font, FormattedText str, int x, int y, int width, int color, boolean dropShadow) {
		self().drawWordWrap(font, str, x, y, width, color, dropShadow);
	}

	// ---- shapes
	default void outline(int x, int y, int width, int height, int color) {
		self().renderOutline(x, y, width, height, color);
	}

	default void horizontalLine(int x0, int x1, int y, int color) {
		self().hLine(x0, x1, y, color);
	}

	default void verticalLine(int x, int y0, int y1, int color) {
		self().vLine(x, y0, y1, color);
	}

	// ---- textures
	default void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int textureWidth, int textureHeight) {
		self().blit(type(pipeline), texture, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	default void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int textureWidth, int textureHeight, int color) {
		self().blit(type(pipeline), texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
	}

	default void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int srcWidth, int srcHeight, int textureWidth, int textureHeight) {
		self().blit(type(pipeline), texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight);
	}

	default void blit(RenderPipeline pipeline, ResourceLocation texture, int x, int y, float u, float v, int width, int height,
			int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color) {
		self().blit(type(pipeline), texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, color);
	}

	default void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height) {
		self().blitSprite(type(pipeline), sprite, x, y, width, height);
	}

	default void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height, int color) {
		self().blitSprite(type(pipeline), sprite, x, y, width, height, color);
	}

	default void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int width, int height, float alpha) {
		self().blitSprite(type(pipeline), sprite, x, y, width, height, net.minecraft.util.ARGB.white(alpha));
	}

	default void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
			int x, int y, int width, int height) {
		self().blitSprite(type(pipeline), sprite, textureWidth, textureHeight, u, v, x, y, width, height);
	}

	default void blitSprite(RenderPipeline pipeline, ResourceLocation sprite, int textureWidth, int textureHeight, int u, int v,
			int x, int y, int width, int height, int color) {
		// 1.21.5 has no tinted version of this one: draw the whole sprite, tinted, clipped to the part
		self().enableScissor(x, y, x + width, y + height);
		self().blitSprite(type(pipeline), sprite, x - u, y - v, textureWidth, textureHeight, color);
		self().disableScissor();
	}

	// ---- items
	default void item(ItemStack stack, int x, int y) {
		self().renderItem(stack, x, y);
	}

	default void item(ItemStack stack, int x, int y, int seed) {
		self().renderItem(stack, x, y, seed);
	}

	default void fakeItem(ItemStack stack, int x, int y) {
		self().renderFakeItem(stack, x, y);
	}

	default void itemDecorations(Font font, ItemStack stack, int x, int y) {
		self().renderItemDecorations(font, stack, x, y);
	}

	default void itemDecorations(Font font, ItemStack stack, int x, int y, @Nullable String countText) {
		self().renderItemDecorations(font, stack, x, y, countText);
	}

	// ---- tooltips: 1.21.5 screens take the tooltip for the next frame themselves
	default void setTooltipForNextFrame(List<FormattedCharSequence> lines, int x, int y) {
		var screen = Minecraft.getInstance().screen;
		if (screen != null) screen.setTooltipForNextRenderPass(lines);
	}

	default void setTooltipForNextFrame(Font font, Component text, int x, int y) {
		setTooltipForNextFrame(font.split(text, 200), x, y);
	}

	// ---- layering: 1.21.5 draws in paint order; a new "stratum" just draws what is batched so far
	default void nextStratum() {
		self().flush();
	}

	default void blurBeforeThisStratum() {
		// what 1.21.5's Screen.renderBlurredBackground does: blur everything drawn so far
		self().flush();
		Minecraft.getInstance().gameRenderer.processBlurEffect();
	}

	// ---- cursor shapes don't exist on 1.21.5
	default void requestCursor(CursorType cursor) {
	}
}
*///?}
