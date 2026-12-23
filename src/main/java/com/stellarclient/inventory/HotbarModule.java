package com.stellarclient.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ActionSetting;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.setting.StringListSetting;
import com.stellarclient.social.Notifications;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * How the scroll wheel moves along the hotbar, and locked slots. A locked slot only makes this client refuse your own
 * drop, shift-click and swap on it: nothing is ever moved or selected for you, and picking the item up still works.
 *
 * Slots are remembered by their place in the player's inventory (0-8 hotbar, 9-35 the rows above, 36-39 armour,
 * 40 off hand), which is the same whichever container is open.
 */
public class HotbarModule extends Module {
	private static final int SLOTS = 41;
	private static final int OFFHAND = 40;
	private static final long NOTICE_MS = 1500;
	private static final int YELLOW = 0xFFFACC15;

	public final ModeSetting scroll = add("Scroll wheel", new ModeSetting("scroll", "Scrolling through the hotbar", "Normal", "Normal", "Reversed", "Off"),
		"Off: the wheel no longer changes your slot. Scrolling while zoomed still zooms.");
	public final BooleanSetting stopAtEnds = add("Scroll wheel", new BooleanSetting("stop_at_ends", "Stop at the first and last slot", false),
		"Scrolling past slot 9 no longer jumps to slot 1, or back.");
	public final BooleanSetting locks = add("Locked slots", new BooleanSetting("locks", "Locked slots", true),
		"Refuses to drop, shift-click or swap the item in a slot you locked. You can still pick it up with a normal click.");
	public final BooleanSetting lockPickup = add("Locked slots", new BooleanSetting("lock_pickup", "Refuse picking it up too", false));
	public final BooleanSetting lockNotice = add("Locked slots", new BooleanSetting("lock_notice", "Say so when a locked slot refuses", true));
	/** The locked slots' numbers; set with the key, so the settings page has no row for it. */
	public final StringListSetting lockedSlots = add(new StringListSetting("locked_slots", "Locked slots", List.of()));

	private final ActionSetting unlockAll = new ActionSetting("unlock_all", "Your locks", this::unlockLabel, this::unlockAll);
	/** Unbound until you pick a key. */
	private final KeyMapping lockKey = KeyMappingHelper.registerKeyMapping(Keybinds.controls("key.stellar.lock_slot", InputConstants.UNKNOWN.getValue()));

	/** The same as lockedSlots, as switches; rebuilt whenever that changes. */
	private boolean[] locked = new boolean[SLOTS];
	private boolean anyLocked;
	private long noticeAt;

	public HotbarModule() {
		super("hotbar", "Hotbar", "", Category.INVENTORY, false);
		stopAtEnds.setUsable(() -> !scroll.is("Off"));
		lockPickup.setUsable(locks::get);
		lockNotice.setUsable(locks::get);
		unlockAll.setSection("Locked slots");
		lockedSlots.onChange(this::readLocks);
	}

	@Override
	public String description() {
		String key = boundKey(lockKey);
		return "Turn the scroll wheel off or around, and lock slots so their items can't be dropped, shift-clicked or swapped by accident. "
			+ (key == null ? "Pick a key for \"Lock or unlock slot\" in Controls first." : "Press " + key + " over a slot to lock it.");
	}

	@Override
	public List<Setting<?>> pageSettings() {
		List<Setting<?>> out = new ArrayList<>(settings());
		out.add(unlockAll);
		return out;
	}

	@Override
	public void tick(Minecraft mc) {
		// The key works over a slot, in a screen; presses in the world mean nothing and must not pile up.
		while (lockKey.consumeClick()) {
		}
	}

	// ---------------------------------------------------------------- scrolling

	/** The wheel's hotbar step after this module's options: 0 keeps the slot. Only the sign matters to the game. */
	public double wheel(double wheel, int selected, int size) {
		if (!enabled) return wheel;
		if (scroll.is("Off")) return 0;
		double w = scroll.is("Reversed") ? -wheel : wheel;
		int next = selected - (int) Math.signum(w);
		return stopAtEnds.get() && (next < 0 || next >= size) ? 0 : w;
	}

	// ---------------------------------------------------------------- locked slots

	private void readLocks() {
		boolean[] read = new boolean[SLOTS];
		anyLocked = false;
		for (String s : lockedSlots.get()) {
			try {
				int slot = Integer.parseInt(s.trim());
				if (slot < 0 || slot >= SLOTS) continue;
				read[slot] = true;
				anyLocked = true;
			} catch (NumberFormatException e) {
				// a hand-edited config: skip it
			}
		}
		locked = read;
	}

	private String unlockLabel() {
		int n = 0;
		for (boolean b : locked) if (b) n++;
		return n == 0 ? "None locked" : "Unlock all (" + n + ")";
	}

	private void unlockAll() {
		lockedSlots.set(List.of());
		StellarConfig.save();
	}

	private boolean guarding() {
		return enabled && locks.get() && anyLocked;
	}

	/** Whether this place in the player's inventory is locked right now. */
	public boolean locked(int inventorySlot) {
		return guarding() && inventorySlot >= 0 && inventorySlot < SLOTS && locked[inventorySlot];
	}

	/** A slot's place in the player's inventory, or -1 when it isn't one of the player's (a chest's, a result...). */
	private static int inventorySlot(Screen screen, Slot slot) {
		Minecraft mc = Minecraft.getInstance();
		if (slot == null || mc.player == null) return -1;
		Inventory inventory = mc.player.getInventory();
		if (slot.container != inventory) return -1;
		int index = slot.getContainerSlot();
		if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
			// The creative screen's Inventory tab wraps the survival inventory's slots: this is a number in that menu.
			List<Slot> own = mc.player.inventoryMenu.slots;
			if (index < 0 || index >= own.size() || own.get(index).container != inventory) return -1;
			index = own.get(index).getContainerSlot();
		}
		return index >= 0 && index < SLOTS ? index : -1;
	}

	/** Whether this slot of a container screen is locked. */
	public boolean locks(Screen screen, Slot slot) {
		return guarding() && locked(inventorySlot(screen, slot));
	}

	/** The lock key, pressed over a slot. True when it was used. */
	public boolean toggleLock(Screen screen, Slot hovered) {
		if (!enabled || !locks.get()) return false;
		int slot = inventorySlot(screen, hovered);
		if (slot < 0) return false;
		List<String> now = new ArrayList<>(lockedSlots.get());
		String id = Integer.toString(slot);
		if (!now.removeIf(s -> s.trim().equals(id))) now.add(id);
		lockedSlots.set(now);
		StellarConfig.save();
		return true;
	}

	/** The key that locks the slot under the mouse. */
	public KeyMapping key() {
		return lockKey;
	}

	/** Whether a click or key on a slot must be refused, because it would throw, send off or swap a locked item. */
	public boolean refuses(Screen screen, AbstractContainerMenu menu, Slot slot, int button, ContainerInput input) {
		if (!guarding()) return false;
		boolean refuse = refusesInput(screen, menu, slot, button, input);
		if (refuse) notice();
		return refuse;
	}

	private boolean refusesInput(Screen screen, AbstractContainerMenu menu, Slot slot, int button, ContainerInput input) {
		boolean here = locked(inventorySlot(screen, slot));
		// The number keys and the off-hand key swap with another slot, wherever the mouse is.
		if (input == ContainerInput.SWAP) return here || locked(button);
		if (input == ContainerInput.THROW) return here && slot.hasItem();
		if (input == ContainerInput.QUICK_MOVE) return here && slot.hasItem() || clearsInventory(screen, slot);
		ItemStack carried = menu.getCarried();
		if (input == ContainerInput.PICKUP) {
			if (!here || !slot.hasItem()) return false;
			// With another item in hand a click swaps the two; the same item is only added.
			return carried.isEmpty() ? lockPickup.get() : !ItemStack.isSameItemSameComponents(carried, slot.getItem());
		}
		if (input == ContainerInput.PICKUP_ALL && !carried.isEmpty()) {
			// A double-click gathers from every slot with the item, locked ones too.
			for (Slot other : menu.slots) {
				if (ItemStack.isSameItemSameComponents(carried, other.getItem()) && locked(inventorySlot(screen, other))) return true;
			}
		}
		return false;
	}

	/** Shift-clicking the creative Inventory tab's bin empties the whole inventory: not while a locked slot holds something. */
	private boolean clearsInventory(Screen screen, Slot slot) {
		Minecraft mc = Minecraft.getInstance();
		if (slot == null || mc.player == null || !(screen instanceof CreativeModeInventoryScreen creative) || !creative.isInventoryOpen()) return false;
		Inventory inventory = mc.player.getInventory();
		if (slot.container == inventory) return false;
		for (int i = 0; i < SLOTS; i++) if (locked[i] && !inventory.getItem(i).isEmpty()) return true;
		return false;
	}

	/** The drop key in the world. */
	public boolean refusesDrop(LocalPlayer player) {
		if (!guarding()) return false;
		int selected = player.getInventory().getSelectedSlot();
		if (!locked(selected) || player.getInventory().getItem(selected).isEmpty()) return false;
		notice();
		return true;
	}

	/** The swap-hands key in the world. */
	public boolean refusesHandSwap(LocalPlayer player) {
		if (!guarding()) return false;
		int selected = player.getInventory().getSelectedSlot();
		if (!locked(selected) && !locked(OFFHAND)) return false;
		notice();
		return true;
	}

	private void notice() {
		long now = System.currentTimeMillis();
		if (!lockNotice.get() || now - noticeAt < NOTICE_MS) return;
		noticeAt = now;
		Notifications.toast("Locked slot", "That slot is locked, so its item stays put.", YELLOW);
	}

	// ---------------------------------------------------------------- the lock mark

	/** A small lock in the corner of each locked slot; g is moved to the panel's corner. */
	public void drawLocks(GuiGraphicsExtractor g, Screen screen, AbstractContainerMenu menu) {
		if (!guarding()) return;
		//? if <1.21.2
		/*g.nextStratum(); // items are drawn above plain rectangles there*/
		for (Slot slot : menu.slots) {
			if (!slot.isActive() || !locked(inventorySlot(screen, slot))) continue;
			int x = slot.x;
			int y = slot.y;
			fill(g, x - 1, y - 1, x + 6, y + 7, 0xA0101018);
			fill(g, x + 1, y, x + 4, y + 1, 0xFFE5E7EB);
			fill(g, x + 1, y + 1, x + 2, y + 3, 0xFFE5E7EB);
			fill(g, x + 3, y + 1, x + 4, y + 3, 0xFFE5E7EB);
			fill(g, x, y + 3, x + 5, y + 6, YELLOW);
		}
	}

	private static void fill(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
		//? if >=1.21.2 && <1.21.6 {
		/*g.fill(x1, y1, x2, y2, 300, color); // above the items, which sit at a height of their own
		*///?} else
		g.fill(x1, y1, x2, y2, color);
	}
}
