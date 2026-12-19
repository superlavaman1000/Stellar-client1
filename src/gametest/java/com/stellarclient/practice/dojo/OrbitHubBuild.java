package com.stellarclient.practice.dojo;

//? if >=1.21.2 {
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

import static net.minecraft.core.Direction.EAST;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.core.Direction.SOUTH;
import static net.minecraft.core.Direction.WEST;

/**
 * Dev tooling (game test source set, not shipped): turns the add-on era's spread-out Orbit hub into the compact
 * Orbit Hall (OrbitGallery.HALL). It reads every kit and supply chest of the old layout, clears the old hub and
 * its plaza, reshapes the snowy valley around a terrace, builds the hall, then puts each chest's exact contents
 * (both halves, every slot, components included) in its new place and fills the nine new supply chests.
 */
public final class OrbitHubBuild {
	private OrbitHubBuild() {
	}

	// The hall: wall cores at x=+-16, z=-16 and z=14; inside x -15..15, z -15..13; floor y64.
	static final int WX = 16, NZ = -16, SZ = 14, FLOOR = 64, CEIL = 79, ROOF = 82;
	/** The old plaza and the land blended around the new terrace. */
	static final int BX0 = -44, BX1 = 30, BZ0 = -40, BZ1 = 24;
	/** The terrace around the hall, at floor level. */
	static final int TX = 21, TZ0 = -21, TZ1 = 19;
	static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

	private static ServerLevel w;
	private static final Map<Long, Integer> HEIGHT = new java.util.HashMap<>();

	public static String build(MinecraftServer server) {
		w = server.overworld();
		Training t = Arena.training(server);
		if (t == null) throw new IllegalStateException("not a Combat Hub world");
		var registries = w.registryAccess();
		// 1. Every chest's two halves, by identity.
		Map<String, CompoundTag[]> saved = new LinkedHashMap<>();
		for (String id : OrbitHubSurvey.ids()) {
			var s = OrbitHubSurvey.station(OrbitGallery.LEGACY, id);
			CompoundTag[] halves = new CompoundTag[2];
			int k = 0;
			for (BlockPos p : List.of(s.first(), s.second())) {
				w.getChunk(p);
				if (!(w.getBlockEntity(p) instanceof ChestBlockEntity c)) throw new IllegalStateException("missing chest " + id + " at " + p);
				halves[k++] = c.saveCustomOnly(registries);
			}
			saved.put(id, halves);
		}
		// 2. Empty every container in the area first, so clearing it drops nothing; then terrain and air.
		for (int cx = BX0 >> 4; cx <= BX1 >> 4; cx++) {
			for (int cz = BZ0 >> 4; cz <= BZ1 >> 4; cz++) {
				for (var be : w.getChunk(cx, cz).getBlockEntities().values()) if (be instanceof Container c) c.clearContent();
			}
		}
		heights();
		land();
		// 3. The hall.
		hall();
		// 4. The chests: old contents into their new places, then the nine new supply chests.
		int moved = 0;
		for (String id : OrbitHubSurvey.ids()) {
			var s = OrbitHubSurvey.station(OrbitGallery.HALL, id);
			set(s.first(), Blocks.AIR.defaultBlockState());
			set(s.second(), Blocks.AIR.defaultBlockState());
			if (!t.shop.pair(s)) throw new IllegalStateException("blocked " + id);
			CompoundTag[] halves = saved.get(id);
			int k = 0;
			for (BlockPos p : List.of(s.first(), s.second())) {
				var c = (ChestBlockEntity) w.getBlockEntity(p);
				c.clearContent();
				c.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, halves[k++]));
				c.setChanged();
			}
			moved++;
		}
		for (int i = 15; i < OrbitGallery.HALL.supplyCount(); i++) {
			var s = OrbitGallery.HALL.stock(i);
			set(s.first(), Blocks.AIR.defaultBlockState());
			set(s.second(), Blocks.AIR.defaultBlockState());
			if (!t.shop.pair(s)) throw new IllegalStateException("blocked new supply " + i);
			var c = t.shop.contents(s);
			var a = OrbitStock.chest(w, i - 15);
			for (int j = 0; j < 54; j++) c.setItem(j, a[j].copy());
			c.setChanged();
		}
		// 5. Signs, buttons and the Ender Chest, then the panes and walls join up.
		OrbitGallery.HALL.labels(t);
		shapes();
		for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(BX0, 0, BZ0, BX1 + 1, 200, BZ1 + 1))) e.discard();
		return "moved " + moved + " chests, added " + (OrbitGallery.HALL.supplyCount() - 15) + " supply chests";
	}

	// ------------------------------------------------------------------ helpers

	static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void set(BlockPos p, BlockState st) {
		w.setBlock(p, st, FLAGS);
	}

	static void set(int x, int y, int z, BlockState st) {
		set(new BlockPos(x, y, z), st);
	}

	static void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	static void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState st) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, st);
	}

	static void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		fill(x0, y0, z0, x1, y1, z1, b.defaultBlockState());
	}

	static BlockState stairs(Block b, Direction facing, boolean top) {
		return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	static BlockState slab(Block b, boolean top) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	static BlockState pane(DyeColor c) {
		//? if >=26.2 {
		return Blocks.STAINED_GLASS_PANE.pick(c).defaultBlockState();
		//?} else
		/*return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(c.getName() + "_stained_glass_pane")).defaultBlockState();*/
	}

	/** A cheap repeatable noise in [0,1) for star and tree placement. */
	static double hash(int x, int z, int salt) {
		long h = x * 73856093L ^ z * 19349663L ^ salt * 83492791L;
		h ^= h >>> 13;
		h *= 0x5bd1e995L;
		h ^= h >>> 15;
		return (h & 0xFFFFFF) / (double) 0x1000000;
	}

	/**
	 * A spot on one of the four walls: u runs along the wall (x on north and south, z on east and west), d is the
	 * depth from the wall core (0) into the hall (1 is the plane the chests stand in).
	 */
	static BlockPos wall(char side, int u, int y, int d) {
		return switch (side) {
			case 'N' -> new BlockPos(u, y, NZ + d);
			case 'S' -> new BlockPos(u, y, SZ - d);
			case 'W' -> new BlockPos(-WX + d, y, u);
			default -> new BlockPos(WX - d, y, u);
		};
	}

	/** The way a wall faces into the hall. */
	static Direction in(char side) {
		return switch (side) {
			case 'N' -> SOUTH;
			case 'S' -> NORTH;
			case 'W' -> EAST;
			default -> WEST;
		};
	}

	// ------------------------------------------------------------------ the land

	/** The height of the natural ground just outside the blended area, for every column inside it. */
	static void heights() {
		HEIGHT.clear();
		for (int x = BX0 - 2; x <= BX1 + 2; x++) {
			for (int z = BZ0 - 2; z <= BZ1 + 2; z++) {
				if (x >= BX0 && x <= BX1 && z >= BZ0 && z <= BZ1) continue;
				int y = 140;
				while (y > 30 && !ground(w.getBlockState(new BlockPos(x, y, z)))) y--;
				HEIGHT.put(BlockPos.asLong(x, 0, z), y);
			}
		}
	}

	static boolean ground(BlockState st) {
		return st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.STONE) || st.is(Blocks.DIRT) || st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.CALCITE)
			|| st.is(Blocks.GRAVEL) || st.is(Blocks.PACKED_ICE) || st.is(Blocks.ICE) || st.is(Blocks.POWDER_SNOW) || st.is(Blocks.ANDESITE)
			|| st.is(Blocks.DIORITE) || st.is(Blocks.GRANITE) || st.is(Blocks.TUFF) || st.is(Blocks.DEEPSLATE) || st.is(Blocks.COARSE_DIRT)
			|| st.is(Blocks.SMOOTH_QUARTZ) || st.is(Blocks.SMOOTH_STONE);
	}

	static int outside(int x, int z) {
		int cx = Math.max(BX0 - 1, Math.min(BX1 + 1, x)), cz = Math.max(BZ0 - 1, Math.min(BZ1 + 1, z));
		if (cx >= BX0 && cx <= BX1 && cz >= BZ0 && cz <= BZ1) {
			// Inside: step out through the nearest edge.
			int dw = x - BX0, de = BX1 - x, dn = z - BZ0, ds = BZ1 - z;
			int m = Math.min(Math.min(dw, de), Math.min(dn, ds));
			if (m == dw) cx = BX0 - 1;
			else if (m == de) cx = BX1 + 1;
			else if (m == dn) cz = BZ0 - 1;
			else cz = BZ1 + 1;
		}
		Integer h = HEIGHT.get(BlockPos.asLong(cx, 0, cz));
		return h == null ? FLOOR : h;
	}

	/** Blends the ground from the terrace (y64) out to the natural land at the edge of the old plaza. */
	static int height(int x, int z) {
		if (Math.abs(x) <= TX && z >= TZ0 && z <= TZ1) return FLOOR;
		double dt = Math.hypot(Math.max(0, Math.abs(x) - TX), Math.max(0, Math.max(TZ0 - z, z - TZ1)));
		double db = Math.min(Math.min(x - BX0, BX1 - x), Math.min(z - BZ0, BZ1 - z)) + 1;
		// Average the edge height over a few nearby edge points, so the slope has no steps from single trees.
		double sum = 0;
		int n = 0;
		for (int dx = -3; dx <= 3; dx += 3) {
			for (int dz = -3; dz <= 3; dz += 3) {
				sum += outside(x + dx, z + dz);
				n++;
			}
		}
		double edge = sum / n;
		double t = dt / (dt + db);
		t = t * t * (3 - 2 * t);
		double wobble = (hash(x >> 2, z >> 2, 7) - .5) * 2 * t * (1 - t) * 2;
		return (int) Math.round(FLOOR + (edge - FLOOR) * t + wobble);
	}

	static void land() {
		List<int[]> trees = new ArrayList<>();
		for (int x = BX0; x <= BX1; x++) {
			for (int z = BZ0; z <= BZ1; z++) {
				int h = height(x, z);
				for (int y = Math.min(h, FLOOR) + 1; y <= 150; y++) set(x, y, z, Blocks.AIR);
				if (h >= FLOOR) {
					for (int y = FLOOR - 2; y <= h; y++) set(x, y, z, y >= h - 1 ? Blocks.SNOW_BLOCK : Blocks.STONE);
				} else {
					set(x, h, z, Blocks.SNOW_BLOCK);
					set(x, h - 1, z, Blocks.SNOW_BLOCK);
				}
				boolean terrace = Math.abs(x) <= TX && z >= TZ0 && z <= TZ1;
				boolean near = Math.abs(x) <= TX + 3 && z >= TZ0 - 3 && z <= TZ1 + 3;
				if (!terrace && !near && x > BX0 + 2 && x < BX1 - 2 && z > BZ0 + 2 && z < BZ1 - 2 && hash(x, z, 3) < .022) trees.add(new int[] {x, h + 1, z});
			}
		}
		for (int[] tr : trees) tree(tr[0], tr[1], tr[2]);
	}

	static void tree(int x, int y, int z) {
		int h = 6 + (int) (hash(x, z, 11) * 4);
		var leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
		for (int i = h - 1; i >= 1; i--) {
			int from = h - i;
			int r = from <= 1 ? 0 : from % 2 == 0 ? Math.min(3, 1 + from / 3) : Math.max(1, Math.min(3, from / 3));
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++) {
					if (Math.abs(dx) + Math.abs(dz) > r + (r > 1 ? 1 : 0) || dx == 0 && dz == 0) continue;
					if (w.getBlockState(new BlockPos(x + dx, y + i, z + dz)).isAir()) set(x + dx, y + i, z + dz, leaves);
				}
		}
		for (int i = 0; i < h; i++) set(x, y + i, z, Blocks.SPRUCE_LOG);
		set(x, y + h, z, leaves);
		set(x, y + h + 1, z, leaves);
	}

	// ------------------------------------------------------------------ the hall

	static final Block CORE = Blocks.DEEPSLATE_TILES, PANEL = Blocks.POLISHED_DEEPSLATE, PILLAR = Blocks.POLISHED_BLACKSTONE_BRICKS,
		TRIM = Blocks.POLISHED_BLACKSTONE, CAP = Blocks.CHISELED_POLISHED_BLACKSTONE;

	/** Kit and supply stacks along each wall: where pillars stand, and how high the chests go. */
	static final int[] N_PILLARS = {-7, 0, 7}, S_PILLARS = {-4, 4}, EW_PILLARS = {-8, -1, 6};

	static void hall() {
		terrace();
		shell();
		floor();
		for (char side : new char[] {'N', 'E', 'S', 'W'}) walls(side);
		ceiling();
		roof();
		orrery();
		forge();
		corners();
	}

	static void terrace() {
		for (int x = -TX; x <= TX; x++) {
			for (int z = TZ0; z <= TZ1; z++) {
				boolean edge = Math.abs(x) == TX || z == TZ0 || z == TZ1;
				boolean ring = Math.abs(x) == TX - 1 || z == TZ0 + 1 || z == TZ1 - 1;
				set(x, FLOOR - 1, z, Blocks.DEEPSLATE);
				set(x, FLOOR, z, edge ? TRIM : ring ? Blocks.DEEPSLATE_TILES : (x + z & 1) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_DEEPSLATE);
			}
		}
		// Lamp posts on the terrace corners and halfway along.
		for (int x : new int[] {-TX, 0, TX}) {
			for (int z : new int[] {TZ0, TZ1}) post(x, z);
		}
		for (int z : new int[] {-1}) {
			post(-TX, z);
			post(TX, z);
		}
	}

	static void post(int x, int z) {
		set(x, FLOOR + 1, z, CAP);
		set(x, FLOOR + 2, z, Blocks.POLISHED_BLACKSTONE_WALL);
		set(x, FLOOR + 3, z, Blocks.POLISHED_BLACKSTONE_WALL);
		set(x, FLOOR + 4, z, Blocks.SOUL_LANTERN);
	}

	/** Outer walls, buttresses, corner towers. */
	static void shell() {
		fill(-WX, FLOOR, NZ, WX, ROOF, SZ, Blocks.AIR);
		fill(-WX, FLOOR - 1, NZ, WX, FLOOR - 1, SZ, Blocks.DEEPSLATE);
		for (int y = FLOOR; y <= ROOF; y++) {
			for (int x = -WX; x <= WX; x++) {
				set(x, y, NZ, CORE);
				set(x, y, SZ, CORE);
			}
			for (int z = NZ; z <= SZ; z++) {
				set(-WX, y, z, CORE);
				set(WX, y, z, CORE);
			}
		}
		// A plinth and a dark band at the top of the outer walls.
		for (int x = -WX - 1; x <= WX + 1; x++) {
			for (int z : new int[] {NZ - 1, SZ + 1}) {
				set(x, FLOOR, z, PILLAR);
				set(x, FLOOR + 1, z, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, z < 0 ? SOUTH : NORTH, false));
			}
		}
		for (int z = NZ - 1; z <= SZ + 1; z++) {
			for (int x : new int[] {-WX - 1, WX + 1}) {
				set(x, FLOOR, z, PILLAR);
				set(x, FLOOR + 1, z, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, x < 0 ? EAST : WEST, false));
			}
		}
		for (int x = -WX; x <= WX; x++) {
			set(x, ROOF - 1, NZ, TRIM);
			set(x, ROOF - 1, SZ, TRIM);
		}
		for (int z = NZ; z <= SZ; z++) {
			set(-WX, ROOF - 1, z, TRIM);
			set(WX, ROOF - 1, z, TRIM);
		}
		// Buttresses on the pillar lines.
		for (int u : N_PILLARS) buttress('N', u);
		for (int u : S_PILLARS) buttress('S', u);
		for (int u : EW_PILLARS) {
			buttress('E', u);
			buttress('W', u);
		}
		// Corner towers.
		for (int sx : new int[] {-1, 1}) {
			for (int z : new int[] {NZ, SZ}) tower(sx * WX, z);
		}
	}

	static void buttress(char side, int u) {
		for (int y = FLOOR; y <= ROOF + 1; y++) {
			BlockPos p = wall(side, u, y, -1);
			set(p, y == ROOF - 4 ? s(Blocks.SEA_LANTERN) : y >= ROOF ? s(CAP) : s(PILLAR));
		}
		set(wall(side, u, ROOF + 2, -1), s(Blocks.POLISHED_BLACKSTONE_WALL));
		set(wall(side, u, ROOF + 3, -1), s(Blocks.END_ROD));
		set(wall(side, u, FLOOR + 1, -2), stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, in(side), false));
	}

	static void tower(int cx, int cz) {
		int sx = cx < 0 ? -1 : 1, sz = cz < 0 ? -1 : 1;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int x = cx + dx * sx + sx, z = cz + dz * sz + sz;
				for (int y = FLOOR; y <= ROOF + 3; y++) {
					boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
					Block b = y == ROOF + 3 ? CAP : y % 4 == 0 && !corner ? Blocks.POLISHED_BLACKSTONE : corner ? PILLAR : CORE;
					if ((dx == 0 || dz == 0) && !(dx == 0 && dz == 0) && y >= FLOOR + 6 && y <= ROOF - 3 && y % 4 == 3) b = Blocks.SEA_LANTERN;
					set(x, y, z, b);
				}
			}
		}
		int x = cx + sx, z = cz + sz;
		set(x, ROOF + 4, z, Blocks.AMETHYST_BLOCK);
		set(x, ROOF + 5, z, Blocks.PURPUR_PILLAR);
		set(x, ROOF + 6, z, Blocks.END_ROD);
		for (int dx = -1; dx <= 1; dx += 2) {
			set(x + dx, ROOF + 4, z, Blocks.POLISHED_BLACKSTONE_WALL);
			set(x, ROOF + 4, z + dx, Blocks.POLISHED_BLACKSTONE_WALL);
		}
	}

	// ------------------------------------------------------------------ floor

	/** The S logo, 8 x 8, top row first (north). */
	static final String[] S8 = {".######.", "##....##", "##......", ".#####..", "..#####.", "......##", "##....##", ".######."};
	/** The tall S for the north wall emblem, 7 x 9, top row first. */
	static final String[] S9 = {".#####.", "##...##", "##.....", "##.....", ".#####.", ".....##", ".....##", "##...##", ".#####."};

	static void floor() {
		for (int x = -WX + 1; x <= WX - 1; x++) {
			for (int z = NZ + 1; z <= SZ - 1; z++) {
				boolean border = Math.abs(x) == WX - 1 || z == NZ + 1 || z == SZ - 1;
				boolean strip = Math.abs(x) == WX - 2 || z == NZ + 2 || z == SZ - 2;
				boolean lineX = x == -7 || x == 7, lineZ = z == -8 || z == 6;
				Block b;
				if (border) b = TRIM;
				else if (strip) b = Blocks.POLISHED_DEEPSLATE;
				else if (lineX && lineZ) b = Blocks.SEA_LANTERN;
				else if (lineX || lineZ) b = Blocks.DARK_PRISMARINE;
				else b = (Math.floorMod(x, 2) == Math.floorMod(z, 2)) ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES;
				set(x, FLOOR, z, b);
			}
		}
		// Runway lights along the strip in front of the walls.
		for (int u = -12; u <= 12; u += 4) {
			set(u, FLOOR, NZ + 2, Blocks.SEA_LANTERN);
			set(u, FLOOR, SZ - 2, Blocks.SEA_LANTERN);
		}
		// The medallion around spawn, centred on (0,-1), with the S.
		int mz = -1;
		for (int x = -8; x <= 8; x++) {
			for (int z = mz - 8; z <= mz + 8; z++) {
				double d = Math.hypot(x, z - mz);
				Block b = null;
				if (d < 4.9) b = Blocks.CONCRETE.pick(DyeColor.BLACK);
				else if (d < 5.7) b = Blocks.AMETHYST_BLOCK;
				else if (d < 6.5) b = Blocks.PURPUR_BLOCK;
				else if (d < 7.4) b = (Math.abs(x) == 0 || Math.abs(z - mz) == 0 || Math.abs(x) == Math.abs(z - mz)) ? Blocks.SEA_LANTERN : CAP;
				if (b != null) set(x, FLOOR, z, b);
			}
		}
		for (int r = 0; r < 8; r++) {
			for (int c = 0; c < 8; c++) {
				if (S8[r].charAt(c) == '#') set(c - 4, FLOOR, mz - 4 + r, Blocks.CONCRETE.pick(DyeColor.LIGHT_BLUE));
			}
		}
		// A path of light to the arena buttons on the south wall.
		for (int z = 7; z <= SZ - 3; z++) set(0, FLOOR, z, z % 2 == 0 ? Blocks.SEA_LANTERN : Blocks.CONCRETE.pick(DyeColor.LIGHT_BLUE));
	}

	// ------------------------------------------------------------------ walls

	static boolean pillar(char side, int u) {
		int[] list = side == 'N' ? N_PILLARS : side == 'S' ? S_PILLARS : EW_PILLARS;
		for (int p : list) if (p == u) return true;
		return false;
	}

	static void walls(char side) {
		int top = side == 'W' ? 70 : 68, cornice = top + 1;
		Direction face = in(side);
		for (int u = -15; u <= 15; u++) {
			if ((side == 'E' || side == 'W') && (u < -15 || u > 13)) continue;
			boolean corner = (side == 'N' || side == 'S') ? Math.abs(u) >= 14 : u == -15 || u == 13;
			if (corner) continue;
			boolean isPillar = pillar(side, u);
			// The plane the chests stand in: panels to the cornice, pillars to the ceiling.
			for (int y = FLOOR + 1; y <= top; y++) set(wall(side, u, y, 1), s(isPillar ? (y == FLOOR + 1 ? CAP : PILLAR) : PANEL));
			set(wall(side, u, cornice, 1), s(isPillar ? Blocks.SEA_LANTERN : TRIM));
			boolean centre = side == 'N' && u == 0;
			for (int y = cornice + 1; y <= CEIL - 1; y++) {
				if (isPillar && !centre) set(wall(side, u, y, 1), s(y == CEIL - 1 ? CAP : PILLAR));
				else if (y == cornice + 1) set(wall(side, u, y, 1), slab(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, false));
			}
			// The upper wall: the core, with a dark band under the ceiling.
			for (int y = cornice; y <= CEIL; y++) set(wall(side, u, y, 0), s(y == CEIL - 1 ? TRIM : CORE));
		}
		// The north centre pillar stops below the emblem; the Ender Chest sits in it.
		if (side == 'N') {
			set(0, 67, NZ + 1, Blocks.AMETHYST_BLOCK);
			set(0, 68, NZ + 1, Blocks.SEA_LANTERN);
		}
		windows(side, cornice);
	}

	static void window(char side, int u0, int u1, int y0, int y1) {
		for (int u = u0; u <= u1; u++) {
			for (int y = y0; y <= y1; y++) {
				boolean arch = y == y1 && (u == u0 || u == u1) && u1 - u0 >= 3;
				if (arch) continue;
				set(wall(side, u, y, 0), pane(y >= y1 - 1 ? DyeColor.PURPLE : DyeColor.LIGHT_BLUE));
			}
			// Sills.
			set(wall(side, u, y0 - 1, 1), slab(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, false));
		}
	}

	static void windows(char side, int cornice) {
		int y0 = cornice + 2, y1 = CEIL - 2;
		switch (side) {
			case 'N' -> {
				window(side, -12, -9, y0, y1);
				window(side, 9, 12, y0, y1);
				window(side, -6, -6, y0, y1 - 1);
				window(side, 6, 6, y0, y1 - 1);
				emblem();
			}
			case 'S' -> {
				window(side, -11, -8, y0, y1);
				window(side, 8, 11, y0, y1);
				rose();
			}
			default -> {
				window(side, -13, -10, y0, y1);
				window(side, -6, -3, y0, y1);
				window(side, 1, 4, y0, y1);
				window(side, 8, 11, y0, y1);
			}
		}
	}

	/** The big S over the gallery: sea lanterns on black, an amethyst frame, a dark backing outside. */
	static void emblem() {
		int y0 = 70;
		for (int u = -5; u <= 5; u++) {
			for (int y = y0; y <= CEIL - 1; y++) {
				Block b = Math.abs(u) == 5 ? Blocks.AMETHYST_BLOCK : Blocks.CONCRETE.pick(DyeColor.BLACK);
				int r = CEIL - 1 - y, c = u + 3;
				if (Math.abs(u) <= 3 && r < 9 && S9[r].charAt(c) == '#') b = Blocks.SEA_LANTERN;
				set(u, y, NZ, s(b));
				set(u, y, NZ - 1, s(CORE));
			}
		}
		for (int u = -5; u <= 5; u++) set(u, CEIL, NZ - 1, s(TRIM));
	}

	/** The round window over the arena buttons. */
	static void rose() {
		int cy = 74;
		for (int u = -4; u <= 4; u++) {
			for (int y = cy - 4; y <= cy + 4; y++) {
				double d = Math.hypot(u, y - cy);
				if (d <= 3.6) set(u, y, SZ, d < 1.2 ? s(Blocks.SEA_LANTERN) : pane(d < 2.4 ? DyeColor.PURPLE : DyeColor.LIGHT_BLUE));
				else if (d <= 4.6) set(u, y, SZ, s(Blocks.POLISHED_BLACKSTONE));
			}
		}
	}

	// ------------------------------------------------------------------ ceiling, roof, centrepiece

	static boolean inR1(int x, int z) {
		return Math.abs(x) <= 6 && z >= -7 && z <= 5;
	}

	static boolean inR2(int x, int z) {
		return Math.abs(x) <= 4 && z >= -5 && z <= 3;
	}

	static void ceiling() {
		for (int x = -WX + 1; x <= WX - 1; x++) {
			for (int z = NZ + 1; z <= SZ - 1; z++) {
				double h = hash(x, z, 1);
				Block star = h < .07 ? Blocks.SEA_LANTERN : h < .10 ? Blocks.CRYING_OBSIDIAN : h < .12 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.OBSIDIAN;
				set(x, CEIL, z, inR1(x, z) ? s(Blocks.AIR) : s(star));
				set(x, CEIL + 1, z, inR2(x, z) ? s(Blocks.AIR) : inR1(x, z) ? s((x + z & 1) == 0 ? Blocks.AMETHYST_BLOCK : Blocks.PURPUR_BLOCK) : s(Blocks.DEEPSLATE));
				set(x, CEIL + 2, z, inR2(x, z) ? s(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)) : s(Blocks.DEEPSLATE));
				// Beams on the pillar lines.
				boolean beamX = (x == -7 || x == 7) && !inR1(x, z), beamZ = (z == -8 || z == 6) && !inR1(x, z);
				if (beamX || beamZ) set(x, CEIL - 1, z, s(beamX && beamZ ? CAP : PILLAR));
				// A rim around the raised centre.
				if (!inR1(x, z) && (inR1(x + 1, z) || inR1(x - 1, z) || inR1(x, z + 1) || inR1(x, z - 1))) set(x, CEIL, z, s(CAP));
			}
		}
		// Soul lanterns hanging where the beams cross.
		for (int x : new int[] {-7, 7}) {
			for (int z : new int[] {-8, 6}) {
				set(x, CEIL - 2, z, s(Blocks.IRON_CHAIN));
				set(x, CEIL - 3, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}
	}

	static void roof() {
		for (int x = -WX; x <= WX; x++) {
			for (int z = NZ; z <= SZ; z++) {
				boolean edge = Math.abs(x) == WX || z == NZ || z == SZ;
				set(x, ROOF, z, edge ? s(TRIM) : inR2(x, z) ? s(Blocks.SEA_LANTERN) : s(Blocks.CONCRETE.pick(DyeColor.BLACK)));
				if (edge) set(x, ROOF + 1, z, s(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
			}
		}
		// The S on the roof, 2x scale, with a purple outline.
		int mz = -1;
		boolean[][] on = new boolean[20][20];
		for (int r = 0; r < 8; r++)
			for (int c = 0; c < 8; c++)
				if (S8[r].charAt(c) == '#') for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) on[2 + r * 2 + a][2 + c * 2 + b] = true;
		for (int r = 0; r < 20; r++) {
			for (int c = 0; c < 20; c++) {
				int x = c - 10, z = mz - 10 + r;
				boolean near = false;
				for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
					int rr = r + a, cc = c + b;
					if (rr >= 0 && rr < 20 && cc >= 0 && cc < 20 && on[rr][cc]) near = true;
				}
				if (on[r][c]) set(x, ROOF + 1, z, s(Blocks.CONCRETE.pick(DyeColor.LIGHT_BLUE)));
				else if (near) set(x, ROOF + 1, z, s(Blocks.CONCRETE.pick(DyeColor.PURPLE)));
			}
		}
	}

	/** A planet with a ring, hanging under the glowing centre of the ceiling. */
	static void orrery() {
		int cx = 0, cy = 74, cz = -1;
		for (int dx = -2; dx <= 2; dx++)
			for (int dy = -2; dy <= 2; dy++)
				for (int dz = -2; dz <= 2; dz++) {
					int d2 = dx * dx + dy * dy + dz * dz;
					if (d2 > 4) continue;
					Block b = d2 == 4 ? Blocks.PURPUR_BLOCK : (dx + dy * 2 + dz & 1) == 0 ? Blocks.AMETHYST_BLOCK : Blocks.CRYING_OBSIDIAN;
					set(cx + dx, cy + dy, cz + dz, b);
				}
		for (int dx = -5; dx <= 5; dx++)
			for (int dz = -5; dz <= 5; dz++) {
				double d = Math.hypot(dx, dz);
				if (d >= 3.5 && d <= 4.6) {
					boolean lamp = dx == 0 || dz == 0;
					set(cx + dx, cy, cz + dz, lamp ? s(Blocks.SEA_LANTERN) : s(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)));
				}
			}
		for (int y = cy + 3; y <= CEIL + 1; y++) set(cx, y, cz, s(Blocks.IRON_CHAIN));
		for (int y = cy - 3; y >= cy - 4; y--) set(cx, y, cz, s(Blocks.END_ROD));
	}

	/** The two forge benches north of spawn: anvils, smithing table, crafting table. */
	static void forge() {
		int z = -9;
		var anvil = s(Blocks.ANVIL);
		for (int sx : new int[] {-1, 1}) {
			set(sx * 2, FLOOR + 1, z, CAP);
			set(sx * 6, FLOOR + 1, z, CAP);
			set(sx * 2, FLOOR + 2, z, Blocks.SOUL_LANTERN);
			set(sx * 6, FLOOR + 2, z, Blocks.SOUL_LANTERN);
			for (int dz = -1; dz <= 0; dz++) for (int x = 2; x <= 6; x++) set(sx * x, FLOOR, z + dz, (x + dz & 1) == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
		}
		set(-5, FLOOR + 1, z, anvil);
		set(-4, FLOOR + 1, z, anvil);
		set(-3, FLOOR + 1, z, Blocks.SMITHING_TABLE);
		set(3, FLOOR + 1, z, Blocks.CRAFTING_TABLE);
		set(4, FLOOR + 1, z, anvil);
		set(5, FLOOR + 1, z, anvil);
		var t = Arena.training(w.getServer());
		OrbitGallery.HALL.sign(t.room, new BlockPos(-6, FLOOR + 1, z + 1), SOUTH, DyeColor.LIGHT_BLUE, "FORGE", "anvils", "smithing", "");
		OrbitGallery.HALL.sign(t.room, new BlockPos(6, FLOOR + 1, z + 1), SOUTH, DyeColor.LIGHT_BLUE, "FORGE", "crafting", "anvils", "");
	}

	/** The free cells in each corner: light columns. */
	static void corners() {
		int[][] cells = {{-15, -15}, {-14, -15}, {14, -15}, {15, -15}, {-15, 13}, {-14, 13}, {14, 13}, {15, 13}};
		for (int[] c : cells) {
			boolean outer = Math.abs(c[0]) == 15;
			for (int y = FLOOR + 1; y <= CEIL - 1; y++) {
				Block b = outer ? PILLAR : y == FLOOR + 1 ? CAP : y % 3 == 0 ? Blocks.SEA_LANTERN : y % 3 == 1 ? Blocks.AMETHYST_BLOCK : PILLAR;
				set(c[0], y, c[1], b);
			}
		}
		// Custom kit corner note over the empty top of the fifth custom stack.
		var t = Arena.training(w.getServer());
		OrbitGallery.HALL.sign(t.room, new BlockPos(6, 67, SZ - 1), NORTH, DyeColor.LIME, "", "Custom kits", "armor + offhand", "equip themselves");
		// The arena button wall: a purple column in the middle.
		for (int y = FLOOR + 1; y <= 68; y++) set(0, y, SZ - 1, y == 66 ? Blocks.SEA_LANTERN : Blocks.CRYING_OBSIDIAN);
	}

	/** Panes, walls and stairs join up with what is around them. */
	static void shapes() {
		for (int x = -WX - 3; x <= WX + 3; x++) {
			for (int z = NZ - 3; z <= SZ + 3; z++) {
				for (int y = FLOOR; y <= ROOF + 8; y++) {
					BlockPos p = new BlockPos(x, y, z);
					BlockState st = w.getBlockState(p);
					if (st.getBlock() instanceof IronBarsBlock || st.getBlock() instanceof WallBlock || st.getBlock() instanceof StairBlock) {
						BlockState fixed = Block.updateFromNeighbourShapes(st, w, p);
						if (fixed != st) w.setBlock(p, fixed, FLAGS);
					}
				}
			}
		}
		for (int x = -TX; x <= TX; x++) {
			for (int z = TZ0; z <= TZ1; z++) {
				BlockPos p = new BlockPos(x, FLOOR + 2, z);
				BlockState st = w.getBlockState(p);
				if (st.getBlock() instanceof WallBlock) w.setBlock(p, Block.updateFromNeighbourShapes(st, w, p), FLAGS);
				p = p.above();
				st = w.getBlockState(p);
				if (st.getBlock() instanceof WallBlock) w.setBlock(p, Block.updateFromNeighbourShapes(st, w, p), FLAGS);
			}
		}
	}

	@SuppressWarnings("unused")
	private static BlockState log(Direction.Axis a) {
		return Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
	}
}
//?}
