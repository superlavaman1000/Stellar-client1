package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.chat.ChatSearchScreen;
import com.stellarclient.chat.ChatTabs;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.stellarclient.gui.Ui;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^* Ctrl+F in chat opens Stellar's chat search; the chat tabs draw and click here. ^/
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	//? if >=1.21.9
	private void stellar$search(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
	//? else
	//private void stellar$search(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) { KeyEvent event = new KeyEvent(key, scancode, modifiers);
		if (Modules.CHAT.enabled && event.key() == InputConstants.KEY_F && Ui.ctrl(event)) {
			Minecraft.getInstance().gui.setScreen(new ChatSearchScreen(null));
			cir.setReturnValue(true);
		}
	}

	//? if =1.21.2
	/^@Inject(method = "render", at = @At("TAIL"))^/
	//? if !=1.21.2
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	//? if >=26.4 {
	/^private void stellar$tabs(GuiGraphicsExtractor g, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	^///?} else
	private void stellar$tabs(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ChatTabs.render(g, Minecraft.getInstance().font, g.guiHeight(), mouseX, mouseY);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	//? if >=1.21.9
	private void stellar$clickTab(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
	//? else
	//private void stellar$clickTab(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) { MouseButtonEvent event = MouseButtonEvent.of(x, y, button);
		Screen self = (Screen) (Object) this;
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && ChatTabs.click(Minecraft.getInstance().font, self.height, event.x(), event.y())) {
			cir.setReturnValue(true);
		}
	}
}
*///?} else {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.chat.ChatSearchScreen;
import com.stellarclient.chat.ChatTabs;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.stellarclient.gui.Ui;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ctrl+F in chat opens Stellar's chat search; the chat tabs draw and click here. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 {
	//? if <1.21.2 {
	/*private void stellar$search(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?} else
	private void stellar$search(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
	//?} else {
	/*private void stellar$search(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?}
		if (Modules.CHAT.enabled && event.key() == InputConstants.KEY_F && Ui.ctrl(event)) {
			Minecraft.getInstance().gui.setScreen(new ChatSearchScreen(null));
			cir.setReturnValue(true);
		}
	}

	//? if <1.21.2 {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$tabs(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float a, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
	*///?} else {
	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "render", at = @At("TAIL"))*/
	//? if !=1.21.2
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	//?} else {
	/*@Inject(method = "render", at = @At("TAIL"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$tabs(GuiGraphicsExtractor g, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	*///?} else
	private void stellar$tabs(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
	//?}
		ChatTabs.render(g, Minecraft.getInstance().font, g.guiHeight(), mouseX, mouseY);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 {
	//? if <1.21.2 {
	/*private void stellar$clickTab(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
		MouseButtonEvent event = new MouseButtonEvent(mx, my, button);
	*///?} else
	private void stellar$clickTab(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
	//?} else {
	/*private void stellar$clickTab(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
		MouseButtonEvent event = new MouseButtonEvent(mouseX, mouseY, button);
	*///?}
		Screen self = (Screen) (Object) this;
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && ChatTabs.click(Minecraft.getInstance().font, self.height, event.x(), event.y())) {
			cir.setReturnValue(true);
		}
	}
}
//?}
