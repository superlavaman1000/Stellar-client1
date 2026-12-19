package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.CombatTracker;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* The Stellar death card: where you died, how long you lived and what you lost. ^/
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {
	//? if >=1.21.11 {
	@Shadow
	@Final
	private LocalPlayer player;
	//?}

	//? if =1.21.2
	/^@Inject(method = "render", at = @At("TAIL"))^/
	//? if !=1.21.2
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	//? if >=26.4 {
	/^private void stellar$card(GuiGraphicsExtractor g, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	^///?} else
	private void stellar$card(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!Modules.DEATH_WAYPOINTS.enabled || !Modules.DEATH_WAYPOINTS.card.get()) return;
		Screen self = (Screen) (Object) this;
		Minecraft mc = Minecraft.getInstance();
		//? if <1.21.11
		/^LocalPlayer player = mc.player; if (player == null) return;^/
		List<String[]> rows = new ArrayList<>();
		String where = com.stellarclient.data.ServerRules.hidesCoordinates(mc) ? "Hidden by server" : Modules.STREAMER.hidesCoords() ? "Hidden"
			: player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ();
		String dimension = Waypoints.dimension(mc);
		dimension = switch (dimension) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> dimension.substring(dimension.indexOf(':') + 1);
		};
		rows.add(new String[] {"Died at", where + "  ·  " + dimension});
		int seconds = player.tickCount / 20;
		rows.add(new String[] {"Alive for", seconds >= 3600 ? (seconds / 3600) + "h " + (seconds / 60 % 60) + "m"
			: (seconds / 60) + "m " + (seconds % 60) + "s"});
		if (CombatTracker.streakAtDeath() > 0) rows.add(new String[] {"Kill streak", String.valueOf(CombatTracker.streakAtDeath())});
		if (Modules.DEATH_WAYPOINTS.keepsWaypoint()) rows.add(new String[] {"Waypoint", "\"Death\" marks the spot"});

		int w = 210, rowH = 11, h = rows.size() * rowH + 22;
		int x = (self.width - w) / 2, y = self.height / 4 + 124;
		if (y + h > self.height - 4) y = self.height - 4 - h;
		Theme.rounded(g, x, y, w, h, 3, 0xF20E0E18);
		g.fillGradient(x + 3, y, x + w - 3, y + 1, Theme.withAlpha(Theme.PRIMARY, 0xAA), Theme.withAlpha(Theme.SECONDARY, 0xAA));
		g.text(mc.font, "✦ Stellar", x + 8, y + 6, Theme.PRIMARY_HOVER, false);
		for (int i = 0; i < rows.size(); i++) {
			int ry = y + 18 + i * rowH;
			g.text(mc.font, rows.get(i)[0], x + 8, ry, Theme.TEXT_FAINT, false);
			String value = rows.get(i)[1];
			g.text(mc.font, value, x + w - 8 - mc.font.width(value), ry, Theme.TEXT, false);
		}
	}
}
*///?} else {
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.CombatTracker;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Stellar death card: where you died, how long you lived and what you lost. */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {
	//? if <1.21.2 {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$card(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float a, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
	*///?} else {
	//? if !=1.21.4 {
	// The screen keeps the player from 1.21.11 on.
	//? if >=1.21.11 {
	@Shadow
	@Final
	private LocalPlayer player;
	//?}

	//? if =1.21.2
	/*@Inject(method = "render", at = @At("TAIL"))*/
	//? if !=1.21.2
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	//?} else {
	/*@Inject(method = "render", at = @At("TAIL"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$card(GuiGraphicsExtractor g, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	*///?} else
	private void stellar$card(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
	//?}
		if (!Modules.DEATH_WAYPOINTS.enabled || !Modules.DEATH_WAYPOINTS.card.get()) return;
		Screen self = (Screen) (Object) this;
		Minecraft mc = Minecraft.getInstance();
		//? if >=1.21.4 <1.21.11 {
		/*LocalPlayer player = mc.player;
		if (player == null) return;
		*///?}
		//? if =1.21.2
		/*LocalPlayer player = mc.player; if (player == null) return;*/
		List<String[]> rows = new ArrayList<>();
		String where = com.stellarclient.data.ServerRules.hidesCoordinates(mc) ? "Hidden by server" : Modules.STREAMER.hidesCoords() ? "Hidden"
			: player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ();
		String dimension = Waypoints.dimension(mc);
		dimension = switch (dimension) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> dimension.substring(dimension.indexOf(':') + 1);
		};
		rows.add(new String[] {"Died at", where + "  ·  " + dimension});
		int seconds = player.tickCount / 20;
		rows.add(new String[] {"Alive for", seconds >= 3600 ? (seconds / 3600) + "h " + (seconds / 60 % 60) + "m"
			: (seconds / 60) + "m " + (seconds % 60) + "s"});
		if (CombatTracker.streakAtDeath() > 0) rows.add(new String[] {"Kill streak", String.valueOf(CombatTracker.streakAtDeath())});
		if (Modules.DEATH_WAYPOINTS.keepsWaypoint()) rows.add(new String[] {"Waypoint", "\"Death\" marks the spot"});

		int w = 210, rowH = 11, h = rows.size() * rowH + 22;
		int x = (self.width - w) / 2, y = self.height / 4 + 124;
		if (y + h > self.height - 4) y = self.height - 4 - h;
		Theme.rounded(g, x, y, w, h, 3, 0xF20E0E18);
		g.fillGradient(x + 3, y, x + w - 3, y + 1, Theme.withAlpha(Theme.PRIMARY, 0xAA), Theme.withAlpha(Theme.SECONDARY, 0xAA));
		g.text(mc.font, "✦ Stellar", x + 8, y + 6, Theme.PRIMARY_HOVER, false);
		for (int i = 0; i < rows.size(); i++) {
			int ry = y + 18 + i * rowH;
			g.text(mc.font, rows.get(i)[0], x + 8, ry, Theme.TEXT_FAINT, false);
			String value = rows.get(i)[1];
			g.text(mc.font, value, x + w - 8 - mc.font.width(value), ry, Theme.TEXT, false);
		}
	}
}
//?}
