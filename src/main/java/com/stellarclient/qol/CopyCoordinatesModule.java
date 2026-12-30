package com.stellarclient.qol;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.data.ServerRules;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.social.Notifications;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/** Copy Coordinates: a key that puts where you stand on the clipboard, ready to paste to a friend. */
public class CopyCoordinatesModule extends Module {
	public final ModeSetting format = add(new ModeSetting("format", "Write them as", "100 64 -20", "100 64 -20", "100, 64, -20", "X: 100 Y: 64 Z: -20", "/tp 100 64 -20"));
	public final BooleanSetting world = add(new BooleanSetting("world", "Add the dimension's name", false));

	public final KeyMapping key = Keybinds.controls("key.stellar.copy_coordinates", InputConstants.UNKNOWN.getValue());

	public CopyCoordinatesModule() {
		super("copy_coordinates", "Copy Coordinates", "Copies your coordinates, ready to paste in chat or to a friend.", Category.WORLD, true);
	}

	@Override
	protected Keybind createBind() {
		return new Keybind(key, true, m -> "copies where you stand", Mode.PRESS);
	}

	@Override
	public boolean handlesOwnKey() {
		return true;
	}

	@Override
	public String description() {
		String k = boundKey(key);
		return k == null ? "Copies your coordinates, ready to paste to a friend. Set its key first: it has none yet."
			: "Press " + k + " to copy your coordinates, ready to paste to a friend.";
	}

	/** Where the player stands, written the way the settings say. */
	public String text(Minecraft mc) {
		int x = mc.player.getBlockX(), y = mc.player.getBlockY(), z = mc.player.getBlockZ();
		String at = switch (format.get()) {
			case "100, 64, -20" -> x + ", " + y + ", " + z;
			case "X: 100 Y: 64 Z: -20" -> "X: " + x + " Y: " + y + " Z: " + z;
			case "/tp 100 64 -20" -> "/tp " + x + " " + y + " " + z;
			default -> x + " " + y + " " + z;
		};
		if (!world.get() || format.is("/tp 100 64 -20")) return at;
		var d = mc.level.dimension();
		return at + (d == Level.NETHER ? " (Nether)" : d == Level.END ? " (End)" : d == Level.OVERWORLD ? " (Overworld)" : "");
	}

	@Override
	public void tick(Minecraft mc) {
		boolean pressed = false;
		while (key.consumeClick()) pressed = true;
		if (!pressed || !enabled || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		if (ServerRules.hidesCoordinates(mc)) {
			Notifications.toast(name(), "This server hides coordinates.", 0xFFFACC15);
			return;
		}
		String text = text(mc);
		mc.keyboardHandler.setClipboard(text);
		Notifications.toast("Coordinates copied", Modules.STREAMER.hidesCoords() ? "Hidden by Streamer Mode" : text, 0xFF4ADE80);
	}
}
