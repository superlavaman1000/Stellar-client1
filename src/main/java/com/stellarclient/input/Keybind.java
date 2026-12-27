package com.stellarclient.input;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * One Stellar keybind: a vanilla {@link KeyMapping} (so keyboard keys and mouse buttons both work, and
 * Minecraft tracks presses for us) plus how it acts: Toggle, Hold or Press.
 *
 * Keys that also appear in Minecraft's Controls screen (Zoom, Freelook, Orbit, ...) are saved in
 * options.txt, so changing them here or in Controls is the same change. Module keys stay out of Controls
 * and are saved in Stellar's config.
 */
public final class Keybind {
	private static boolean hookWarned;

	public enum Mode {
		TOGGLE("Toggle"),
		HOLD("Hold"),
		PRESS("Press");

		public final String label;

		Mode(String label) {
			this.label = label;
		}

		public static Mode of(String label) {
			for (Mode m : values()) if (m.label.equalsIgnoreCase(label)) return m;
			return null;
		}
	}

	public final KeyMapping mapping;
	/** Listed in Minecraft's Controls screen and saved in options.txt. */
	public final boolean inControls;
	private final List<Mode> modes;
	private final Function<Mode, String> hint;
	private Mode mode;

	public Keybind(KeyMapping mapping, boolean inControls, Function<Mode, String> hint, Mode... modes) {
		this.mapping = mapping;
		this.inControls = inControls;
		this.hint = hint;
		this.modes = List.of(modes);
		this.mode = modes[0];
	}

	public List<Mode> modes() {
		return modes;
	}

	public Mode mode() {
		return mode;
	}

	public boolean is(Mode m) {
		return mode == m;
	}

	public void setMode(Mode m) {
		if (m != null && modes.contains(m)) mode = m;
	}

	/** Moves to the next mode this key offers. */
	public void cycleMode() {
		mode = modes.get((modes.indexOf(mode) + 1) % modes.size());
	}

	/** What the key does in its current mode, in a few words. */
	public String hint() {
		return hint == null ? "" : hint.apply(mode);
	}

	public InputConstants.Key key() {
		return KeyMappingHelper.getBoundKeyOf(mapping);
	}

	public boolean unbound() {
		return mapping.isUnbound();
	}

	/** The bound key's name, or "None". */
	public String label() {
		return unbound() ? "None" : mapping.getTranslatedKeyMessage().getString();
	}

	public void setKey(InputConstants.Key key) {
		try {
			mapping.setKey(key);
		} catch (RuntimeException e) {
			// Another mod's hook on setKey failed (Freecam 1.5+ while the game's options don't exist yet, at start-up):
			// set the key without it, so the bind (and the rest of the settings being loaded) isn't lost.
			((com.stellarclient.mixin.KeyMappingClicksAccessor) mapping).stellar$setKeyDirect(key);
			if (!hookWarned) {
				hookWarned = true;
				com.stellarclient.StellarClient.LOGGER.warn("Another mod failed while Stellar set a key; set it directly instead", e);
			}
		}
		KeyMapping.resetMapping();
		mapping.setDown(false);
		while (mapping.consumeClick()) {
			// drop presses counted under the old key
		}
		Minecraft mc = Minecraft.getInstance();
		if (inControls && mc != null && mc.options != null) mc.options.save();
	}

	public void reset() {
		setKey(mapping.getDefaultKey());
	}
}
