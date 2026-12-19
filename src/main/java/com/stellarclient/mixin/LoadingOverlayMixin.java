//? if >=1.21.5 || =1.21.2 {
package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.stellarclient.gui.loading.StellarLoading;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The loading screen in Stellar's look: midnight background, the Stellar wordmark instead of the Mojang Studios
 * logo, and a purple progress bar. Vanilla keeps doing the timing, fading and progress, so only the drawing changes.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
	//? if =1.21.2 {
	/*@Inject(method = "registerTextures", at = @At("TAIL"))
	private static void stellar$registerWordmark(net.minecraft.client.Minecraft minecraft, CallbackInfo ci) {
		minecraft.getTextureManager().register(StellarLoading.WORDMARK, new StellarLoading.WordmarkTexture());
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int stellar$background(IntSupplier brand) {
		return StellarLoading.BACKGROUND;
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIIIIII)V", ordinal = 0))
	private void stellar$wordmark(GuiGraphicsExtractor g, java.util.function.Function<Identifier, net.minecraft.client.renderer.rendertype.RenderType> pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
		int w = g.guiWidth(), h = g.guiHeight();
		int drawW = (int) (Math.min(w * 0.75, h) * 0.25 * 4 * 0.9);
		int drawH = drawW * StellarLoading.WORDMARK_HEIGHT / StellarLoading.WORDMARK_WIDTH;
		g.blit(net.minecraft.client.renderer.rendertype.RenderType::guiTextured, StellarLoading.WORDMARK, (w - drawW) / 2, (h - drawH) / 2, 0f, 0f, drawW, drawH,
			StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, color);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIIIIII)V", ordinal = 1))
	private void stellar$skipSecondHalf(GuiGraphicsExtractor g, java.util.function.Function<Identifier, net.minecraft.client.renderer.rendertype.RenderType> pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
	}

	@Redirect(method = "drawProgressBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(IIII)I"))
	private int stellar$barColor(int alpha, int red, int green, int blue) {
		return ARGB.color(alpha, StellarLoading.ACCENT_RED, StellarLoading.ACCENT_GREEN, StellarLoading.ACCENT_BLUE);
	}
	*///?} else {
	@Inject(method = "registerTextures", at = @At("TAIL"))
	private static void stellar$registerWordmark(TextureManager textures, CallbackInfo ci) {
		//? if >=26.4 {
		/*textures.registerProvider(StellarLoading.WORDMARK, new StellarLoading.WordmarkTexture());
		*///?} else
		textures.registerAndLoad(StellarLoading.WORDMARK, new StellarLoading.WordmarkTexture());
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int stellar$background(IntSupplier brand) {
		return StellarLoading.BACKGROUND;
	}

	/** Vanilla draws the Mojang logo in two halves; the first call draws the whole Stellar wordmark instead. */
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V",
		ordinal = 0))
	private void stellar$wordmark(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
		int w = g.guiWidth(), h = g.guiHeight();
		// Vanilla's logo is 4 quarters wide, each a quarter of min(75% width, height); the wordmark gets the same width.
		int drawW = (int) (Math.min(w * 0.75, h) * 0.25 * 4 * 0.9);
		int drawH = drawW * StellarLoading.WORDMARK_HEIGHT / StellarLoading.WORDMARK_WIDTH;
		g.blit(RenderPipelines.GUI_TEXTURED, StellarLoading.WORDMARK, (w - drawW) / 2, (h - drawH) / 2, 0f, 0f, drawW, drawH,
			StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, color);
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V",
		ordinal = 1))
	private void stellar$skipSecondHalf(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
	}

	@Redirect(method = "extractProgressBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(IIII)I"))
	private int stellar$barColor(int alpha, int red, int green, int blue) {
		return ARGB.color(alpha, StellarLoading.ACCENT_RED, StellarLoading.ACCENT_GREEN, StellarLoading.ACCENT_BLUE);
	}
	//?}
}
//?} else {
/*package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stellarclient.gui.loading.StellarLoading;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.4: render and drawProgressBar, blits with a RenderType function.
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
	@Inject(method = "registerTextures", at = @At("TAIL"))
	private static void stellar$registerWordmark(TextureManager textures, CallbackInfo ci) {
		textures.registerAndLoad(StellarLoading.WORDMARK, new StellarLoading.WordmarkTexture());
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int stellar$background(IntSupplier brand) {
		return StellarLoading.BACKGROUND;
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIIIIII)V",
		ordinal = 0))
	private void stellar$wordmark(GuiGraphics g, Function<ResourceLocation, RenderType> type, ResourceLocation texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
		int w = g.guiWidth(), h = g.guiHeight();
		int drawW = (int) (Math.min(w * 0.75, h) * 0.25 * 4 * 0.9);
		int drawH = drawW * StellarLoading.WORDMARK_HEIGHT / StellarLoading.WORDMARK_WIDTH;
		g.blit(RenderType::guiTextured, StellarLoading.WORDMARK, (w - drawW) / 2, (h - drawH) / 2, 0f, 0f, drawW, drawH,
			StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, StellarLoading.WORDMARK_WIDTH, StellarLoading.WORDMARK_HEIGHT, color);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIIIIII)V",
		ordinal = 1))
	private void stellar$skipSecondHalf(GuiGraphics g, Function<ResourceLocation, RenderType> type, ResourceLocation texture, int x, int y, float u, float v,
		int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color, Operation<Void> original) {
	}

	@Redirect(method = "drawProgressBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(IIII)I"))
	private int stellar$barColor(int alpha, int red, int green, int blue) {
		return ARGB.color(alpha, StellarLoading.ACCENT_RED, StellarLoading.ACCENT_GREEN, StellarLoading.ACCENT_BLUE);
	}
}
*///?}
