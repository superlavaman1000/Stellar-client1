package com.stellarclient.qol;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Item Pickups: a short list of what you just picked up, with how many. Works from what is in your inventory, so it
 * needs nothing from the server: things that turn up while no screen is open were picked up (or given to you).
 */
public class ItemPickupsModule extends HudModule {
	public final NumberSetting seconds = add(new NumberSetting("seconds", "Stays for", 4, 1, 15, 1, " s"));
	public final NumberSetting lines = add(new NumberSetting("lines", "Most at once", 5, 1, 10, 1, ""));
	public final BooleanSetting total = add(new BooleanSetting("total", "How many you now have", true));

	private static final int ROW = 18;
	/** More different things than this in one tick is a kit or a restored inventory, not picking up. */
	private static final int KIT = 6;

	private static final class Pickup {
		final String name;
		ItemStack icon;
		int count, have;
		long at;

		Pickup(String name) {
			this.name = name;
		}
	}

	private final List<Pickup> shown = new ArrayList<>();
	private Map<String, Integer> before;
	private LocalPlayer owner;

	public ItemPickupsModule() {
		super("item_pickups", "Item Pickups", "Lists the items you just picked up and how many.", Category.INVENTORY, false, 4, 60, true, true);
	}

	@Override
	protected void onDisable() {
		shown.clear();
		before = null;
	}

	@Override
	public void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		shown.removeIf(p -> now - p.at > seconds.get() * 1000);
		// moving things about in a chest or crafting isn't picking up; after a respawn the count starts afresh
		if (!enabled || mc.player == null || mc.gui.screen() != null || mc.player.getAbilities().instabuild || !mc.player.isAlive() || mc.player != owner) {
			before = null;
			owner = mc.player;
			if (mc.player == null) shown.clear();
			return;
		}
		Map<String, Integer> have = new HashMap<>();
		Map<String, ItemStack> icons = new HashMap<>();
		Inventory inventory = mc.player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (s.isEmpty()) continue;
			String name = s.getHoverName().getString();
			have.merge(name, s.getCount(), Integer::sum);
			icons.putIfAbsent(name, s);
		}
		if (before != null) {
			List<String> more = new ArrayList<>();
			for (Map.Entry<String, Integer> e : have.entrySet()) if (e.getValue() > before.getOrDefault(e.getKey(), 0)) more.add(e.getKey());
			if (more.size() <= KIT) for (String name : more) add(name, icons.get(name), have.get(name) - before.getOrDefault(name, 0), have.get(name), now);
		}
		before = have;
	}

	private void add(String name, ItemStack icon, int count, int have, long now) {
		Pickup p = null;
		for (Pickup old : shown) if (old.name.equals(name)) p = old;
		if (p == null) shown.add(p = new Pickup(name));
		p.icon = icon.copyWithCount(1);
		p.count += count;
		p.have = have;
		p.at = now;
	}

	/** What is listed, e.g. "+3 Dirt". (For tests.) */
	public List<String> textForTest() {
		return shown.stream().map(p -> "+" + p.count + " " + p.name).toList();
	}

	/** The newest pickups, oldest of them first. */
	private List<Pickup> visible() {
		return shown.subList(Math.max(0, shown.size() - lines.get().intValue()), shown.size());
	}

	private String text(Pickup p) {
		return "+" + p.count + " " + p.name;
	}

	private String have(Pickup p) {
		return total.get() && p.have > p.count ? "(" + p.have + ")" : "";
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !shown.isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		int w = 40;
		for (Pickup p : visible()) {
			String have = have(p);
			w = Math.max(w, HudText.width(mc.font, text(p)) + (have.isEmpty() ? 0 : HudText.width(mc.font, have) + 4));
		}
		return w + 28;
	}

	@Override
	public int height(Minecraft mc) {
		return Math.max(1, visible().size()) * ROW + 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		long now = System.currentTimeMillis();
		int y = top + 1;
		for (Pickup p : visible()) {
			g.item(p.icon, left + 3, y + 1);
			// the last half second fades out
			float left01 = Math.min(1, (float) (seconds.get() * 1000 - (now - p.at)) / 500f);
			int alpha = Math.max(8, Math.round(255 * Math.max(0, left01)));
			HudText.draw(g, mc.font, text(p), left + 23, y + 5, Theme.withAlpha(text(), alpha), true);
			String have = have(p);
			if (!have.isEmpty()) HudText.draw(g, mc.font, have, left + 27 + HudText.width(mc.font, text(p)), y + 5, Theme.withAlpha(Theme.TEXT_DIM, alpha), true);
			y += ROW;
		}
	}
}
