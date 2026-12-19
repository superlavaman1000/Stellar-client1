package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.modules.ArmorStatusModule;
import com.stellarclient.inventory.Kits;
import com.stellarclient.inventory.KitsScreen;
import com.stellarclient.module.Modules;
import com.stellarclient.tiers.TierTaggerModule;
import com.stellarclient.tiers.Tiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Features testers asked for, for STELLAR_GAMETEST_ONLY=testers: the offhand item in Armor Status, a shield
 * placed separately for each hand in Item View, tier icons in Tier Tagger, Kits for creative mode, and the
 * TNT PvP kit in Combat Hub (Stellar Orbit's kit 32). STELLAR_QA=armor,itemview,tiers,kits,practice picks sections. Every check prints
 * "[QA] PASS" or "[QA] FAIL" and the run fails at the end if any check failed. Screenshots: testers-*.
 */
final class QaTesterTests {
	private static final List<String> FAILED = new ArrayList<>();

	private QaTesterTests() {
	}

	static void run(ClientGameTestContext ctx) {
		String only = System.getenv("STELLAR_QA");
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			if (want(only, "armor")) section("armor", () -> armor(ctx, world));
			if (want(only, "itemview")) section("itemview", () -> itemView(ctx, world));
			if (want(only, "tiers")) section("tiers", () -> tiers(ctx, world));
			if (want(only, "kits")) section("kits", () -> kits(ctx, world));
			ctx.runOnClient(StellarClientGameTest::resetAll);
		}
		if (want(only, "practice")) section("practice", () -> practice(ctx));
		System.out.println("[QA] DONE, " + FAILED.size() + " failed: " + FAILED);
		if (!FAILED.isEmpty()) throw new AssertionError("QA failures: " + FAILED);
	}

	private static boolean want(String only, String name) {
		return only == null || only.isBlank() || List.of(only.split(",")).contains(name);
	}

	private static void section(String name, Runnable body) {
		System.out.println("[QA] ===== " + name);
		try {
			body.run();
		} catch (Throwable t) {
			fail(name + " (section aborted)", t.toString());
			t.printStackTrace();
		}
	}

	private static void check(String name, boolean ok, Object detail) {
		if (ok) System.out.println("[QA] PASS " + name + ": " + detail);
		else fail(name, String.valueOf(detail));
	}

	private static void fail(String name, String detail) {
		System.out.println("[QA] FAIL " + name + ": " + detail);
		FAILED.add(name);
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static void arena(TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("fill -12 99 -16 12 99 12 minecraft:grass_block");
		world.getServer().runCommand("fill -12 100 -16 12 110 12 minecraft:air");
		world.getServer().runCommand("kill @e[type=!minecraft:player]");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
	}

	private static void command(ClientGameTestContext ctx, String command) {
		ctx.runOnClient(mc -> mc.player.connection.sendCommand(command));
		ctx.waitTicks(2);
	}

	// ------------------------------------------------------------------ Armor Status: the offhand item

	private static void armor(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet[damage=120]");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:netherite_chestplate");
		world.getServer().runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings[damage=300]");
		world.getServer().runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword[damage=900]");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		ctx.waitTicks(15);
		ArmorStatusModule armor = (ArmorStatusModule) Modules.byId("armor_status");
		int[] rows = ctx.computeOnClient(mc -> {
			armor.setEnabled(true);
			armor.resetToDefaults();
			int off = armor.height(mc);
			armor.offhand.set(true);
			int on = armor.height(mc);
			armor.held.set(false);
			int offhandOnly = armor.height(mc);
			armor.held.set(true);
			return new int[] {off, on, offhandOnly};
		});
		check("offhand is off by default and adds one row", rows[1] - rows[0] == 18 && rows[2] == rows[0], rows[0] + " -> " + rows[1] + " (offhand without held " + rows[2] + ")");
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-armor-list-totem");
		// A stack in the offhand shows how many are left; a shield shows its durability.
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:golden_apple 23");
		ctx.waitTicks(8);
		ctx.takeScreenshot("testers-armor-list-gapples");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield[damage=200]");
		ctx.runOnClient(mc -> armor.durability.set("Percent"));
		ctx.waitTicks(8);
		ctx.takeScreenshot("testers-armor-list-shield-percent");
		ctx.runOnClient(mc -> armor.durability.set("Bar"));
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-armor-list-shield-bar");
		// Beside the hotbar: the strip gets an extra slot, clear of the vanilla offhand slot.
		ctx.runOnClient(mc -> {
			armor.durability.set("Number");
			armor.style.set("Next to hotbar");
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-armor-hotbar-shield");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:ender_pearl 12");
		ctx.runOnClient(mc -> armor.side.set("Right"));
		ctx.waitTicks(8);
		ctx.takeScreenshot("testers-armor-hotbar-right-pearls");
		ctx.setScreen(() -> new StellarMenuScreen(armor));
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-armor-settings");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> armor.resetToDefaults());
		world.getServer().runCommand("clear @a");
	}

	// ------------------------------------------------------------------ Item View: a shield per hand

	private static void itemView(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.setXRot(0);
			Modules.PVP_OPTIMIZER.setEnabled(false); // its lowered shield would move both
			Modules.ITEM_VIEW.resetToDefaults();
			Modules.ITEM_VIEW.setEnabled(true);
		});
		ctx.waitTicks(25);
		ctx.takeScreenshot("testers-itemview-1-default");
		// Only the offhand shield moves and shrinks; the sword stays where it was.
		ctx.runOnClient(mc -> {
			Modules.ITEM_VIEW.shieldOffX.set(0.3);
			Modules.ITEM_VIEW.shieldOffY.set(-0.2);
			Modules.ITEM_VIEW.shieldOffSize.set(0.6);
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-itemview-2-offhand-shield-moved");
		// A shield in each hand: the main-hand one has its own settings.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:shield");
		ctx.waitTicks(25);
		ctx.takeScreenshot("testers-itemview-3-two-shields-offhand-moved");
		ctx.runOnClient(mc -> {
			Modules.ITEM_VIEW.shieldMainY.set(0.2);
			Modules.ITEM_VIEW.shieldMainX.set(-0.2);
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-itemview-4-two-shields-both-moved");
		String values = ctx.computeOnClient(mc -> {
			var v = Modules.ITEM_VIEW;
			v.drawing = new ItemStack(Items.SHIELD);
			v.drawingHand = net.minecraft.world.InteractionHand.OFF_HAND;
			String off = v.shieldX() + "," + v.shieldY() + "," + v.shieldScale();
			v.drawingHand = net.minecraft.world.InteractionHand.MAIN_HAND;
			return off + " / " + v.shieldX() + "," + v.shieldY() + "," + v.shieldScale();
		});
		check("each hand's shield has its own offset and size", values.equals("0.3,-0.2,0.6 / -0.2,0.2,1.0"), values);

		// A config or profile from before the split: its one shield size goes to both hands.
		String migrated = ctx.computeOnClient(mc -> {
			Modules.ITEM_VIEW.resetToDefaults();
			JsonObject settings = new JsonObject();
			settings.addProperty("x", 0.1);
			settings.addProperty("shield_size", 0.55);
			JsonObject module = new JsonObject();
			module.addProperty("enabled", true);
			module.add("settings", settings);
			JsonObject modules = new JsonObject();
			modules.add("item_view", module);
			StellarConfig.applyModules(modules);
			String first = Modules.ITEM_VIEW.shieldMainSize.get() + " " + Modules.ITEM_VIEW.shieldOffSize.get() + " " + Modules.ITEM_VIEW.x.get();
			// A newer config that also carries the old key keeps its own per-hand values.
			settings.addProperty("shield_main_size", 0.9);
			settings.addProperty("shield_off_size", 0.7);
			StellarConfig.applyModules(modules);
			return first + " / " + Modules.ITEM_VIEW.shieldMainSize.format() + " " + Modules.ITEM_VIEW.shieldOffSize.format();
		});
		check("old shield_size migrates to both hands", migrated.equals("0.55 0.55 0.1 / 0.90x 0.70x"), migrated);
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-itemview-5-migrated-055");

		ctx.runOnClient(mc -> Modules.ITEM_VIEW.resetToDefaults());
		ctx.setScreen(() -> new StellarMenuScreen(Modules.ITEM_VIEW));
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-itemview-6-settings");
		ctx.runOnClient(mc -> {
			var page = ((StellarMenuScreen) mc.gui.screen()).settingsPage();
			page.reveal(page.rowFor(Modules.ITEM_VIEW.shieldOffSize));
		});
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-itemview-7-settings-shield-sections");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			Modules.ITEM_VIEW.resetToDefaults();
			Modules.PVP_OPTIMIZER.resetToDefaults();
		});
		world.getServer().runCommand("clear @a");
	}

	// ------------------------------------------------------------------ Tier Tagger: icons

	private static void tiers(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		System.setProperty("stellar.tiers.offline", "true");
		TierTaggerModule tt = Modules.TIER_TAGGER;
		UUID[] fake = new UUID[12];
		String[] names = {"Orion_PvP", "CrystalKing", "LunaMace", "AxeEnjoyer", "PotGod", "NethQueen", "SwordSaint", "UhcLegend", "SmpWarden", "SpearNova",
			"OldGuard", "NoTierNate"};
		String glyphs = ctx.computeOnClient(mc -> {
			tt.resetToDefaults();
			tt.setEnabled(true);
			tt.gamemode.set("Sword");
			// Ten made-up players, HT1 down to LT5, a retired one and an unranked one.
			try {
				java.lang.reflect.Field mapField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("playerInfoMap");
				java.lang.reflect.Field listedField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("listedPlayers");
				mapField.setAccessible(true);
				listedField.setAccessible(true);
				@SuppressWarnings("unchecked") Map<UUID, PlayerInfo> map = (Map<UUID, PlayerInfo>) mapField.get(mc.getConnection());
				@SuppressWarnings("unchecked") java.util.Set<PlayerInfo> listed = (java.util.Set<PlayerInfo>) listedField.get(mc.getConnection());
				for (int i = 0; i < fake.length; i++) {
					fake[i] = UUID.randomUUID();
					PlayerInfo info = new PlayerInfo(new com.mojang.authlib.GameProfile(fake[i], names[i]), false);
					map.put(fake[i], info);
					listed.add(info);
					Map<String, Tiers.Ranking> r = i < 10 ? Map.of("sword", new Tiers.Ranking(i / 2 + 1, i % 2 == 0, false))
						: i == 10 ? Map.of("sword", new Tiers.Ranking(2, true, true)) : Map.of();
					Tiers.put(fake[i], new Tiers.Result(System.currentTimeMillis(), r));
				}
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			Tiers.put(mc.player.getUUID(), new Tiers.Result(System.currentTimeMillis(), Map.of("sword", new Tiers.Ranking(1, true, false))));
			StringBuilder out = new StringBuilder();
			for (String mode : tt.display.options()) {
				tt.display.set(mode);
				var tag = tt.tag(Tiers.get(fake[4]));
				String s = tag.getString();
				for (char c : s.toCharArray()) out.append(c >= 0xE100 && c < 0xE200 ? "<" + (c - 0xE100) + ">" : String.valueOf(c));
				out.append('|');
			}
			// Every ranking has an icon of its own.
			java.util.Set<String> all = new java.util.HashSet<>();
			for (int t = 1; t <= 5; t++) for (boolean high : new boolean[] {true, false}) for (boolean retired : new boolean[] {false, true}) {
				all.add(TierTaggerModule.glyph(new Tiers.Ranking(t, high, retired)));
			}
			out.append(all.size());
			tt.display.set("Text");
			return out.toString();
		});
		// HT3 is the fifth icon (index 4).
		check("text, icon, icon and text", glyphs.equals("HT3|<4>|<4> HT3|20"), glyphs);
		boolean fontLoaded = ctx.computeOnClient(mc -> mc.font.width(net.minecraft.network.chat.Component.literal(TierTaggerModule.glyph(new Tiers.Ranking(1, true, false)))
			.withStyle(s -> s.withFont(TierTaggerModule.ICONS))) == 8);
		check("the tier icon font is loaded (8 px advance)", fontLoaded, fontLoaded);

		for (String mode : List.of("Text", "Icon", "Icon and text")) {
			String file = mode.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
			ctx.runOnClient(mc -> {
				tt.display.set(mode);
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});
			ctx.getInput().holdKey(InputConstants.KEY_TAB);
			ctx.waitTicks(5);
			ctx.takeScreenshot("testers-tiers-tab-" + file);
			ctx.getInput().releaseKey(InputConstants.KEY_TAB);
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(5);
			ctx.takeScreenshot("testers-tiers-nametag-" + file);
		}
		// Other tiers on the nametag: a low tier, and a retired one; then after the name, with the gamemode.
		ctx.runOnClient(mc -> {
			tt.display.set("Icon");
			Tiers.put(mc.player.getUUID(), new Tiers.Result(System.currentTimeMillis(), Map.of("sword", new Tiers.Ranking(3, false, false))));
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-tiers-nametag-icon-lt3");
		ctx.runOnClient(mc -> Tiers.put(mc.player.getUUID(), new Tiers.Result(System.currentTimeMillis(), Map.of("sword", new Tiers.Ranking(2, true, true)))));
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-tiers-nametag-icon-retired");
		ctx.runOnClient(mc -> {
			Tiers.put(mc.player.getUUID(), new Tiers.Result(System.currentTimeMillis(), Map.of("mace", new Tiers.Ranking(4, true, false))));
			tt.gamemode.set("Highest");
			tt.showMode.set(true);
			tt.position.set("After name");
			tt.unranked.set("-");
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-tiers-nametag-icon-after-name-mode");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.getInput().holdKey(InputConstants.KEY_TAB);
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-tiers-tab-icon-after-name");
		ctx.getInput().releaseKey(InputConstants.KEY_TAB);
		// The settings page: its preview row shows the chosen look for every tier.
		for (String mode : List.of("Icon", "Icon and text")) {
			ctx.runOnClient(mc -> {
				tt.resetToDefaults();
				tt.setEnabled(true);
				tt.display.set(mode);
			});
			ctx.setScreen(() -> new StellarMenuScreen(tt));
			QaHudTests.animate(ctx, 400);
			ctx.takeScreenshot("testers-tiers-settings-" + mode.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
			ctx.setScreen(() -> null);
		}
		// At GUI scale 2 one icon texel is one screen pixel.
		QaHudTests.guiScale(ctx, 2);
		ctx.runOnClient(mc -> {
			tt.display.set("Icon and text");
			tt.gamemode.set("Sword");
		});
		ctx.getInput().holdKey(InputConstants.KEY_TAB);
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-tiers-tab-icon-and-text-scale2");
		ctx.getInput().releaseKey(InputConstants.KEY_TAB);
		QaHudTests.guiScale(ctx, 0);

		ctx.runOnClient(mc -> {
			try {
				java.lang.reflect.Field mapField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("playerInfoMap");
				java.lang.reflect.Field listedField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("listedPlayers");
				mapField.setAccessible(true);
				listedField.setAccessible(true);
				Map<?, ?> map = (Map<?, ?>) mapField.get(mc.getConnection());
				java.util.Set<?> listed = (java.util.Set<?>) listedField.get(mc.getConnection());
				for (UUID id : fake) {
					listed.remove(map.remove(id));
					Tiers.forget(id);
				}
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			Tiers.forget(mc.player.getUUID());
			tt.resetToDefaults();
		});
		System.clearProperty("stellar.tiers.offline");
	}

	// ------------------------------------------------------------------ Kits for creative mode

	/** The player's inventory as the server has it: "slot:item xcount" for the slots a kit holds. */
	private static String serverInventory(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> {
			var p = server.getPlayerList().getPlayers().getFirst();
			StringBuilder s = new StringBuilder();
			for (int i = 0; i < Kits.SLOTS; i++) {
				ItemStack stack = p.getInventory().getItem(i);
				if (stack.isEmpty()) continue;
				s.append(i).append(':').append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()).append('x').append(stack.getCount());
				if (stack.isEnchanted()) s.append('*');
				s.append(' ');
			}
			return s.toString().trim();
		});
	}

	private static void kits(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		ctx.runOnClient(mc -> {
			Kits.testClear();
			Modules.KITS.resetToDefaults();
		});
		world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
		world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:ender_pearl 16");
		world.getServer().runCommand("item replace entity @a hotbar.8 with minecraft:golden_apple 40");
		world.getServer().runCommand("item replace entity @a inventory.5 with minecraft:obsidian 64");
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		world.getServer().runCommand("item replace entity @a armor.feet with minecraft:netherite_boots");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		ctx.waitTicks(15);
		String want = "0:netherite_swordx1* 1:ender_pearlx16 8:golden_applex40 14:obsidianx64 36:netherite_bootsx1 39:diamond_helmetx1 40:totem_of_undyingx1";
		String before = serverInventory(world);
		check("test inventory is set up", before.equals(want), before);

		// Save it from the screen's button, then a second, smaller kit.
		ctx.setScreen(() -> new KitsScreen(null));
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-kits-1-empty");
		ctx.runOnClient(mc -> ((KitsScreen) mc.gui.screen()).testSave());
		QaHudTests.animate(ctx, 300);
		ctx.getInput().typeChars(" crystal");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		QaHudTests.animate(ctx, 300);
		ctx.takeScreenshot("testers-kits-2-saved-and-named");
		String saved = ctx.computeOnClient(mc -> Kits.list().size() + " " + Kits.list().getFirst().name + " " + Kits.list().getFirst().size() + " " + Modules.KITS.enabled);
		check("Save current makes a kit of the 7 stacks, renamed by typing; the module is off by default", saved.equals("1 Kit 1 crystal 7 false"), saved);
		ctx.setScreen(() -> null);
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:bow");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:arrow 64");
		ctx.waitTicks(10);
		String second = ctx.computeOnClient(mc -> {
			Kits.Result r = Kits.saveCurrent(mc, "Bow");
			return r.ok() + " " + r.message();
		});
		check("a second kit", second.equals("true Bow: 2 items."), second);

		// Creative: loading sets every slot through the creative inventory's packets, and the server agrees.
		String access = ctx.computeOnClient(mc -> Kits.access(mc).name());
		String loaded = ctx.computeOnClient(mc -> {
			Kits.Result r = Kits.apply(mc, Kits.byName("Kit 1 crystal"));
			return r.ok() + " " + r.title();
		});
		ctx.waitTicks(10);
		String creative = serverInventory(world);
		check("creative: the kit replaces the inventory on the server", access.equals("CREATIVE") && loaded.equals("true Kit loaded") && creative.equals(want),
			access + " " + loaded + " [" + creative + "]");

		// Survival in a world with cheats: your own world's server sets the items.
		//? if >=26.2 {
		world.getServer().runOnServer(server -> server.getWorldData().setAllowCommands(true));
		//?} else
		/*world.getServer().runOnServer(server -> { }); // no setAllowCommands before 26.2: the cheats setting stays*/
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("clear @a");
		ctx.waitTicks(10);
		access = ctx.computeOnClient(mc -> Kits.access(mc).name());
		ctx.runOnClient(mc -> Kits.apply(mc, Kits.byName("Bow")));
		ctx.waitTicks(10);
		String cheats = serverInventory(world);
		check("survival with cheats: the kit loads", access.equals("CHEATS") && cheats.equals("0:bowx1 40:arrowx64"), access + " [" + cheats + "]");

		// Survival without cheats: nothing is sent, and the message says creative mode only.
		//? if >=26.2 {
		world.getServer().runOnServer(server -> server.getWorldData().setAllowCommands(false));
		//?} else
		/*world.getServer().runOnServer(server -> { }); // no setAllowCommands before 26.2: the cheats setting stays*/
		ctx.waitTicks(5);
		access = ctx.computeOnClient(mc -> Kits.access(mc).name());
		ctx.setScreen(() -> new KitsScreen(null));
		QaHudTests.animate(ctx, 400);
		ctx.runOnClient(mc -> ((KitsScreen) mc.gui.screen()).testLoad(0));
		QaHudTests.animate(ctx, 500);
		ctx.takeScreenshot("testers-kits-3-survival-creative-only");
		ctx.waitTicks(10);
		String denied = serverInventory(world);
		String message = ctx.computeOnClient(mc -> {
			Kits.Result r = Kits.apply(mc, Kits.byName("Kit 1 crystal"));
			return r.ok() + " " + r.title() + ": " + r.message();
		});
		check("survival without cheats: creative mode only, inventory untouched",
			access.equals("DENIED") && denied.equals("0:bowx1 40:arrowx64") && message.startsWith("false Creative mode only: "), access + " [" + denied + "] " + message);
		ctx.setScreen(() -> null);

		// A key per kit: only while the module is on, and the key shown is the bound one.
		ctx.runOnClient(mc -> Kits.byName("Kit 1 crystal").setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_G)));
		ctx.getInput().pressKey(InputConstants.KEY_G);
		ctx.waitTicks(10);
		ctx.takeScreenshot("testers-kits-4-key-denied-toast-off");
		String offPress = serverInventory(world);
		ctx.runOnClient(mc -> Modules.KITS.setEnabled(true));
		ctx.getInput().pressKey(InputConstants.KEY_G);
		QaHudTests.animate(ctx, 500);
		ctx.takeScreenshot("testers-kits-5-key-survival-toast");
		String survivalPress = serverInventory(world);
		//? if >=26.2 {
		world.getServer().runOnServer(server -> server.getWorldData().setAllowCommands(true));
		//?} else
		/*world.getServer().runOnServer(server -> { }); // no setAllowCommands before 26.2: the cheats setting stays*/
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(10);
		ctx.getInput().pressKey(InputConstants.KEY_G);
		QaHudTests.animate(ctx, 500);
		ctx.waitTicks(10);
		ctx.takeScreenshot("testers-kits-6-key-creative-loaded");
		String keyPress = serverInventory(world);
		String label = ctx.computeOnClient(mc -> Kits.byName("Kit 1 crystal").keyLabel() + " " + Kits.byName("Bow").keyLabel());
		check("the kit key loads it in creative, and does nothing while Kits is off or in survival",
			offPress.equals("0:bowx1 40:arrowx64") && survivalPress.equals("0:bowx1 40:arrowx64") && keyPress.equals(want) && label.equals("G null"),
			"[" + offPress + "] [" + survivalPress + "] [" + keyPress + "] " + label);

		// The list with both kits, the key on its row, then delete (with a confirmation).
		ctx.setScreen(() -> new KitsScreen(null));
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-kits-7-list");
		ctx.runOnClient(mc -> ((KitsScreen) mc.gui.screen()).testAskDelete(1));
		QaHudTests.animate(ctx, 400);
		ctx.takeScreenshot("testers-kits-8-delete-confirm");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		QaHudTests.animate(ctx, 300);
		String kept = ctx.computeOnClient(mc -> Kits.list().size() + " " + (mc.gui.screen() instanceof KitsScreen s ? s.testRowCount() : -1));
		ctx.runOnClient(mc -> {
			Kits.delete(Kits.byName("Bow"));
			Kits.rename(Kits.byName("Kit 1 crystal"), "  Crystal PvP  ");
			Kits.flush();
		});
		String file = ctx.computeOnClient(mc -> {
			try {
				String text = java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("kits.json"));
				return Kits.list().size() + " " + text.contains("\"Crystal PvP\"") + " " + text.contains("\"Bow\"") + " " + text.contains("key.keyboard.g") + " " + text.contains("minecraft:sharpness");
			} catch (java.io.IOException e) {
				return e.toString();
			}
		});
		check("Esc keeps the kit; delete and rename are saved to config/stellar/kits.json", kept.equals("2 2") && file.equals("1 true false true true"), kept + " / " + file);
		ctx.setScreen(() -> null);
		// The module's page in the menu opens the Kits screen.
		boolean own = ctx.computeOnClient(mc -> Modules.KITS.screen(null) instanceof KitsScreen);
		check("Kits opens its own screen from the menu", own, own);
		ctx.runOnClient(mc -> {
			Kits.testClear();
			Modules.KITS.resetToDefaults();
		});
		world.getServer().runCommand("clear @a");
	}

	// ------------------------------------------------------------------ Combat Hub: the TNT PvP kit

	private static void practice(ClientGameTestContext ctx) {
		ctx.runOnClient(com.stellarclient.practice.PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && com.stellarclient.practice.PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("Combat Hub opens", in, in);
		if (!in) return;
		ctx.waitTicks(60);
		command(ctx, "kits");
		ctx.waitTicks(15);
		ctx.takeScreenshot("testers-practice-1-kit-menu");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);
		command(ctx, "kit tnt_pvp");
		ctx.waitTicks(15);
		// Stellar Orbit's kit 32: 128 TNT, flint and steel, a netherite sword first, Protection III diamond.
		String kit = ctx.computeOnClient(mc -> {
			var inv = mc.player.getInventory();
			int tnt = inv.countItem(Items.TNT);
			boolean lighter = inv.countItem(Items.FLINT_AND_STEEL) == 1;
			boolean diamond = true;
			var protection = mc.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				diamond &= net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(protection, mc.player.getItemBySlot(slot)) == 3;
			}
			return "tnt=" + tnt + " lighter=" + lighter + " prot3=" + diamond + " hotbar0=" + inv.getItem(0).is(Items.NETHERITE_SWORD)
				+ " hotbar2=" + inv.getItem(2).is(Items.FLINT_AND_STEEL) + " hotbar6=" + inv.getItem(6).is(Items.TNT);
		});
		check("/kit tnt_pvp gives the TNT PvP kit", kit.equals("tnt=128 lighter=true prot3=true hotbar0=true hotbar2=true hotbar6=true"), kit);
		ctx.getInput().pressKey(InputConstants.KEY_E);
		ctx.waitTicks(10);
		ctx.takeScreenshot("testers-practice-2-tnt-kit-inventory");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(5);
		// The kit gallery: kit 32 (TNT PvP) is the last chest on the east wall, its button beside it.
		command(ctx, "kitroom");
		ctx.waitTicks(40);
		ctx.takeScreenshot("testers-practice-3-kit-room");
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("kit 2"));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("tp @s 10.5 65 -16.5 -90 10"));
		ctx.waitTicks(20);
		ctx.takeScreenshot("testers-practice-4-tnt-station");
		String station = ctx.computeOnClient(mc -> {
			var level = mc.level;
			var chest = level.getBlockState(new net.minecraft.core.BlockPos(13, 67, -18));
			var sign = level.getBlockState(new net.minecraft.core.BlockPos(13, 68, -18));
			var button = level.getBlockState(new net.minecraft.core.BlockPos(13, 67, -16));
			return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(chest.getBlock()).getPath() + " "
				+ net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(sign.getBlock()).getPath() + " "
				+ net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(button.getBlock()).getPath();
		});
		check("the TNT PvP station: chest, sign and button", station.equals("chest dark_oak_wall_sign stone_button"), station);
		ctx.runOnClient(mc -> {
			var hit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(13.95, 67.5, -15.5), net.minecraft.core.Direction.WEST,
				new net.minecraft.core.BlockPos(13, 67, -16), false);
			mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
		});
		ctx.waitTicks(15);
		int tnt = ctx.computeOnClient(mc -> mc.player.getInventory().countItem(Items.TNT));
		check("the station's button loads TNT PvP", tnt == 128, tnt);
		// In an arena the TNT works: place one, light it, and it goes off.
		command(ctx, "arena sand");
		ctx.waitTicks(60);
		ctx.runOnClient(mc -> {
			mc.player.setXRot(55);
			mc.player.getInventory().setSelectedSlot(6);
		});
		ctx.waitTicks(5);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(8);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
		ctx.waitTicks(5);
		ctx.takeScreenshot("testers-practice-5-tnt-placed");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(12);
		boolean primed = ctx.computeOnClient(mc -> !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, mc.player.getBoundingBox().inflate(12)).isEmpty());
		ctx.takeScreenshot("testers-practice-6-tnt-lit");
		check("flint and steel lights the kit's TNT in an arena", primed, primed);
		// Step back before it goes off (the kit has Protection III, not Blast Protection).
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("tp @s ~ ~ ~12"));
		ctx.waitTicks(90);
		boolean alive = ctx.computeOnClient(mc -> mc.player.isAlive());
		ctx.takeScreenshot("testers-practice-7-after-blast");
		check("you survive your TNT from a safe distance", alive, alive);
		command(ctx, "hub");
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		ctx.waitTicks(20);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		ctx.waitTicks(5);
	}
}
//?}
