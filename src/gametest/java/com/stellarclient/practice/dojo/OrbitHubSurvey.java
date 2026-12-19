package com.stellarclient.practice.dojo;

//? if >=1.21.2 {
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Dev tooling for the Orbit hub rebuild (game test only, not shipped): lists every kit and supply chest's
 * contents slot by slot, and draws text maps of the land around the hub.
 */
public final class OrbitHubSurvey {
	private OrbitHubSurvey() {
	}

	/** Every chest identity in Appendix A order: kits 1-32, custom C1-C5, supplies S01-S15. */
	public static List<String> ids() {
		List<String> out = new ArrayList<>();
		for (int i = 1; i <= 32; i++) out.add("kit " + i);
		for (int i = 1; i <= 5; i++) out.add("custom " + i);
		for (int i = 0; i < 15; i++) out.add("supply " + (i + 1));
		return out;
	}

	static Workshop.Station station(OrbitGallery g, String id) {
		String[] f = id.split(" ");
		int n = Integer.parseInt(f[1]);
		return switch (f[0]) {
			case "kit" -> g.kit(n);
			case "custom" -> g.kit(-n);
			default -> g.stock(n - 1);
		};
	}

	/** One line per chest: "id | pos | slot0 ; slot1 ; ..." with each slot's full item data (both halves, 54 slots). */
	public static List<String> chests(MinecraftServer server, boolean legacy) {
		ServerLevel w = server.overworld();
		OrbitGallery g = legacy ? OrbitGallery.LEGACY : OrbitGallery.HALL;
		var ops = w.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		List<String> out = new ArrayList<>();
		for (String id : ids()) {
			var s = station(g, id);
			StringBuilder line = new StringBuilder(id).append(" | ");
			for (BlockPos pos : List.of(s.first(), s.second())) {
				w.getChunk(pos);
				line.append(pos.toShortString()).append(' ').append(w.getBlockState(pos)).append(" | ");
			}
			for (BlockPos pos : List.of(s.first(), s.second())) {
				if (!(w.getBlockEntity(pos) instanceof ChestBlockEntity c)) {
					line.append("NO CHEST ; ");
					continue;
				}
				for (int j = 0; j < 27; j++) {
					ItemStack item = c.getItem(j);
					line.append(item.isEmpty() ? "." : ItemStack.CODEC.encodeStart(ops, item).getOrThrow().toString()).append(" ; ");
				}
			}
			out.add(line.toString());
		}
		return out;
	}

	/** The contents part of a chests() line (no positions), for comparing two layouts. */
	public static String contents(String line) {
		String[] f = line.split(" \\| ", 4);
		return f[0] + " | " + f[3];
	}

	/** Text maps of the area: the top block of each column (letters) and its height, plus some layers. */
	public static void terrain(MinecraftServer server, Path out, int r) throws IOException {
		ServerLevel w = server.overworld();
		Map<Block, Character> letters = new LinkedHashMap<>();
		String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#$%&*+=?@";
		List<String> lines = new ArrayList<>();
		StringBuilder top = new StringBuilder(), height = new StringBuilder();
		for (int z = -r; z < r; z++) {
			for (int x = -r; x < r; x++) {
				w.getChunk(x >> 4, z >> 4);
				int y = 130;
				while (y > -60 && w.getBlockState(new BlockPos(x, y, z)).isAir()) y--;
				Block b = w.getBlockState(new BlockPos(x, y, z)).getBlock();
				top.append(letters.computeIfAbsent(b, k -> letters.size() < alphabet.length() ? alphabet.charAt(letters.size()) : '~'));
				int h = y - 50;
				height.append(h < 0 ? '-' : h < 10 ? (char) ('0' + h) : h < 36 ? (char) ('a' + h - 10) : '+');
			}
			top.append('\n');
			height.append('\n');
		}
		lines.add("x,z from " + (-r) + " to " + (r - 1) + "; heights: digit/letter = y-50 (0-9 then a=60, b=61 ... o=74, z=85)");
		lines.add("TOP BLOCKS");
		lines.add(top.toString());
		lines.add("HEIGHTS");
		lines.add(height.toString());
		for (int y : new int[] {63, 64, 65, 66, 68, 70, 74, 78}) {
			StringBuilder layer = new StringBuilder("LAYER y=" + y + "\n");
			for (int z = -r; z < r; z++) {
				for (int x = -r; x < r; x++) {
					Block b = w.getBlockState(new BlockPos(x, y, z)).getBlock();
					layer.append(b == net.minecraft.world.level.block.Blocks.AIR ? ' ' : letters.computeIfAbsent(b, k -> letters.size() < alphabet.length() ? alphabet.charAt(letters.size()) : '~'));
				}
				layer.append('\n');
			}
			lines.add(layer.toString());
		}
		StringBuilder legend = new StringBuilder("LEGEND\n");
		letters.forEach((b, c) -> legend.append(c).append(' ').append(BuiltInRegistries.BLOCK.getKey(b)).append('\n'));
		lines.add(1, legend.toString());
		Files.createDirectories(out.getParent());
		Files.write(out, lines);
	}
}
//?}
