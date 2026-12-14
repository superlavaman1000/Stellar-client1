package com.stellarclient.studio;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Studio: the screenshot gallery, and Copy / Studio buttons on the "Saved screenshot" message. */
public class StudioModule extends Module {
	public final BooleanSetting saveLocations = add(new BooleanSetting("save_locations", "Remember where each screenshot was taken", true));
	public final BooleanSetting watermark = add(new BooleanSetting("watermark", "Stellar watermark on new screenshots", false));
	public final BooleanSetting chatButtons = add(new BooleanSetting("chat_buttons", "Copy and Studio buttons on new screenshots", true));
	public final BooleanSetting autoCopy = add(new BooleanSetting("auto_copy", "Copy new screenshots to the clipboard", false));

	public StudioModule() {
		super("studio", "Stellar Studio", "Your screenshot gallery: preview, copy to clipboard, open and delete.", Category.RECORDING, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new StudioScreen(parent);
	}
}
