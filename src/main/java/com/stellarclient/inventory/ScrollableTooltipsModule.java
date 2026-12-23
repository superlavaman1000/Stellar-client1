package com.stellarclient.inventory;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.joml.Vector2i;
import org.joml.Vector2ic;

/**
 * Tooltips taller than the screen start at their first line and move with the scroll wheel. Shorter ones are left
 * where Minecraft puts them, and the wheel then does what it always does.
 */
public class ScrollableTooltipsModule extends Module {
	/** Room kept above and below, so the tooltip's frame stays on screen. */
	private static final int MARGIN = 4;
	/** A tooltip not drawn for this long is gone: the wheel belongs to the screen again. */
	private static final long GONE_NANOS = 200_000_000L;

	public final NumberSetting speed = add(new NumberSetting("speed", "Scroll speed", 20, 5, 60, 5, "px"));

	/** How far the tall tooltip is scrolled down, and the most it can be. */
	private double offset;
	private int range;
	private long drawnAt;
	private boolean seen;
	/** What the offset belongs to: the item under the mouse, or outside containers the tooltip's size. */
	private Object owner;
	private Object ownerItem;

	public ScrollableTooltipsModule() {
		super("scrollable_tooltips", "Scrollable Tooltips",
			"Scroll to read a tooltip that is taller than your screen. Where the wheel already does something, like the creative list or a bundle, hold Ctrl.",
			Category.INVENTORY, false);
	}

	/** Where a tooltip goes, given where Minecraft wants it. Called for every tooltip drawn while this is on. */
	public Vector2ic place(Vector2ic vanilla, int screenHeight, int width, int height) {
		if (height + MARGIN * 2 <= screenHeight) {
			seen = false;
			owner = ownerItem = null;
			return vanilla;
		}
		long now = System.nanoTime();
		Object slot = null;
		Object item = null;
		if (Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen) {
			Slot hovered = ((HoveredSlot) screen).stellar$hovered();
			if (hovered != null) {
				// by number: holding the slot itself would keep the world it belongs to in memory
				slot = (long) screen.getMenu().containerId << 32 | hovered.index;
				item = hovered.getItem().getItem();
			}
		}
		if (slot == null) slot = (long) width << 32 | height;
		if (!shown(now) || !slot.equals(owner) || item != ownerItem) offset = 0;
		owner = slot;
		ownerItem = item;
		seen = true;
		drawnAt = now;
		range = height + MARGIN * 2 - screenHeight;
		offset = Math.min(offset, range); // the text or the window can change under it
		return new Vector2i(vanilla.x(), MARGIN - (int) Math.round(offset));
	}

	private boolean shown(long now) {
		return seen && now - drawnAt < GONE_NANOS;
	}

	/** Whether a tooltip too tall for the screen is showing. */
	public boolean showing() {
		if (!enabled || !seen) return false;
		if (shown(System.nanoTime())) return true;
		seen = false;
		owner = ownerItem = null;
		return false;
	}

	/** Moves the tall tooltip; wheel is Minecraft's scroll amount (up is positive). */
	public void scroll(double wheel) {
		offset = Math.max(0, Math.min(range, offset - wheel * speed.get()));
	}

	/** The slot under the mouse, answered by every container screen (AbstractContainerScreenMixin). */
	public interface HoveredSlot {
		Slot stellar$hovered();
	}
}
