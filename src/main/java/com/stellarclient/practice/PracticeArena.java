package com.stellarclient.practice;

import java.util.ArrayList;
import java.util.List;

/** Themed arenas, built with fill commands around the practice world's spawn. */
public enum PracticeArena {
	PLATFORM("Platform", "smooth_stone", "polished_andesite", "sea_lantern", "noon"),
	DESERT("Desert", "sandstone", "cut_red_sandstone", "glowstone", "noon"),
	FOREST("Forest", "moss_block", "mossy_cobblestone", "shroomlight", "noon"),
	SNOW("Snow", "snow_block", "packed_ice", "sea_lantern", "noon"),
	NETHER("Nether", "netherrack", "polished_blackstone_bricks", "shroomlight", "midnight"),
	END("End", "end_stone_bricks", "purpur_block", "end_rod", "midnight");

	/** Half-size of the fighting floor. */
	public static final int RADIUS = 14;
	/** The flat world's surface: players stand at Y + 1. */
	public static final int Y = -61;

	public final String displayName;
	final String floor;
	final String border;
	final String light;
	final String time;

	PracticeArena(String displayName, String floor, String border, String light, String time) {
		this.displayName = displayName;
		this.floor = floor;
		this.border = border;
		this.light = light;
		this.time = time;
	}

	public static PracticeArena byName(String name) {
		for (PracticeArena a : values()) if (a.displayName.equals(name)) return a;
		return PLATFORM;
	}

	/** Commands that clear the space and lay the floor: run before every round. */
	List<String> resetCommands() {
		int r = RADIUS, y = Y;
		List<String> c = new ArrayList<>();
		c.add(fill(-r - 1, y + 1, -r - 1, r + 1, y + 12, r + 1, "air"));
		c.add(fill(-r, y, -r, r, y, r, floor));
		return c;
	}

	/** Commands that build the whole arena: border, invisible walls and themed decorations. */
	List<String> buildCommands() {
		int r = RADIUS, y = Y, o = r + 1;
		List<String> c = new ArrayList<>();
		c.add(fill(-r - 8, y + 1, -r - 8, r + 8, y + 16, r + 8, "air"));
		c.add(fill(-r - 8, y - 2, -r - 8, r + 8, y, r + 8, groundFor()));
		c.addAll(resetCommands());
		c.add(fill(-o, y, -o, o, y, -o, border));
		c.add(fill(-o, y, o, o, y, o, border));
		c.add(fill(-o, y, -o, -o, y, o, border));
		c.add(fill(o, y, -o, o, y, o, border));
		// Barrier walls keep the fight inside without hiding the view.
		c.add(fill(-o, y + 1, -o, o, y + 12, -o, "barrier"));
		c.add(fill(-o, y + 1, o, o, y + 12, o, "barrier"));
		c.add(fill(-o, y + 1, -o, -o, y + 12, o, "barrier"));
		c.add(fill(o, y + 1, -o, o, y + 12, o, "barrier"));
		int p = o + 2;
		for (int[] corner : new int[][] {{-p, -p}, {p, -p}, {-p, p}, {p, p}}) {
			int x = corner[0], z = corner[1];
			c.addAll(decoration(x, z));
		}
		for (int i = -r + 4; i <= r - 4; i += 8) {
			c.add("setblock " + i + " " + y + " " + (-o) + " " + light);
			c.add("setblock " + i + " " + y + " " + o + " " + light);
			c.add("setblock " + (-o) + " " + y + " " + i + " " + light);
			c.add("setblock " + o + " " + y + " " + i + " " + light);
		}
		c.add("time set " + time);
		return c;
	}

	private String groundFor() {
		return switch (this) {
			case DESERT -> "sand";
			case FOREST -> "grass_block";
			case SNOW -> "snow_block";
			case NETHER -> "netherrack";
			case END -> "end_stone";
			default -> "grass_block";
		};
	}

	private List<String> decoration(int x, int z) {
		int y = Y + 1;
		return switch (this) {
			case DESERT -> List.of(fill(x, y, z, x, y + 2, z, "cactus"), fill(x - 1, y, z - 1, x - 1, y + 3, z - 1, "sandstone_wall"));
			case FOREST -> List.of("place feature minecraft:fancy_oak " + x + " " + y + " " + z);
			case SNOW -> List.of("place feature minecraft:spruce " + x + " " + y + " " + z);
			case NETHER -> List.of(fill(x, y, z, x, y + 4, z, "crimson_hyphae"), fill(x - 1, y + 5, z - 1, x + 1, y + 6, z + 1, "nether_wart_block"),
				"setblock " + x + " " + (y + 4) + " " + (z + 1) + " shroomlight");
			case END -> List.of(fill(x, y, z, x, y + 6, z, "obsidian"), "setblock " + x + " " + (y + 7) + " " + z + " end_rod");
			default -> List.of(fill(x, y, z, x, y + 3, z, "polished_andesite"), "setblock " + x + " " + (y + 4) + " " + z + " sea_lantern");
		};
	}

	private static String fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		return "fill " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2 + " " + block;
	}
}
