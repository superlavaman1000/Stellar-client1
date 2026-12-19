package com.stellarclient.practice.dojo;

import com.stellarclient.practice.hub.HubItems;
import com.stellarclient.practice.hub.HubVersions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

/**
 * The Orbit Hall built for an older Minecraft (HubBuilder's post step). Items that version lacks were already
 * left out of the chests; this decides what that means for the hall's stations:
 *  - A kit whose hotbar lost the thing it is named after (Spear Mace without its spear, below 1.21.11) is not
 *    left half-empty: its chest is emptied and its sign says "Needs 1.21.11+". Equipping or listing it says so.
 *  - A kit that only lost an extra (TNT PvP's spear) keeps everything else; the slot stays empty.
 *  - A supply chest left with nothing in it (Spears) gets the same "Needs" sign.
 * Each such station is one report line "kit 26 Spear Mace needs 1.21.11" in hub_version.txt.
 */
public final class OrbitHubFilter {
	private OrbitHubFilter() {
	}

	private record Spot(BlockPos pos, int slot, boolean top) {
	}

	public static List<String> apply(ServerLevel w, List<HubItems.Removed> removed) {
		Map<BlockPos, List<Object[]>> byChest = new HashMap<>();
		synchronized (removed) {
			for (var r : removed) {
				String[] f = r.where().split(" ");
				if (f.length < 4) continue;
				try {
					BlockPos pos = new BlockPos(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]));
					int slot = Integer.parseInt(f[3]);
					byChest.computeIfAbsent(pos, k -> new ArrayList<>()).add(new Object[] {new Spot(pos, slot, f.length == 4), r});
				} catch (NumberFormatException e) {
					// not a chest slot
				}
			}
		}
		List<String> out = new ArrayList<>();
		if (byChest.isEmpty()) return out;
		OrbitGallery g = OrbitGallery.HALL;
		for (int i = -5; i <= 32; i++) {
			if (i == 0) continue;
			var b = g.kit(i);
			String name = OrbitGallery.kitName(i), need = null;
			for (Object[] e : byChest.getOrDefault(b.first(), List.of())) {
				Spot s = (Spot) e[0];
				var r = (HubItems.Removed) e[1];
				if (!s.top() || s.slot() > 8 || r.what().contains(" ")) continue;
				if (words(name).contains(kind(r.what()))) need = newer(need, r.since());
			}
			if (need == null) continue;
			for (BlockPos pos : List.of(b.first(), b.second())) if (w.getBlockEntity(pos) instanceof Container c) c.clearContent();
			line(w, b.first().above(), 2, "Needs " + need + "+");
			out.add((i < 0 ? "custom " + -i : "kit " + i) + " " + name + " needs " + need);
		}
		for (int i = 0; i < g.supplyCount(); i++) {
			var b = g.stock(i);
			String need = null;
			boolean touched = false;
			for (BlockPos pos : List.of(b.first(), b.second())) {
				for (Object[] e : byChest.getOrDefault(pos, List.of())) {
					touched = true;
					need = newer(need, ((HubItems.Removed) e[1]).since());
				}
			}
			if (!touched || need == null) continue;
			boolean empty = true;
			for (BlockPos pos : List.of(b.first(), b.second())) if (w.getBlockEntity(pos) instanceof Container c && !c.isEmpty()) empty = false;
			if (!empty) continue;
			line(w, b.first().above(), 3, "Needs " + need + "+");
			out.add("supply " + (i + 1) + " " + OrbitGallery.stockName(i) + " needs " + need);
		}
		return out;
	}

	/** The Orbit Hall's two chests of kit n (1 to 32) or supply n (1 to 24); their sign is above the first. For the game test. */
	public static List<BlockPos> station(boolean kit, int n) {
		var b = kit ? OrbitGallery.HALL.kit(n) : OrbitGallery.HALL.stock(n - 1);
		return List.of(b.first(), b.second());
	}

	/** "minecraft:netherite_spear" is a "spear". */
	static String kind(String id) {
		String bare = id.substring(id.indexOf(':') + 1);
		return bare.substring(bare.lastIndexOf('_') + 1);
	}

	static List<String> words(String name) {
		List<String> out = new ArrayList<>();
		for (String word : name.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
			out.add(word);
			if (word.endsWith("s")) out.add(word.substring(0, word.length() - 1));
		}
		return out;
	}

	private static String newer(String a, String b) {
		if (b == null) return a;
		return a == null || HubVersions.compare(b, a) > 0 ? b : a;
	}

	private static void line(ServerLevel w, BlockPos pos, int line, String text) {
		if (!(w.getBlockEntity(pos) instanceof SignBlockEntity s)) return;
		SignText t = s.getText(SignTextSlot.FRONT);
		//? if >=26.3 {
		List<Component> lines = new ArrayList<>(t.getMessages(false));
		//?} else
		/*List<Component> lines = new ArrayList<>(java.util.Arrays.asList(t.getMessages(false)));*/
		lines.set(line, Component.literal(text));
		//? if >=26.3 {
		s.setText(new SignText(lines, lines, t.getColor(), t.hasGlowingText()), SignTextSlot.FRONT);
		//?} else
		/*s.setText(new SignText(lines.toArray(new Component[0]), lines.toArray(new Component[0]), t.getColor(), t.hasGlowingText()), SignTextSlot.FRONT);*/
		s.setChanged();
		w.sendBlockUpdated(pos, w.getBlockState(pos), w.getBlockState(pos), 3);
	}

	/** The world's "kit 26 Spear Mace needs 1.21.11" lines, as kit number (custom kits negative) to version. */
	static Map<Integer, String> needs(Path dir) {
		Map<Integer, String> out = new HashMap<>();
		try {
			Path f = dir.resolve(com.stellarclient.practice.hub.HubBuilder.REPORT);
			if (!Files.isRegularFile(f)) return out;
			for (String l : Files.readAllLines(f)) {
				String[] p = l.split(" ");
				if (p.length < 4 || !p[p.length - 2].equals("needs")) continue;
				if (p[0].equals("kit")) out.put(Integer.parseInt(p[1]), p[p.length - 1]);
				else if (p[0].equals("custom")) out.put(-Integer.parseInt(p[1]), p[p.length - 1]);
			}
		} catch (IOException | RuntimeException e) {
			// no report: every kit is there
		}
		return out;
	}
}
