package com.stellarclient.mixin;

//? if >=1.21.2 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.stellarclient.inventory.InventoryStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventory Style: swaps container artwork for the styled panel, tints what it keeps, and recolours the labels. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class InventoryStyleGraphicsMixin {
	@Unique
	private boolean stellar$reblit;

	//? if =1.21.2 {
	/*// 1.21.2: blits take a RenderType function, text is drawString (returns the width).
	@Shadow
	public abstract void blit(java.util.function.Function<Identifier, net.minecraft.client.renderer.RenderType> pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
		int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color);

	@Shadow
	public abstract void blitSprite(java.util.function.Function<Identifier, net.minecraft.client.renderer.RenderType> pipeline, Identifier location, int x, int y, int width, int height, int color);

	@Inject(method = "blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void stellar$stylePanel(java.util.function.Function<Identifier, net.minecraft.client.renderer.RenderType> pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
		int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color, CallbackInfo ci) {
		if (stellar$reblit) return;
		if (InventoryStyle.replaceBlit((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height)) {
			ci.cancel();
			return;
		}
		int tinted = InventoryStyle.tintBlit(texture, color);
		if (tinted == color) return;
		ci.cancel();
		stellar$reblit = true;
		try {
			blit(pipeline, texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, tinted);
		} finally {
			stellar$reblit = false;
		}
	}

	@Inject(method = "blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void stellar$tintTabs(java.util.function.Function<Identifier, net.minecraft.client.renderer.RenderType> pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
		if (stellar$reblit) return;
		int tinted = InventoryStyle.tintSprite(sprite, color);
		if (tinted == color) return;
		ci.cancel();
		stellar$reblit = true;
		try {
			blitSprite(pipeline, sprite, x, y, width, height, tinted);
		} finally {
			stellar$reblit = false;
		}
	}

	@Shadow
	public abstract int drawString(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow);

	@Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I", at = @At("HEAD"), cancellable = true)
	private void stellar$label(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> cir) {
		if (stellar$reblit || !InventoryStyle.active()) return;
		int c = InventoryStyle.labelColor(color);
		if (c == color) return;
		stellar$reblit = true;
		try {
			cir.setReturnValue(drawString(font, str, x, y, c, InventoryStyle.labelShadow(color, dropShadow)));
		} finally {
			stellar$reblit = false;
		}
	}
	*///?}
	//? if !=1.21.2 {
	@Shadow
	public abstract void blit(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
		int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color);

	@Shadow
	public abstract void blitSprite(RenderPipeline pipeline, Identifier location, int x, int y, int width, int height, int color);

	@Inject(method = "blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$stylePanel(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
		int srcWidth, int srcHeight, int textureWidth, int textureHeight, int color, CallbackInfo ci) {
		if (stellar$reblit) return;
		if (InventoryStyle.replaceBlit((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height)) {
			ci.cancel();
			return;
		}
		int tinted = InventoryStyle.tintBlit(texture, color);
		if (tinted == color) return;
		ci.cancel();
		stellar$reblit = true;
		try {
			blit(pipeline, texture, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, tinted);
		} finally {
			stellar$reblit = false;
		}
	}

	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$tintTabs(RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
		if (stellar$reblit) return;
		int tinted = InventoryStyle.tintSprite(sprite, color);
		if (tinted == color) return;
		ci.cancel();
		stellar$reblit = true;
		try {
			blitSprite(pipeline, sprite, x, y, width, height, tinted);
		} finally {
			stellar$reblit = false;
		}
	}

	//? if >=1.21.6 {
	@Shadow
	public abstract void text(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow);

	@Inject(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), cancellable = true)
	private void stellar$label(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow, CallbackInfo ci) {
		if (stellar$reblit || !InventoryStyle.active()) return;
		int c = InventoryStyle.labelColor(color);
		if (c == color) return;
		ci.cancel();
		stellar$reblit = true;
		try {
			text(font, str, x, y, c, InventoryStyle.labelShadow(color, dropShadow));
		} finally {
			stellar$reblit = false;
		}
	}
	//?} else {
	/*// 1.21.5: container labels go through drawString, which returns the end x.
	@Shadow
	public abstract int drawString(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow);

	@Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I", at = @At("HEAD"), cancellable = true)
	private void stellar$label(Font font, FormattedCharSequence str, int x, int y, int color, boolean dropShadow,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> cir) {
		if (stellar$reblit || !InventoryStyle.active()) return;
		int c = InventoryStyle.labelColor(color);
		if (c == color) return;
		stellar$reblit = true;
		try {
			cir.setReturnValue(drawString(font, str, x, y, c, InventoryStyle.labelShadow(color, dropShadow)));
		} finally {
			stellar$reblit = false;
		}
	}
	*///?}
	//?}
}
//?}
