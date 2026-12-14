package com.stellarclient.practice;

import java.util.List;

/** What you and the bot fight with. Items are written as command item strings. */
public enum PracticeKit {
	SWORD("Sword", "Diamond armor and a diamond sword. Pure aim and spacing.",
		armor("diamond", 2), List.of("diamond_sword[enchantments={sharpness:2},unbreakable={}]"), "", "diamond_sword[enchantments={sharpness:2}]", ""),
	AXE("Axe", "Axe, sword and shield. Break their shield, then punish.",
		armor("diamond", 2), List.of("diamond_axe[enchantments={sharpness:1},unbreakable={}]", "diamond_sword[unbreakable={}]"),
		"shield[unbreakable={}]", "diamond_axe[enchantments={sharpness:1}]", "shield"),
	MACE("Mace", "Netherite armor, a mace and wind charges. Win from above.",
		armor("netherite", 4), List.of("mace[enchantments={density:3},unbreakable={}]", "netherite_sword[enchantments={sharpness:5},unbreakable={}]", "wind_charge 32"),
		"", "netherite_sword[enchantments={sharpness:5}]", ""),
	UHC("UHC", "Diamond gear, a bow and golden apples. No natural regeneration in real UHC.",
		armor("diamond", 2), List.of("diamond_sword[enchantments={sharpness:3},unbreakable={}]", "bow[enchantments={power:1},unbreakable={}]",
			"golden_apple 6", "arrow 32"), "", "diamond_sword[enchantments={sharpness:3}]", ""),
	NETHERITE("Netherite", "Max netherite, totems and golden apples. Long fights.",
		armor("netherite", 4), List.of("netherite_sword[enchantments={sharpness:5},unbreakable={}]", "netherite_axe[enchantments={sharpness:5},unbreakable={}]",
			"golden_apple 16", "totem_of_undying 2"), "totem_of_undying", "netherite_sword[enchantments={sharpness:5}]", "totem_of_undying"),
	TOTEM("Totem", "The bot hits hard. Keep a totem in your offhand and refill it fast.",
		armor("diamond", 0), List.of("netherite_sword[unbreakable={}]", "totem_of_undying 32"), "totem_of_undying",
		"netherite_axe[enchantments={sharpness:5}]", "");

	public final String displayName;
	public final String description;
	final List<String> armor;
	final List<String> items;
	final String offhand;
	final String botWeapon;
	final String botOffhand;

	PracticeKit(String displayName, String description, List<String> armor, List<String> items, String offhand, String botWeapon, String botOffhand) {
		this.displayName = displayName;
		this.description = description;
		this.armor = armor;
		this.items = items;
		this.offhand = offhand;
		this.botWeapon = botWeapon;
		this.botOffhand = botOffhand;
	}

	public boolean botUsesShield() {
		return botOffhand.startsWith("shield");
	}

	/** Helmet, chestplate, leggings, boots of one material with Protection. */
	private static List<String> armor(String material, int protection) {
		String ench = protection > 0 ? "enchantments={protection:" + protection + "}," : "";
		return List.of(material + "_helmet[" + ench + "unbreakable={}]", material + "_chestplate[" + ench + "unbreakable={}]",
			material + "_leggings[" + ench + "unbreakable={}]", material + "_boots[" + ench + "unbreakable={}]");
	}

	public static PracticeKit byName(String name) {
		for (PracticeKit k : values()) if (k.displayName.equals(name)) return k;
		return SWORD;
	}
}
