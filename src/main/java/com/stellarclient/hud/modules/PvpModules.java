package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.IconText;
import com.stellarclient.hud.Remembered;
import com.stellarclient.hud.SimpleText;
import com.stellarclient.hud.Stats;
import com.stellarclient.module.Category;
import com.stellarclient.pvp.CombatTracker;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Combat readouts and item counters. All start disabled. */
public final class PvpModules {
	private PvpModules() {
	}

	/** Left column, below the default HUD, one row each. */
	private static int row(int i) {
		return 160 + i * 17;
	}

	/** Item counters sit in a column on the right, above the armor panel. */
	private static int itemRow(int i) {
		return 200 + i * 22;
	}

	public static List<HudModule> create() {
		Remembered.Decimal reach = new Remembered.Decimal(2);
		return List.of(
			new SimpleText("combo", "Combo Counter", "Hits landed in a row without getting hit.", Category.PVP, 4, row(0), false,
				mc -> Integer.toString(CombatTracker.combo()), mc -> "Combo", mc -> CombatTracker.combo() > 0),
			new SimpleText("reach", "Reach Display", "Distance of your last landed hit.", Category.PVP, 4, row(1), false,
				mc -> reach.of(CombatTracker.lastReach(4000)), mc -> "blocks", mc -> CombatTracker.lastReach(4000) >= 0),
			new SimpleText("kill_streak", "Kill Streak", "Kills since your last death.", Category.PVP, 4, row(2), false,
				mc -> Integer.toString(CombatTracker.killStreak()), mc -> "Streak", mc -> CombatTracker.killStreak() > 0),
			new SimpleText("fight_timer", "Fight Timer", "How long the current fight has lasted.", Category.PVP, 4, row(3), false,
				mc -> Stats.duration(CombatTracker.fightMillis()), mc -> CombatTracker.inFight() ? "Fight" : "Last fight",
				mc -> CombatTracker.fightMillis() > 0),
			new SimpleText("totem_pops", "Totem Pop Counter", "Totems popped by you and your current target.", Category.PVP, 4, row(4), false,
				PvpModules::pops, mc -> "Pops", mc -> CombatTracker.totemPops(mc.player) > 0 || CombatTracker.totemPops(CombatTracker.recentTarget()) > 0),
			new AttackCooldownModule(4, row(5)),
			new CooldownsModule(4, row(6) + 4),
			new LowHealthModule(),
			new DurabilityWarningModule(),
			counter("totem_counter", "Totem Counter", "Totems of undying in your inventory.", 0, Items.TOTEM_OF_UNDYING,
				s -> s.is(Items.TOTEM_OF_UNDYING)),
			counter("pearl_counter", "Pearl Counter", "Ender pearls in your inventory.", 1, Items.ENDER_PEARL,
				s -> s.is(Items.ENDER_PEARL)),
			counter("arrow_counter", "Arrow Counter", "Arrows of every kind in your inventory.", 2, Items.ARROW,
				s -> s.is(Items.ARROW) || s.is(Items.SPECTRAL_ARROW) || s.is(Items.TIPPED_ARROW)),
			counter("gapple_counter", "Golden Apple Counter", "Golden and enchanted golden apples.", 3, Items.GOLDEN_APPLE,
				s -> s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE)),
			counter("potion_counter", "Potion Inventory", "Splash and lingering potions you're carrying.", 4, Items.SPLASH_POTION,
				s -> s.is(Items.SPLASH_POTION) || s.is(Items.LINGERING_POTION)),
			new IconText("elytra", "Elytra Durability", "Durability left on the elytra you're wearing.", Category.HUD, 4, itemRow(5), true,
				mc -> mc.player.getItemBySlot(EquipmentSlot.CHEST),
				mc -> {
					ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
					if (!chest.is(Items.ELYTRA) || !chest.isDamageableItem()) return null;
					return Math.round(100f * (chest.getMaxDamage() - chest.getDamageValue()) / chest.getMaxDamage()) + "%";
				}),
			new IconText("item_counter", "Item Counter", "How many of the item in your hand you're carrying in total.", Category.HUD, 4, itemRow(6), true,
				mc -> mc.player.getMainHandItem(),
				mc -> {
					ItemStack held = mc.player.getMainHandItem();
					if (held.isEmpty() || held.isDamageableItem()) return null;
					// Same components too, so a Healing II splash counts only Healing II splashes.
					return "x" + count(mc.player.getInventory(), s -> ItemStack.isSameItemSameComponents(s, held));
				}),
			new IconText("held_item", "Held Item", "The name of the item in your hand, with durability when it has any.", Category.HUD, 4, itemRow(7), true,
				mc -> mc.player.getMainHandItem(),
				mc -> {
					ItemStack held = mc.player.getMainHandItem();
					if (held.isEmpty()) return null;
					String name = held.getHoverName().getString();
					if (!held.isDamageableItem()) return name;
					return name + " " + Math.round(100f * (held.getMaxDamage() - held.getDamageValue()) / held.getMaxDamage()) + "%";
				})
		);
	}

	private static String pops(Minecraft mc) {
		LivingEntity target = CombatTracker.recentTarget();
		String you = "You " + CombatTracker.totemPops(mc.player);
		return target == null ? you : you + " · " + target.getName().getString() + " " + CombatTracker.totemPops(target);
	}

	private static IconText counter(String id, String name, String description, int i, net.minecraft.world.item.Item icon, Predicate<ItemStack> match) {
		ItemStack[] iconStack = new ItemStack[1]; // created on first draw, once items are registered
		return new IconText(id, name, description, Category.PVP, 4, itemRow(i), true, mc -> {
			if (iconStack[0] == null) iconStack[0] = new ItemStack(icon);
			return iconStack[0];
		}, mc -> {
			int n = count(mc.player.getInventory(), match);
			return n == 0 ? null : "x" + n;
		});
	}

	static int count(Inventory inventory, Predicate<ItemStack> match) {
		int n = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty() && match.test(s)) n += s.getCount();
		}
		return n;
	}
}
