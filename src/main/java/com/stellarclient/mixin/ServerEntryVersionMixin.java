package com.stellarclient.mixin;

import com.stellarclient.connection.ServerVersions;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server Version on the server list (only with ViaFabricPlus): each row shows the version Stellar joins it
 * with, as a small tag left of the player count. A server on Auto whose ping found a version the picker
 * offers is not marked incompatible, since Stellar joins it fine.
 */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class ServerEntryVersionMixin {
	@Shadow
	@Final
	private ServerData serverData;

	@Inject(method = "refreshStatus", at = @At("HEAD"))
	private void stellar$joinableOnAuto(CallbackInfo ci) {
		if (serverData.state() == ServerData.State.INCOMPATIBLE && ServerVersions.joinableOnAuto(serverData)) {
			serverData.setState(ServerData.State.SUCCESSFUL);
		}
	}

	//? if =1.21.2 {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$versionTag(GuiGraphicsExtractor g, int index, int top, int left, int width, int height, int mouseX, int mouseY,
		boolean hovered, float a, CallbackInfo ci) {
		String label = ServerVersions.rowLabel(serverData);
		if (label == null) return;
		int contentRight = left + width, contentY = top, contentX = left; // what 26.x's getContent* give
	*///?} elif <1.21.2 {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$versionTag(net.minecraft.client.gui.GuiGraphics raw, int index, int top, int left, int rowWidth, int rowHeight, int mouseX, int mouseY,
		boolean hovered, float a, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
		String label = ServerVersions.rowLabel(serverData);
		if (label == null) return;
		int contentX = left, contentY = top, contentRight = left + rowWidth;
	*///?} elif <1.21.9 && !=1.21.4 {
	/*// Before 1.21.9 the row is drawn by render(graphics, index, top, left, width, height, mouseX, mouseY, hovered, delta).
	@Inject(method = "render", at = @At("TAIL"))
	private void stellar$versionTag(GuiGraphicsExtractor g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered,
		float a, CallbackInfo ci) {
		String label = ServerVersions.rowLabel(serverData);
		if (label == null) return;
		int contentRight = left + width, contentY = top, contentX = left;
	*///?} else {
	//? if !=1.21.4 {
	@Inject(method = "extractContent", at = @At("TAIL"))
	//? if >=26.4 {
	/*private void stellar$versionTag(GuiGraphicsExtractor g, boolean hovered, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	*///?} else
	private void stellar$versionTag(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a, CallbackInfo ci) {
	//?} else {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$versionTag(GuiGraphicsExtractor g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered,
		float a, CallbackInfo ci) {
	*///?}
		String label = ServerVersions.rowLabel(serverData);
		if (label == null) return;
		ServerSelectionList.OnlineServerEntry self = (ServerSelectionList.OnlineServerEntry) (Object) this;
		//? if !=1.21.4 {
		int contentX = self.getContentX(), contentY = self.getContentY(), contentRight = self.getContentRight();
		//?}
	//?}
		Minecraft mc = Minecraft.getInstance();
		//? if =1.21.4 {
		/*int contentRight = left + width, contentX = left, contentY = top;
		*///?}
		// Where Minecraft put the player count (or the version when incompatible), as in extractContent.
		Component status = serverData.state() == ServerData.State.INCOMPATIBLE
			? serverData.version.copy().withStyle(ChatFormatting.RED) : serverData.status;
		int statusX = contentRight - 10 - 5 - mc.font.width(status) - 5;
		boolean forced = !label.startsWith(ServerVersions.AUTO);
		float tw = Text.width(TextRole.CAPTION, label) + 8;
		float right = statusX - (mc.font.width(status) > 0 ? 5 : 0);
		float x = right - tw;
		float y = contentY;
		float h = 9;
		// Keep clear of the server's name.
		float nameRight = contentX + 35 + mc.font.width(serverData.name) + 6;
		if (x < nameRight) return;
		int accent = Tokens.accent();
		Paint.rect(g, x, y, tw, h, Tokens.R_CONTROL, forced ? Theme.withAlpha(accent, 0x40) : 0x50101418);
		Paint.outline(g, x, y, tw, h, Tokens.R_CONTROL, 1, forced ? Theme.withAlpha(accent, 0xB0) : 0x30FFFFFF);
		Text.drawCentered(g, TextRole.CAPTION, label, x + tw / 2f, y + h / 2f, forced ? 0xFFFFFFFF : 0xFFB8BCC2);
		if (mouseX >= x && mouseX <= x + tw && mouseY >= y && mouseY <= y + h) {
			String joins = ServerVersions.joinsWith(serverData);
			String tip = forced ? "Stellar joins this server with Minecraft " + label + ". Change it with Edit."
				: joins != null ? "Auto: Stellar joins with Minecraft " + joins + ", the version this server reports. Change it with Edit."
				: "Auto: Stellar finds this server's version when it answers. Change it with Edit.";
			//? if !=1.21.4 {
			g.setTooltipForNextFrame(mc.font.split(Component.literal(tip), 200), mouseX, mouseY);
			//?} else {
			/*if (mc.screen != null) mc.screen.setTooltipForNextRenderPass(mc.font.split(Component.literal(tip), 200));
			*///?}
		}
	}
}
