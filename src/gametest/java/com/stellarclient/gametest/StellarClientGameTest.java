package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Presets;
import com.stellarclient.config.Profiles;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.gui.ProfilesScreen;
import com.stellarclient.gui.WardrobeScreen;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Modules;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import com.stellarclient.orbit.OrbitScreen;
import com.stellarclient.performance.StellarBoost;
import com.stellarclient.waypoints.Waypoints;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Drives the Stellar menu and HUD editor in a real game and saves screenshots of each step.
 * Run with: gradlew runClientGameTest
 */
public class StellarClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		if ("title".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for the title screen, Esc menu and transitions only.
			titleAndPause(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("modcompat".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Other mods' title and pause buttons (run with STELLAR_GAMETEST_MODS=<folder with Flashback, Replay Mod>).
			modCompat(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("borderless".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Borderless fullscreen on 1.21.x (BorderlessTests).
			BorderlessTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("looks".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The four-colour themes, developer-mode unlocks, Locator Heads and the PvP Styles item icons (LooksShots).
			LooksShots.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("pvpicons".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The PvP Styles icons: the list and two open styles, at GUI scale 2 and 1 (stellar-97-pvpicons-*).
			for (int scale : new int[] {2, 1}) {
				int sc = scale;
				ctx.runOnClient(mc -> {
					mc.options.guiScale().set(sc);
					mc.resizeGui();
				});
				ctx.getInput().resizeWindow(1280, 720);
				ctx.setScreen(() -> new com.stellarclient.pvpstyles.PvpStylesScreen(null));
				animate(ctx, 600);
				ctx.takeScreenshot("stellar-97-pvpicons-list-scale" + sc);
				for (String id : new String[] {"nethpot", "general"}) {
					ctx.setScreen(() -> new com.stellarclient.pvpstyles.PvpStylesScreen(null).show(id));
					animate(ctx, 500);
					ctx.takeScreenshot("stellar-97-pvpicons-" + id + "-scale" + sc);
				}
			}
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(0);
				mc.resizeGui();
				com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true;
			});
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("musicset".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The music set: boombox pet, day-cycle capes, sheet music halo, piano wings (MusicSetShots).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				MusicSetShots.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("qol".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The quality of life modules: Look At, Item Pickups, Light Overlay, Death Timer... (QolTests).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				QolTests.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("skies".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Every custom sky by day, dusk and night, the store and wardrobe, and the wheel crown turning when hit (SkiesShots).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				SkiesShots.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("hats".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Every hat from five sides, over a helmet, in the store and wardrobe, with its size logged (HatShots).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				HatShots.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("capes".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The newer capes and every animated one from behind, then earned capes in the wardrobe and store (CapeShots); STELLAR_CAPES=a,b picks some.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				CapeShots.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("outlines".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Hold the player list key and mobs glow: red for hostile, green for other creatures (EntityOutlines).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				var server = world.getServer();
				server.runCommand("time set noon");
				server.runCommand("fill -8 99 -2 8 99 14 minecraft:grass_block");
				server.runCommand("fill -8 100 -2 8 110 14 minecraft:air");
				server.runCommand("tp @a 0 100 0 0 10");
				server.runCommand("summon zombie -2 100 7 {NoAI:1b,PersistenceRequired:1b}");
				server.runCommand("summon cow 2 100 7 {NoAI:1b}");
				server.runCommand("fill -5 100 4 5 102 4 minecraft:stone_bricks");
				ctx.runOnClient(mc -> {
					com.stellarclient.map.MinimapModule.instance().setEnabled(true);
					if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				});
				ctx.waitTicks(20);
				int before = ctx.computeOnClient(mc -> (int) java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
					.filter(mc::shouldEntityAppearGlowing).count());
				if (before != 0) throw new AssertionError("Mobs glow before the key is held: " + before);
				ctx.getInput().holdKey(options -> options.keyPlayerList);
				ctx.waitTicks(4);
				int held = ctx.computeOnClient(mc -> (int) java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
					.filter(mc::shouldEntityAppearGlowing).count());
				int zombieColor = ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
					.filter(e -> e instanceof net.minecraft.world.entity.monster.Enemy).findFirst().map(net.minecraft.world.entity.Entity::getTeamColor).orElse(-1));
				ctx.takeScreenshot("outlines-held");
				ctx.getInput().releaseKey(options -> options.keyPlayerList);
				if (held != 2) throw new AssertionError("Mobs glowing with the key held: " + held);
				if (zombieColor != com.stellarclient.map.EntityOutlines.HOSTILE) throw new AssertionError("Zombie outline colour: " + Integer.toHexString(zombieColor));
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("hudqa".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// HUD and menu search checks (QaHudTests); STELLAR_QA=user,search,potions,modules picks parts.
			QaHudTests.run(ctx);
			return;
		}
		if ("testers".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Features testers asked for (QaTesterTests); STELLAR_QA=armor,itemview,tiers,kits,practice picks parts.
			QaTesterTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("orbit".equals(System.getenv("STELLAR_GAMETEST_ONLY")) || "orbitcompat".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Stellar Orbit, the built-in Combat Hub (OrbitTests); orbitcompat runs with the Orbit add-on jars in mods.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			OrbitTests.run(ctx, "orbitcompat".equals(System.getenv("STELLAR_GAMETEST_ONLY")));
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("orbitcourses".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The Concourse and the themed courses (OrbitCourseShots): built on first visit, then checks and pictures.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			OrbitCourseShots.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("orbitmaps".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The fight maps (OrbitMapShots): built on first travel, then pictures; STELLAR_MAPS=city,oasis,dojo picks maps.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			OrbitMapShots.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("duels".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Only the kit duels against the bot (DrillTests.duels), for quick reruns.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			DrillTests.runDuels(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("drills".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The Orbit practice drills (DrillTests): scoring, each drill in the hub, Lunge Swap only from 1.21.11.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			DrillTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("versions".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Server Version (VersionsTests): with ViaFabricPlus passed in through -Dfabric.addMods, or without it.
			ctx.runOnClient(StellarClientGameTest::resetAll);
			VersionsTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("orbitexport".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Dev tool, not a test: exports a hub world as version-independent hub data and checks the builder (HubExportTool).
			ctx.runOnClient(StellarClientGameTest::resetAll);
			HubExportTool.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("orbitbuild".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Dev tool, not a test: rebuilds the Orbit hub as the compact Orbit Hall and packs the map (OrbitBuildTool).
			ctx.runOnClient(StellarClientGameTest::resetAll);
			//? if >=1.21.9
			OrbitBuildTool.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("mapshots".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The minimap and world map in a real world (MapShots); STELLAR_MAPSHOTS=forest,peaks picks places.
			MapShots.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("uikit".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for UI toolkit work: only the toolkit demo, in a world and on the title backdrop.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				uiKit(ctx, "world");
			}
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(5);
			uiKit(ctx, "title");
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("input".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for real mouse and keyboard input on the main screens.
			realInput(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("indicators".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for the crosshair indicators: hit and kill markers, charge ring, target info, hit directions.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				crosshairIndicators(ctx, world);
				bowCharge(ctx, world);
				othersShield(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("lava".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Clear Lava: standing in lava with the haze, with no fog, and with vanilla's fog. Also old configs.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				clearLava(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("pack".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The built-in Stellar PvP resource pack: low fire and the Stellar-style attack indicator.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				stellarPack(ctx, world);
				newPvp(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("qa".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Gameplay QA: PvP, visuals, movement, maps, death waypoints and practice (STELLAR_QA=a,b picks sections).
			QaGameplayTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("pets".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The pets and companions: each worn close up, the following ones running, stopping and turning (PetsLab).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				PetsLab.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("wearables".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Hats, face wear, scarves, back items and tails on your player from every side (WearablesTests); STELLAR_WEAR=a,b picks some.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				WearablesTests.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("emotes".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for emotes: every emote on your player and another one, the wheel, the Wardrobe and the Store (EmotesLab).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				EmotesLab.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("cosmetics".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for cosmetics work: outfits on your player from several sides, standing, running and stopping.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				cosmeticsLab(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("skins".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Shield skins and cosmetic armor trims, each equipped and shot (SkinsCloseups); STELLAR_SKINS=a,b picks parts.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				SkinsCloseups.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("constellation".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The Constellation trim on full suits from the front, side and back, and close on the legs and boots (SkinsCloseups).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				SkinsCloseups.constellation(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("festivetrims".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The Winter Festival trims on full suits, front and legs, on netherite and diamond (SkinsCloseups).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				SkinsCloseups.festiveTrims(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("shieldanim".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Every shield skin moves: third person shots at several moments, frames change, and stay still when turned off.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				SkinsCloseups.animation(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("abilitykeys".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Ability Keys: send, cycle, send all, Ctrl combos, placeholders, type into chat, the editor (AbilityKeysTests).
			AbilityKeysTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		//? if >=1.21.2 {
		if ("keyboardmap".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The keyboard on the Keybinds page: lit keys, clashes, filter by key, bind by clicking a key (KeyboardMapTests).
			KeyboardMapTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("shieldcolors".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Shield Colors: your shield's states, fade, grey, banner, hotbar; another player's disabled shield (ShieldColorsShots).
			ShieldColorsShots.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		//?}
		if ("shieldfix".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Shield Fixes: another player's raised shield, the lost-used-item bug, raise delay and instant shield sounds (ShieldFixTests).
			ShieldFixTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("extras".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Your own title-screen picture, Custom Music and Visual Sounds (ExtrasTests).
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ExtrasTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("optimizations".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The menu's Optimizations tab, and every mixin applied next to the optimization mods in the mods folder (OptimizationsTests).
			OptimizationsTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("records".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The explored map, saved files, and the badges, hidden names and chat lines kept between frames (RecordsTests).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				RecordsTests.run(ctx, world);
			}
			RecordsTests.afterLeaving(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		//? if >=26.1 {
		if ("features".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Time and Weather, Chunk Borders, Stopwatch, Custom Text, Hotbar and locked slots, Scrollable Tooltips (FeatureTests).
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				FeatureTests.run(ctx, world);
			}
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		//?}
		if ("customize".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// The Customize page: colour schemes, densities, HUD presets, Stellar menu size, title and pause options (QaCustomizeTests).
			QaCustomizeTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("qascreens".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Layout and keyboard sweep of every Stellar screen at several sizes (QaScreensTests); STELLAR_QA=a,b picks cases.
			// (This used to be a second "qa" branch that the gameplay QA above always took first, so it never ran.)
			QaScreensTests.run(ctx);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("invstyle".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Inventory Style presets on the inventory, containers and the settings page.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				InventoryStyleTests.run(ctx, world);
			}
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("inventory".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for inventories and containers: the Stellar mark, shulker tooltips, search, drop protection, item HUDs.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				QaInventoryTests.run(ctx, world);
			}
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
				com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true;
			});
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		if ("screens".equals(System.getenv("STELLAR_GAMETEST_ONLY"))) {
			// Quick run for the Feather-style screens (wardrobe, social, profiles and the rest); STELLAR_SCREENS=a,b picks sections.
			try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(40);
				stellarScreens(ctx, world);
			}
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
				com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true;
			});
			ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
			ctx.waitTicks(2);
			return;
		}
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			// Start from defaults even if an earlier run stopped halfway. A fresh install is lean (FPS, Potion Effects
			// and Armor Status); the steps after that turn on the HUD they were written for.
			ctx.runOnClient(mc -> Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults));
			ctx.waitTicks(60);
			freshDefaults(ctx);
			ctx.takeScreenshot("stellar-1-hud-fresh");
			ctx.runOnClient(StellarClientGameTest::classic);
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-1-hud");
			uiKit(ctx, "world");
			hudEditorFeather(ctx);

			// Right Shift opens the HUD editor through the real keybind; its STELLAR SETTINGS button opens the menu.
			ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
			ctx.waitForScreen(HudEditorScreen.class);
			ctx.runOnClient(mc -> ((HudEditorScreen) mc.gui.screen()).openSettings());
			ctx.waitForScreen(StellarMenuScreen.class);
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-2-menu");

			ctx.getInput().typeChars("key");
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-3-search");

			HudModule keystrokes = StellarHud.MODULES.stream().filter(m -> m.id().equals("keystrokes")).findFirst().orElseThrow();
			ctx.setScreen(() -> new StellarMenuScreen(keystrokes));
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-4-settings");

			// "May not be allowed on some servers": the minimap's radar and cave mode rows, Freelook's page and card.
			HudModule minimapModule = StellarHud.MODULES.stream().filter(m -> m.id().equals("minimap")).findFirst().orElseThrow();
			ctx.setScreen(() -> new StellarMenuScreen(minimapModule));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-4b-minimap-settings");
			String caution = ctx.computeOnClient(mc -> {
				var page = ((StellarMenuScreen) mc.gui.screen()).settingsPage();
				var map = (com.stellarclient.map.MinimapModule) minimapModule;
				return page.rowFor(map.players).hasCaution() + " " + page.rowFor(map.mobs).hasCaution() + " " + page.rowFor(map.caves).hasCaution()
					+ " " + page.rowFor(map.waypoints).hasCaution() + " " + com.stellarclient.data.ServerRules.caution(Modules.FREELOOK);
			});
			if (!caution.equals("true true true false true")) throw new AssertionError("Server caution tags: " + caution);
			ctx.runOnClient(mc -> {
				var page = ((StellarMenuScreen) mc.gui.screen()).settingsPage();
				page.reveal(page.rowFor(((com.stellarclient.map.MinimapModule) minimapModule).caves));
			});
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-4b-minimap-caution-rows");
			ctx.setScreen(() -> new StellarMenuScreen(Modules.FREELOOK));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-4c-freelook-caution");
			ctx.setScreen(() -> new StellarMenuScreen(null));
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).search("free"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-4d-menu-caution-card");

			// HUD editor: drag the FPS element with the mouse and check that it moved.
			HudModule fps = StellarHud.MODULES.get(0);
			ctx.setScreen(() -> new HudEditorScreen(null, fps));
			ctx.waitTicks(5);
			int[] before = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
				mc.getWindow().getGuiScale(),
			});
			int scale = before[2];
			ctx.getInput().setCursorPos((before[0] + 4) * scale, (before[1] + 4) * scale);
			ctx.waitTick();
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			for (int i = 0; i < 10; i++) {
				ctx.getInput().moveCursor(12 * scale, 6 * scale);
				ctx.waitTick();
			}
			ctx.takeScreenshot("stellar-5-editor-dragging");
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(5);
			int[] after = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (after[0] <= before[0] || after[1] <= before[1]) {
				throw new AssertionError("FPS element did not move: " + before[0] + "," + before[1] + " -> " + after[0] + "," + after[1]);
			}

			// Undo puts it back.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Z);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
			int[] undone = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (undone[0] != before[0] || undone[1] != before[1]) {
				throw new AssertionError("Undo did not restore the FPS element position: " + undone[0] + "," + undone[1]);
			}
			ctx.takeScreenshot("stellar-6-editor-undo");

			// Ctrl+Y redoes the move.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Y);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
			int[] redone = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (redone[0] != after[0] || redone[1] != after[1]) {
				throw new AssertionError("Redo did not reapply the move: " + redone[0] + "," + redone[1]);
			}
			// Undo again so the saved layout is left as it was.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Z);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);

			// Box-select FPS and CPS, drag them together, then lock them so they stay put.
			HudModule cps = StellarHud.MODULES.get(1);
			String savedLayout = ctx.computeOnClient(mc -> com.stellarclient.hud.HudLayouts.exportCode());
			int[] group = ctx.computeOnClient(mc -> {
				int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
				return new int[] {fps.screenLeft(mc, w), fps.screenTop(mc, h), cps.screenLeft(mc, w), cps.screenTop(mc, h),
					Math.max(fps.screenLeft(mc, w) + fps.screenWidth(mc), cps.screenLeft(mc, w) + cps.screenWidth(mc)),
					cps.screenTop(mc, h) + cps.screenHeight(mc)};
			});
			ctx.getInput().setCursorPos((group[4] + 30) * scale, 1 * scale);
			ctx.waitTick();
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			ctx.getInput().setCursorPos(1 * scale, (group[5] - 3) * scale);
			ctx.waitTick();
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			ctx.getInput().setCursorPos((group[0] + 4) * scale, (group[1] + 4) * scale);
			ctx.waitTick();
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			for (int i = 0; i < 6; i++) {
				ctx.getInput().moveCursor(10 * scale, 7 * scale);
				ctx.waitTick();
			}
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(2);
			int[] moved = ctx.computeOnClient(mc -> {
				int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
				return new int[] {fps.screenLeft(mc, w), fps.screenTop(mc, h), cps.screenLeft(mc, w), cps.screenTop(mc, h)};
			});
			int fdx = moved[0] - group[0], fdy = moved[1] - group[1];
			if (fdx <= 0 || fdy <= 0 || moved[2] - group[2] != fdx || moved[3] - group[3] != fdy) {
				throw new AssertionError("Group drag: FPS moved " + fdx + "," + fdy + " but CPS " + (moved[2] - group[2]) + "," + (moved[3] - group[3]));
			}
			ctx.getInput().pressKey(InputConstants.KEY_L);
			ctx.waitTicks(2);
			if (!fps.locked.get() || !cps.locked.get()) throw new AssertionError("L did not lock the selection");
			ctx.takeScreenshot("stellar-46-editor-multiselect-locked");
			ctx.getInput().setCursorPos((moved[0] + 4) * scale, (moved[1] + 4) * scale);
			ctx.waitTick();
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			ctx.getInput().moveCursor(30 * scale, 30 * scale);
			ctx.waitTick();
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(2);
			int lockedLeft = ctx.computeOnClient(mc -> fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()));
			if (lockedLeft != moved[0]) throw new AssertionError("A locked element moved");

			// Layouts: a named save/load and a share code both bring the old arrangement back.
			ctx.runOnClient(mc -> {
				com.stellarclient.hud.HudLayouts.save("gametest");
				fps.locked.set(false);
				fps.x += 40;
				if (com.stellarclient.hud.HudLayouts.load("gametest") < 0 || !fps.locked.get()) throw new AssertionError("Layout load failed");
				com.stellarclient.hud.HudLayouts.delete("gametest");
				if (com.stellarclient.hud.HudLayouts.importCode(savedLayout) < 0) throw new AssertionError("Layout code import failed");
			});
			int[] restored = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()), fps.locked.get() ? 1 : 0});
			if (restored[0] != group[0] || restored[1] != 0) throw new AssertionError("Layout code did not restore FPS: " + restored[0]);
			ctx.setScreen(() -> null);

			// 0.3: custom crosshair with its live preview, and the PvP / info HUD modules.
			List<String> extra = List.of("ping", "speed", "clock", "session", "biome", "memory", "cpu", "server", "players",
				"day", "xp", "direction", "frame_time", "totem_counter", "pearl_counter", "arrow_counter", "durability_warning",
				"low_health");
			ctx.runOnClient(mc -> {
				Modules.CROSSHAIR.enabled = true;
				for (String id : extra) Modules.byId(id).setEnabled(true);
			});
			ctx.setScreen(() -> new StellarMenuScreen(Modules.CROSSHAIR));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-7-crosshair-settings");
			ctx.setScreen(() -> new StellarMenuScreen(null).openGroup("info"));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-47-menu-group");
			modMenu(ctx);

			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("give @a totem_of_undying 2");
			world.getServer().runCommand("give @a ender_pearl 16");
			world.getServer().runCommand("give @a arrow 64");
			world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword[damage=1500]");
			world.getServer().runCommand("difficulty normal");
			world.getServer().runCommand("effect give @a minecraft:instant_damage 1 1");
			ctx.setScreen(() -> null);
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-8-pvp-hud");

			ctx.setScreen(() -> new HudEditorScreen(null, null));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-9-editor-all");
			ctx.setScreen(() -> null);

			// 0.4: themes, fullbright, zoom, item view.
			ctx.runOnClient(mc -> Modules.SETTINGS.theme.set("Supernova"));
			ctx.setScreen(() -> new StellarMenuScreen(null));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-10-theme-supernova");
			ctx.runOnClient(mc -> Modules.SETTINGS.theme.set("Nebula"));
			ctx.setScreen(() -> null);

			world.getServer().runCommand("time set midnight");
			ctx.runOnClient(mc -> Modules.FULLBRIGHT.setEnabled(true));
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-11-fullbright");
			ctx.runOnClient(mc -> Modules.FULLBRIGHT.setEnabled(false));
			world.getServer().runCommand("time set noon");

			ctx.runOnClient(mc -> {
				Modules.ITEM_VIEW.setEnabled(true);
				Modules.ITEM_VIEW.size.set(0.6);
				Modules.ITEM_VIEW.x.set(0.2);
			});
			ctx.getInput().holdKey(InputConstants.KEY_C);
			ctx.waitTicks(15);
			double zoomed = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			if (Math.abs(zoomed - 4) > 0.15) throw new AssertionError("Zoom should settle at 4x, was " + zoomed);
			ctx.takeScreenshot("stellar-12-zoom-itemview");
			ctx.getInput().scroll(1);
			ctx.getInput().scroll(1);
			ctx.waitTicks(15);
			double scrolled = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			if (scrolled < 12) throw new AssertionError("Two scroll steps should zoom to about 16x, was " + scrolled);
			double aimScale = ctx.computeOnClient(mc -> Modules.ZOOM.turnScale());
			if (aimScale > 0.2 || aimScale <= 0) throw new AssertionError("Aim should slow down while zoomed, scale " + aimScale);
			ctx.getInput().releaseKey(InputConstants.KEY_C);
			ctx.waitTicks(15);
			double released = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			if (released > 1.05) throw new AssertionError("Zoom should ease back to 1x, was " + released);
			ctx.runOnClient(mc -> Modules.ITEM_VIEW.resetToDefaults());

			// 0.6: profiles (type a name, Enter saves) and a PvP preset.
			ctx.setScreen(() -> new ProfilesScreen(null));
			ctx.waitTicks(3);
			ctx.getInput().typeChars("Test SMP");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(3);
			ctx.runOnClient(mc -> Profiles.toggleLink("Test SMP", Profiles.SINGLEPLAYER));
			ctx.setScreen(() -> new ProfilesScreen(null));
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-13-profiles");
			if (ctx.computeOnClient(mc -> Profiles.get("Test SMP")) == null) throw new AssertionError("Profile was not saved");

			ctx.runOnClient(mc -> Profiles.applyPreset(Presets.ALL.get(2))); // Crystal PvP
			ctx.setScreen(() -> null);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-14-preset-crystal");
			ctx.runOnClient(mc -> {
				Profiles.load("Test SMP");
				Profiles.delete("Test SMP");
			});

			// 0.7: cosmetics on the wardrobe preview and in third person.
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.ABYSS);
			});
			ctx.setScreen(() -> new WardrobeScreen(null).slot(Cosmetic.Slot.CAPE).spin(150));
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-15-wardrobe");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(30);
			ctx.takeScreenshot("stellar-16-cosmetics-back");
			ctx.runOnClient(mc -> {
				Wardrobe.toggle(Cosmetic.RED_TIDE);
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-17-cosmetics-front");
			if (!ctx.computeOnClient(mc -> Wardrobe.isEquipped(Cosmetic.RED_TIDE) && !Wardrobe.isEquipped(Cosmetic.ABYSS))) throw new AssertionError("Red Tide did not replace Abyss");

			// Picture capes: the art shows on the outside of the cape and on the Wardrobe cards.
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.KOI);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-58-picture-cape-back");
			// An elytra over a picture cape shows the cape's art on its wings, not a flat blob.
			world.getServer().runCommand("item replace entity @a armor.chest with elytra");
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-78-elytra-picture-cape");
			world.getServer().runCommand("item replace entity @a armor.chest with air");
			String capeTexture = ctx.computeOnClient(mc -> com.stellarclient.cosmetics.CosmeticTextures.cape(Cosmetic.KOI).toString());
			if (!capeTexture.equals("stellar:cosmetics/koi")) throw new AssertionError("Koi cape art did not load: " + capeTexture);
			ctx.setScreen(() -> new WardrobeScreen(null).slot(Cosmetic.Slot.CAPE).spin(180));
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> mc.gui.screen().mouseScrolled(mc.getWindow().getGuiScaledWidth() * 0.35, mc.getWindow().getGuiScaledHeight() * 0.5, 0, -4));
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-59-wardrobe-capes");
			// The equip moment: flash, orbit ring and sparkles on the preview, a pop on the card.
			ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).equipForTest(Cosmetic.POLAR_SKY));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-80-wardrobe-equip");
			ctx.setScreen(() -> null);
			// 3D cosmetics: a hat, wings and a pet on your player, plus an aura.
			ctx.runOnClient(mc -> {
				com.stellarclient.cosmetics.CosmeticModels.await();
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.SANTA_HAT);
				Wardrobe.toggle(Cosmetic.ANGEL_WINGS);
				Wardrobe.toggle(Cosmetic.MINI_DRAGON);
				Wardrobe.toggle(Cosmetic.SNOWFALL);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("stellar-83-3d-cosmetics-back");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-84-3d-cosmetics-front");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.ROYAL_CROWN);
				Wardrobe.toggle(Cosmetic.PHOENIX_WINGS);
				Wardrobe.toggle(Cosmetic.SNOWMAN);
				Wardrobe.toggle(Cosmetic.HOLIDAY_KITTEN);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-85-3d-cosmetics-back-2");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});

			// PvP Optimizer: shield green when ready, red while an axe has it disabled; explosion particles hidden.
			world.getServer().runCommand("item replace entity @a weapon.offhand with shield");
			ctx.runOnClient(mc -> {
				Modules.PVP_OPTIMIZER.setEnabled(true);
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-62-shield-ready");
			String shieldCheck = ctx.computeOnClient(mc -> {
				net.minecraft.world.item.ItemStack shield = mc.player.getOffhandItem();
				com.stellarclient.pvp.ShieldColorsModule.beginHand(shield);
				int ready = Modules.SHIELD_COLORS.tint();
				mc.player.getCooldowns().addCooldown(shield, 200);
				int disabled = Modules.SHIELD_COLORS.tint();
				com.stellarclient.pvp.ShieldColorsModule.endHand();
				int outside = Modules.SHIELD_COLORS.tint();
				return shield.getItem() + " " + Integer.toHexString(ready) + " " + Integer.toHexString(disabled) + " " + outside;
			});
			if (!shieldCheck.equals("minecraft:shield ff00ff00 ffff0000 -1")) throw new AssertionError("Shield colours: " + shieldCheck);
			// Smaller totem: the pop animation at 45% and a held totem at 0.65x; other items untouched.
			String totemCheck = ctx.computeOnClient(mc -> Modules.PVP_OPTIMIZER.totemScale() + " "
				+ Modules.PVP_OPTIMIZER.heldTotemScale(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) + " "
				+ Modules.PVP_OPTIMIZER.heldTotemScale(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD)));
			if (!totemCheck.equals("0.45 0.65 1.0")) throw new AssertionError("Totem sizes: " + totemCheck);
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-63-shield-disabled");
			String boom = ctx.computeOnClient(mc -> {
				var p = mc.player.position();
				boolean hidden = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, p.x, p.y + 1, p.z, 1, 0, 0) == null;
				Modules.PVP_OPTIMIZER.noExplosions.set(false);
				boolean shown = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, p.x, p.y + 1, p.z, 1, 0, 0) != null;
				Modules.PVP_OPTIMIZER.noExplosions.reset();
				return hidden + " " + shown;
			});
			if (!boom.equals("true true")) throw new AssertionError("Explosion particles: " + boom);
			world.getServer().runCommand("item replace entity @a weapon.offhand with air");
			ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.resetToDefaults());

			// Armor beside the hotbar with durability numbers, and potion effects as advancement toasts.
			world.getServer().runCommand("item replace entity @a armor.head with diamond_helmet");
			world.getServer().runCommand("item replace entity @a armor.chest with netherite_chestplate[damage=300]");
			world.getServer().runCommand("item replace entity @a armor.legs with iron_leggings[damage=180]");
			world.getServer().runCommand("item replace entity @a armor.feet with diamond_boots");
			world.getServer().runCommand("effect give @a minecraft:speed 90 1");
			world.getServer().runCommand("effect give @a minecraft:strength 8 0");
			ctx.runOnClient(mc -> {
				var armor = (com.stellarclient.hud.modules.ArmorStatusModule) Modules.byId("armor_status");
				armor.setEnabled(true);
				armor.style.set("Next to hotbar");
				var potions = (com.stellarclient.hud.modules.PotionEffectsModule) Modules.byId("potion_effects");
				potions.setEnabled(true);
				potions.style.set("Advancement");
			});
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-76-armor-hotbar-potion-cards");
			ctx.runOnClient(mc -> {
				Modules.byId("armor_status").resetToDefaults();
				Modules.byId("potion_effects").resetToDefaults();
			});
			world.getServer().runCommand("effect clear @a");
			// The wardrobe shop: balance, prices on locked capes, owned ones equip.
			ctx.runOnClient(mc -> com.stellarclient.cosmetics.Stardust.receiveForTest(
				"{\"stardust\":420,\"owned\":[\"SOLITUDE\",\"TORII\",\"GOLDEN_HOUR\",\"KOI\"],\"prices\":{},\"earnedToday\":64,\"dailyCap\":240}"));
			String shopCheck = ctx.computeOnClient(mc -> com.stellarclient.cosmetics.Stardust.balance() + " "
				+ com.stellarclient.cosmetics.Stardust.owns(com.stellarclient.cosmetics.Cosmetic.KOI) + " "
				+ com.stellarclient.cosmetics.Stardust.owns(com.stellarclient.cosmetics.Cosmetic.RED_TIDE) + " "
				+ com.stellarclient.cosmetics.Stardust.price(com.stellarclient.cosmetics.Cosmetic.RED_TIDE));
			if (!shopCheck.equals("420 true false 500")) throw new AssertionError("Stardust wallet: " + shopCheck);
			ctx.setScreen(() -> new WardrobeScreen(null).slot(Cosmetic.Slot.CAPE));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-77-wardrobe-shop");
			ctx.setScreen(() -> null);
			// The Stellar Store: featured Winter Festival, trying things on, the buy dialog.
			ctx.runOnClient(mc -> com.stellarclient.cosmetics.CosmeticModels.await());
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).featured());
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-86-store-featured");
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.SANTA_HAT));
			ctx.waitTicks(8);
			ctx.takeScreenshot("stellar-87-store-hats");
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.MINI_DRAGON));
			ctx.waitTicks(8);
			ctx.takeScreenshot("stellar-88-store-pets");
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.SNOWFALL));
			ctx.waitTicks(30);
			ctx.takeScreenshot("stellar-89-store-auras");
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.ANGEL_WINGS));
			ctx.waitTicks(8);
			ctx.takeScreenshot("stellar-90-store-back");
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.EMBER_MOON));
			ctx.waitTicks(8);
			ctx.runOnClient(mc -> ((com.stellarclient.gui.ShopScreen) mc.gui.screen()).pressBuy());
			ctx.waitTicks(3);
			String storeState = ctx.computeOnClient(mc -> ((com.stellarclient.gui.ShopScreen) mc.gui.screen()).state());
			if (!storeState.equals("CAPES EMBER_MOON true")) throw new AssertionError("Store: " + storeState);
			ctx.takeScreenshot("stellar-91-store-buy");
			ctx.setScreen(() -> null);
			// Shop pictures for the launcher.
			int exported = ctx.computeOnClient(mc -> {
				try {
					return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			if (exported != Cosmetic.values().length) throw new AssertionError("Exported " + exported + " shop pictures");

			// PvP Engine: a preset tunes it, PvP Optimizer and Tweaks together; changing a value by hand makes it Custom.
			// The first preset that wants the Crystal Optimizer asks, and leaves it off until you say yes.
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				com.stellarclient.config.StellarConfig.crystalsAnswer = null;
				Modules.PVP_ENGINE.preset.set("Crystal PvP");
			});
			ctx.waitTicks(3);
			String asked = ctx.computeOnClient(mc -> (mc.gui.screen() instanceof com.stellarclient.pvp.CrystalPrompt) + " " + Modules.PVP_ENGINE.crystalOptimizer.get());
			if (!asked.equals("true false")) throw new AssertionError("The Crystal PvP preset should ask about the Crystal Optimizer: " + asked);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-71-crystal-prompt");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> Modules.PVP_ENGINE.answerCrystals(true));
			ctx.waitTicks(3);
			String presetCheck = ctx.computeOnClient(mc -> Modules.PVP_ENGINE.enabled + " " + Modules.PVP_ENGINE.crystalOptimizer.get() + " "
				+ Modules.PVP_ENGINE.hitParticles.get() + " " + Modules.PVP_OPTIMIZER.totemPop.get() + " " + Modules.TWEAKS.maxParticles.get());
			if (!presetCheck.equals("true true 40.0 30.0 1500.0")) throw new AssertionError("Crystal PvP preset: " + presetCheck);
			ctx.setScreen(() -> new StellarMenuScreen(Modules.PVP_ENGINE));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-71-pvp-engine");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> Modules.PVP_ENGINE.hitParticles.set(60.0));
			ctx.waitTicks(2);
			String custom = ctx.computeOnClient(mc -> Modules.PVP_ENGINE.preset.get());
			if (!custom.equals("Custom")) throw new AssertionError("A hand change should switch to Custom, was " + custom);
			// Fewer hit particles: at 0% a crit particle is skipped, at 100% it's made.
			String hitCheck = ctx.computeOnClient(mc -> {
				var p = mc.player.position();
				Modules.PVP_ENGINE.hitParticles.set(0.0);
				boolean skipped = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.CRIT, p.x, p.y + 1, p.z, 0, 0, 0) == null;
				Modules.PVP_ENGINE.hitParticles.set(100.0);
				boolean made = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.CRIT, p.x, p.y + 1, p.z, 0, 0, 0) != null;
				return skipped + " " + made;
			});
			if (!hitCheck.equals("true true")) throw new AssertionError("Hit particles: " + hitCheck);
			// Crystal Optimizer: a crystal you hit is gone on your screen at once (here only the local half runs, so nothing explodes).
			world.getServer().runCommand("execute at @a run summon minecraft:end_crystal ~ ~ ~3 {ShowBottom:0b}");
			ctx.waitTicks(10);
			String crystalCheck = ctx.computeOnClient(mc -> {
				net.minecraft.world.entity.Entity crystal = null;
				for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) crystal = e;
				if (crystal == null) return "no crystal";
				Modules.PVP_ENGINE.afterAttack(mc.player, crystal);
				return "removed " + crystal.isRemoved();
			});
			world.getServer().runCommand("kill @e[type=minecraft:end_crystal]");
			if (!crystalCheck.equals("removed true")) throw new AssertionError("Crystal Optimizer: " + crystalCheck);
			// Connection HUD: ping requests every second come back with a measured ping.
			ctx.runOnClient(mc -> Modules.byId("connection").setEnabled(true));
			ctx.waitTicks(70);
			String netCheck = ctx.computeOnClient(mc -> com.stellarclient.hud.ConnectionMonitor.ping() + " " + com.stellarclient.hud.ConnectionMonitor.jitter());
			if (netCheck.startsWith("-1")) throw new AssertionError("Connection HUD got no ping answers: " + netCheck);
			ctx.takeScreenshot("stellar-72-connection-hud");
			ctx.runOnClient(mc -> {
				Modules.byId("connection").setEnabled(false);
				Modules.PVP_ENGINE.resetToDefaults();
				Modules.PVP_ENGINE.setEnabled(false);
				Modules.TWEAKS.resetToDefaults();
				Modules.PVP_OPTIMIZER.resetToDefaults();
			});

			// Clear Water: underwater, vanilla fog first, then Clear Water with no water fog and no blue tint.
			world.getServer().runCommand("execute at @a run fill ~-24 ~ ~-24 ~24 ~6 ~24 minecraft:water");
			world.getServer().runCommand("execute at @a run fill ~-6 ~ ~10 ~6 ~5 ~12 minecraft:gold_block");
			ctx.runOnClient(mc -> mc.player.setXRot(10));
			ctx.waitTicks(40);
			ctx.takeScreenshot("stellar-64-water-vanilla");
			ctx.runOnClient(mc -> {
				Modules.CLEAR_WATER.setEnabled(true);
				Modules.CLEAR_WATER.view.set("No fog");
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-65-clear-water");
			ctx.runOnClient(mc -> Modules.CLEAR_WATER.resetToDefaults());
			world.getServer().runCommand("execute at @a run fill ~-24 ~ ~-24 ~24 ~6 ~24 minecraft:air");

			// Stellar badges: the built-in list loads, and a listed player gets the star plus their special badge.
			String badgeCheck = ctx.computeOnClient(mc -> {
				if (com.stellarclient.data.StellarData.bundled("badges.json") == null) return "built-in badges.json missing";
				if (com.stellarclient.data.StellarData.bundled("server-rules.json") == null) return "built-in server-rules.json missing";
				com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(
					"{\"players\":{\"" + mc.getUser().getName() + "\":{\"rank\":\"owner\",\"badges\":[\"founder\"]}}}").getAsJsonObject();
				com.stellarclient.badges.Badges.read(json);
				String tag = com.stellarclient.badges.Badges.decorate(net.minecraft.network.chat.Component.literal("Me"), mc.player.getUUID(), mc.getUser().getName()).getString();
				String stranger = com.stellarclient.badges.Badges.decorate(net.minecraft.network.chat.Component.literal("Other"), java.util.UUID.randomUUID(), "Nobody").getString();
				return tag + "|" + stranger;
			});
			if (!badgeCheck.equals("\uE000\uE001 Me|Other")) throw new AssertionError("Badges: " + badgeCheck);
			ctx.setScreen(() -> new StellarMenuScreen(com.stellarclient.module.Modules.BADGES));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-60-badges");
			ctx.setScreen(() -> null);
			// The badge in the tab list (by profile, and by name for servers with made-up tab entries).
			String tabCheck = ctx.computeOnClient(mc -> {
				net.minecraft.client.multiplayer.PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
				String real = mc.gui.hud.getTabList().getNameForDisplay(info).getString();
				String fake = com.stellarclient.badges.Badges.decorateByText(net.minecraft.network.chat.Component.literal("[VIP] " + mc.getUser().getName() + " 12")).getString();
				return real.charAt(0) + "|" + fake.charAt(0);
			});
			if (!tabCheck.equals("|")) throw new AssertionError("Tab badges: " + tabCheck);
			// Your own nametag with its badge in third person.
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-79-own-nametag");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			// A server can forbid just the Crystal Optimizer, and a profile loaded there can't switch forbidden modules on.
			String crystalRules = ctx.computeOnClient(mc -> {
				var engine = com.stellarclient.module.Modules.PVP_ENGINE;
				var freelook = com.stellarclient.module.Modules.FREELOOK;
				boolean wasOn = engine.enabled, crystals = engine.crystalOptimizer.get(), looked = freelook.enabled;
				Boolean answer = com.stellarclient.config.StellarConfig.crystalsAnswer;
				engine.setEnabled(true);
				engine.crystalOptimizer.set(true);
				freelook.setEnabled(true);
				var saved = com.stellarclient.config.StellarConfig.modulesToJson();
				StringBuilder out = new StringBuilder().append(engine.predictsCrystals()).append(' ');
				com.stellarclient.data.ServerRules.read(com.google.gson.JsonParser.parseString("{\"servers\":[{\"broken\":1},{\"name\":\"Test\","
					+ "\"match\":[\"example.net\"],\"off\":[\"freelook\",\"crystal_optimizer\"],\"source\":\"x\",\"read\":null}]}").getAsJsonObject());
				com.stellarclient.data.ServerRules.apply("play.example.net", false);
				com.stellarclient.config.StellarConfig.applyModules(saved);
				out.append(engine.predictsCrystals()).append(' ').append(freelook.enabled).append(' ');
				com.stellarclient.data.ServerRules.apply("", false);
				out.append(engine.predictsCrystals()).append(' ').append(freelook.enabled);
				com.stellarclient.data.ServerRules.read(com.stellarclient.data.StellarData.bundled("server-rules.json"));
				engine.crystalOptimizer.set(crystals);
				engine.setEnabled(wasOn);
				freelook.setEnabled(looked);
				com.stellarclient.config.StellarConfig.crystalsAnswer = answer;
				return out.toString();
			});
			if (!crystalRules.equals("true false false true true")) throw new AssertionError("Server rules and the Crystal Optimizer: " + crystalRules);

			// Server rules: a server that forbids Freelook switches it off while you're there, then gives it back.
			String rulesCheck = ctx.computeOnClient(mc -> {
				com.stellarclient.module.Module freelook = com.stellarclient.module.Modules.FREELOOK;
				boolean was = freelook.enabled;
				freelook.setEnabled(true);
				com.stellarclient.data.ServerRules.read(com.google.gson.JsonParser.parseString(
					"{\"servers\":[{\"name\":\"Test\",\"match\":[\"example.net\"],\"off\":[\"freelook\",\"minimap_radar\"]}]}").getAsJsonObject());
				com.stellarclient.data.ServerRules.apply("play.example.net", false);
				StringBuilder out = new StringBuilder();
				out.append(freelook.enabled).append(' ');
				freelook.setEnabled(true); // refused here
				out.append(freelook.enabled).append(' ');
				out.append(com.stellarclient.input.Keybinds.savedState(freelook)).append(' ');
				out.append(com.stellarclient.data.ServerRules.allows("minimap_radar")).append(' ');
				com.stellarclient.data.ServerRules.apply("other.org", false);
				out.append(freelook.enabled);
				com.stellarclient.data.ServerRules.read(com.stellarclient.data.StellarData.bundled("server-rules.json"));
				com.stellarclient.data.ServerRules.apply("", false);
				freelook.setEnabled(was);
				return out.toString();
			});
			if (!rulesCheck.equals("false false true false true")) throw new AssertionError("Server rules: " + rulesCheck);

			// 0.9: Stellar Boost measures, applies the recommended preset, measures again, then shows results.
			ctx.runOnClient(mc -> {
				Modules.BOOST.seconds.set(5.0);
				StellarBoost.run(mc);
			});
			ctx.waitTicks(40);
			ctx.takeScreenshot("stellar-21-boost-running");
			waitFor(ctx, () -> StellarBoost.after != null && StellarBoost.phase() == StellarBoost.Phase.IDLE, "Stellar Boost to finish", 400);
			animate(ctx, 400); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-22-boost-results");
			if (ctx.computeOnClient(mc -> StellarBoost.before.avgFps() <= 0)) throw new AssertionError("Benchmark measured no frames");
			ctx.runOnClient(mc -> {
				StellarBoost.undo(mc);
				mc.gui.setScreen(null);
			});

			// Stellar Orbit: hold Z, point at Waypoint, choose it.
			ctx.getInput().holdKey(InputConstants.KEY_Z);
			waitFor(ctx, () -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof OrbitScreen, "Stellar Orbit to open");
			ctx.runOnClient(mc -> ((OrbitScreen) mc.gui.screen()).forcedHover = 3);
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-23-orbit");
			ctx.runOnClient(mc -> ((OrbitScreen) mc.gui.screen()).choose("Waypoint"));
			ctx.getInput().releaseKey(InputConstants.KEY_Z);
			if (ctx.computeOnClient(mc -> Waypoints.nearby(mc).isEmpty())) throw new AssertionError("Orbit did not add a waypoint");
			world.getServer().runCommand("tp @a ~40 ~ ~25");
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> {
				Waypoints.addHere(mc, "Base");
				Modules.byId("waypoints").setEnabled(true);
				Modules.STREAMER.setEnabled(true);
			});
			world.getServer().runCommand("tp @a ~-15 ~ ~-60");
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-24-waypoints-streamer");
			ctx.runOnClient(mc -> {
				Waypoints.clear(mc);
				Modules.STREAMER.setEnabled(false);
				Modules.byId("waypoints").setEnabled(false);
			});

			// Minimap and world map: the area around you gets mapped and drawn.
			waitFor(ctx, () -> {
				var mc = net.minecraft.client.Minecraft.getInstance();
				var store = com.stellarclient.map.MapStore.get(mc);
				return store != null && store.color(mc.player.getBlockX(), mc.player.getBlockZ()) != 0
					&& store.color(mc.player.getBlockX() + 40, mc.player.getBlockZ() - 40) != 0;
			}, "the map to scan the area", 400);
			ctx.runOnClient(mc -> {
				com.stellarclient.waypoints.Waypoints.add(mc, "Spawn", mc.player.getBlockX() + 30, mc.player.getBlockY(), mc.player.getBlockZ() - 20);
				// Ahead of you, so its marker shows in the world.
				com.stellarclient.waypoints.Waypoints.add(mc, "Base", mc.player.getBlockX() + 4, mc.player.getBlockY(), mc.player.getBlockZ() + 25);
				mc.player.setYRot(0);
				mc.player.setXRot(0);
				var minimap = (com.stellarclient.map.MinimapModule) Modules.byId("minimap");
				minimap.time.set(true);
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-50-minimap");
			ctx.runOnClient(mc -> ((com.stellarclient.map.MinimapModule) Modules.byId("minimap")).shape.set("Circle"));
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-51-minimap-circle");
			ctx.runOnClient(mc -> ((com.stellarclient.map.MinimapModule) Modules.byId("minimap")).shape.set("Square"));
			ctx.setScreen(com.stellarclient.map.WorldMapScreen::new);
			ctx.waitTicks(5);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-52-world-map");
			// The waypoint editor: name, colour, icon and beam, saved where you clicked.
			ctx.runOnClient(mc -> ((com.stellarclient.map.WorldMapScreen) mc.gui.screen()).testAddWaypoint(mc.player.getBlockX() - 20, mc.player.getBlockY(), mc.player.getBlockZ() + 10));
			ctx.waitTicks(3);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-66-waypoint-editor");
			String savedColor = ctx.computeOnClient(mc -> {
				((com.stellarclient.waypoints.WaypointEditorScreen) mc.gui.screen()).testSave("Mine", com.stellarclient.waypoints.Waypoints.PALETTE[5], "★", true);
				return com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Mine"))
					.map(w -> Integer.toHexString(w.color) + " " + w.icon + " " + com.stellarclient.waypoints.Waypoints.beam(w)
						+ " " + (mc.gui.screen() instanceof com.stellarclient.map.WorldMapScreen)).findFirst().orElse("missing");
			});
			if (!savedColor.equals(Integer.toHexString(com.stellarclient.waypoints.Waypoints.PALETTE[5]) + " ★ true true")) throw new AssertionError("Waypoint editor: " + savedColor);
			// Editing an existing one shows its settings; the map popup lists what's on.
			ctx.runOnClient(mc -> {
				var mine = com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Mine")).findFirst().orElseThrow();
				((com.stellarclient.map.WorldMapScreen) mc.gui.screen()).testSelect(mine);
			});
			ctx.waitTicks(3);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-70-waypoint-popup");
			ctx.runOnClient(mc -> {
				var mine = com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Mine")).findFirst().orElseThrow();
				mc.gui.setScreen(new com.stellarclient.waypoints.WaypointEditorScreen(mc.gui.screen(), mine));
			});
			ctx.waitTicks(3);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-71-waypoint-edit");
			// A 3 x 3 trap area in red: tinted on the minimap and world map, with its marker in the middle.
			String areaCheck = ctx.computeOnClient(mc -> {
				var trap = com.stellarclient.waypoints.Waypoints.add(mc, "Trap", mc.player.getBlockX() + 3, mc.player.getBlockY(), mc.player.getBlockZ() - 6);
				trap.sizeX = 3;
				trap.sizeZ = 3;
				trap.color = 0xFFEF4444;
				trap.icon = "⚠";
				trap.noBeam = true;
				com.stellarclient.waypoints.Waypoints.changed();
				return com.stellarclient.waypoints.Waypoints.covers(trap, trap.x + 2, trap.z + 2) + " " + com.stellarclient.waypoints.Waypoints.covers(trap, trap.x + 3, trap.z)
					+ " " + com.stellarclient.waypoints.Waypoints.centerX(trap) + " " + (trap.x + 1.5);
			});
			String[] ac = areaCheck.split(" ");
			if (!ac[0].equals("true") || !ac[1].equals("false") || !ac[2].equals(ac[3])) throw new AssertionError("Area waypoint: " + areaCheck);
			ctx.setScreen(com.stellarclient.map.WorldMapScreen::new);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-73-world-map-area");
			ctx.setScreen(() -> new com.stellarclient.waypoints.WaypointEditorScreen(null, 0, 64, 0, "minecraft:overworld").area(2, 3));
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-74-area-editor");
			ctx.setScreen(() -> null);
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-75-minimap-area");
			// The trap area tinted on the ground in the world: look at it.
			ctx.runOnClient(mc -> {
				var trap = com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Trap")).findFirst().orElseThrow();
				double dx = com.stellarclient.waypoints.Waypoints.centerX(trap) - mc.player.getX(), dz = com.stellarclient.waypoints.Waypoints.centerZ(trap) - mc.player.getZ();
				mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
				mc.player.setXRot(35);
			});
			ctx.waitTicks(5);
			int areasShown = ctx.computeOnClient(mc -> com.stellarclient.waypoints.TrapAreas.areasShown);
			if (areasShown < 1) throw new AssertionError("Trap areas drawn in the world: " + areasShown);
			ctx.takeScreenshot("stellar-80-trap-area-world");
			// Marking an area in first person: two right-clicks on corner blocks open the editor with its size.
			ctx.runOnClient(mc -> {
				com.stellarclient.waypoints.TrapAreas.toggle();
				mc.player.setXRot(90);
			});
			ctx.waitTicks(2);
			ctx.runOnClient(com.stellarclient.waypoints.TrapAreas::click);
			ctx.runOnClient(mc -> {
				mc.player.setYRot(mc.player.getYRot() - 40);
				mc.player.setXRot(38);
			});
			ctx.waitTicks(3);
			String firstCorner = ctx.computeOnClient(mc -> String.valueOf(com.stellarclient.waypoints.TrapAreas.firstCorner()));
			if (firstCorner.equals("null")) throw new AssertionError("First corner not chosen");
			ctx.takeScreenshot("stellar-81-marking-area");
			ctx.runOnClient(com.stellarclient.waypoints.TrapAreas::click);
			ctx.waitTicks(3);
			String marked = ctx.computeOnClient(mc -> (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()) + " " + com.stellarclient.waypoints.TrapAreas.marking());
			if (!marked.equals("WaypointEditorScreen false")) throw new AssertionError("Marking an area: " + marked);
			ctx.takeScreenshot("stellar-82-marked-area-editor");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> mc.player.setXRot(0));
			// Slime chunks: Stellar's quick check matches Minecraft's, and the overlay draws on the map.
			String slimeCheck = ctx.computeOnClient(mc -> {
				Long seed = com.stellarclient.map.SlimeChunks.seed(mc);
				int agree = 0, slimes = 0;
				for (int cx = -40; cx < 40; cx++) {
					for (int cz = -40; cz < 40; cz++) {
						boolean mcSays = net.minecraft.world.level.levelgen.WorldgenRandom.seedSlimeChunk(cx, cz, seed, 987234911L).nextInt(10) == 0;
						boolean ours = com.stellarclient.map.SlimeChunks.isSlime(seed, cx, cz);
						if (mcSays == ours) agree++;
						if (ours) slimes++;
					}
				}
				return (seed != null) + " " + agree + " " + (slimes > 400 && slimes < 900);
			});
			if (!slimeCheck.equals("true 6400 true")) throw new AssertionError("Slime chunks: " + slimeCheck);
			ctx.setScreen(com.stellarclient.map.WorldMapScreen::new);
			ctx.runOnClient(mc -> com.stellarclient.map.WorldMapScreen.testSlime(true));
			ctx.waitTicks(5);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-72-slime-chunks");
			ctx.runOnClient(mc -> com.stellarclient.map.WorldMapScreen.testSlime(false));
			ctx.setScreen(() -> null);
			// Beacon beams at the waypoints ahead of you; off with the switch.
			ctx.waitTicks(5);
			int beams = ctx.computeOnClient(mc -> Modules.WAYPOINT_MARKERS.beamsShown);
			if (beams < 2) throw new AssertionError("Beacon beams drawn: " + beams);
			ctx.takeScreenshot("stellar-73-waypoint-beams");
			ctx.runOnClient(mc -> Modules.WAYPOINT_MARKERS.beams.set(false));
			ctx.waitTicks(3);
			int beamsOff = ctx.computeOnClient(mc -> Modules.WAYPOINT_MARKERS.beamsShown);
			if (beamsOff != 0) throw new AssertionError("Beams still drawn with the switch off: " + beamsOff);
			ctx.runOnClient(mc -> Modules.WAYPOINT_MARKERS.beams.reset());
			ctx.runOnClient(mc -> {
				com.stellarclient.waypoints.Waypoints.remove(mc, "Spawn");
				com.stellarclient.waypoints.Waypoints.remove(mc, "Base");
				com.stellarclient.waypoints.Waypoints.remove(mc, "Mine");
				((com.stellarclient.map.MinimapModule) Modules.byId("minimap")).time.reset();
			});

			// Cave mode: under a stone roof the minimap shows the tunnels at your level instead of the roof.
			world.getServer().runCommand("execute at @a run fill ~-24 ~-1 ~-24 ~24 ~7 ~24 minecraft:stone");
			world.getServer().runCommand("execute at @a run fill ~-18 ~ ~-2 ~18 ~2 ~2 minecraft:air");
			world.getServer().runCommand("execute at @a run fill ~-2 ~ ~-18 ~2 ~2 ~18 minecraft:air");
			world.getServer().runCommand("execute at @a run fill ~6 ~ ~6 ~12 ~2 ~12 minecraft:air");
			world.getServer().runCommand("execute at @a run fill ~8 ~-1 ~8 ~10 ~-1 ~10 minecraft:water");
			ctx.waitTicks(80);
			boolean caves = ctx.computeOnClient(mc -> ((com.stellarclient.map.MinimapModule) Modules.byId("minimap")).showingCaves(mc)
				&& com.stellarclient.map.CaveMap.color(mc.player.getBlockX() + 10, mc.player.getBlockZ()) != 0);
			if (!caves) throw new AssertionError("Cave mode didn't turn on under the stone roof");
			ctx.takeScreenshot("stellar-67-minimap-caves");
			world.getServer().runCommand("execute at @a run fill ~-24 ~-1 ~-24 ~24 ~7 ~24 minecraft:air");
			world.getServer().runCommand("execute at @a run fill ~-24 ~-1 ~-24 ~24 ~-1 ~24 minecraft:grass_block");
			ctx.waitTicks(10);

			// Hunger overlay: low food while holding steak shows the restore preview and saturation.
			ctx.runOnClient(mc -> {
				var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
				mc.getSingleplayerServer().execute(() -> {
					sp.getFoodData().setFoodLevel(9);
					sp.getFoodData().setSaturation(3);
				});
			});
			world.getServer().runCommand("item replace entity @a weapon.offhand with cooked_beef 8");
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-54-hunger-overlay");
			world.getServer().runCommand("item replace entity @a weapon.offhand with air");

			// Descriptions name the key actually bound in Controls, never a guessed default.
			String keyDesc = ctx.computeOnClient(mc -> {
				Modules.ZOOM.key.setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_V));
				net.minecraft.client.KeyMapping.resetMapping();
				String rebound = Modules.ZOOM.description();
				Modules.ZOOM.key.setKey(InputConstants.UNKNOWN);
				net.minecraft.client.KeyMapping.resetMapping();
				String unbound = Modules.ZOOM.description();
				Modules.ZOOM.key.setKey(Modules.ZOOM.key.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				return rebound + "|" + unbound + "|" + Modules.FREELOOK.description() + "|" + Modules.byId("minimap").description();
			});
			System.out.println("[stellar-test] key descriptions: " + keyDesc);
			if (!keyDesc.startsWith("Hold V ") || !keyDesc.contains("No zoom key set") || keyDesc.contains("Hold C")) {
				throw new AssertionError("Zoom description does not follow its keybind: " + keyDesc);
			}

			// Freelook: holding Left Alt turns the camera, not the player, then puts the view back.
			float yawBefore = ctx.computeOnClient(mc -> mc.player.getYRot());
			ctx.getInput().holdKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			for (int i = 0; i < 8; i++) {
				ctx.getInput().moveCursor(40, 0);
				ctx.waitTick();
			}
			String look = ctx.computeOnClient(mc -> Modules.FREELOOK.active() + " " + mc.options.getCameraType() + " "
				+ Math.round(Math.abs(Modules.FREELOOK.yaw() - mc.player.getYRot())) + " " + Math.round(mc.player.getYRot() - yawBefore));
			ctx.takeScreenshot("stellar-55-freelook");
			ctx.getInput().releaseKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			String lookAfter = ctx.computeOnClient(mc -> Modules.FREELOOK.active() + " " + mc.options.getCameraType());
			String[] parts = look.split(" ");
			if (!parts[0].equals("true") || !parts[1].equals("THIRD_PERSON_BACK") || Integer.parseInt(parts[2]) < 5 || !parts[3].equals("0")) {
				throw new AssertionError("Freelook: " + look);
			}
			if (!lookAfter.equals("false FIRST_PERSON")) throw new AssertionError("Freelook did not restore the view: " + lookAfter);

			// Keybinds: one system for every key. Rebinding Zoom in Stellar changes its real key, the module
			// stays on while you use it, and Hold / Toggle both work.
			ctx.runOnClient(mc -> Modules.ZOOM.bind().setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_V)));
			ctx.getInput().holdKey(InputConstants.KEY_V);
			ctx.waitTicks(20);
			String zoomHeld = ctx.computeOnClient(mc -> Modules.ZOOM.current() + " " + Modules.ZOOM.enabled
				+ " " + mc.options.keyMappings[java.util.Arrays.asList(mc.options.keyMappings).indexOf(Modules.ZOOM.key)].saveString());
			ctx.getInput().releaseKey(InputConstants.KEY_V);
			ctx.waitTicks(20);
			double zoomReleased = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			ctx.runOnClient(mc -> Modules.ZOOM.bind().setMode(com.stellarclient.input.Keybind.Mode.TOGGLE));
			ctx.getInput().pressKey(InputConstants.KEY_V);
			ctx.waitTicks(20);
			double zoomToggled = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			ctx.getInput().pressKey(InputConstants.KEY_V);
			ctx.waitTicks(20);
			double zoomUntoggled = ctx.computeOnClient(mc -> Modules.ZOOM.current());
			System.out.println("[stellar-test] zoom keys: held " + zoomHeld + ", released " + zoomReleased + ", toggled " + zoomToggled + ", untoggled " + zoomUntoggled);
			String[] zh = zoomHeld.split(" ");
			if (Double.parseDouble(zh[0]) < 3.5 || !zh[1].equals("true") || !zh[2].equals("key.keyboard.v") || zoomReleased > 1.05
				|| zoomToggled < 3.5 || zoomUntoggled > 1.05) {
				throw new AssertionError("Zoom key: held " + zoomHeld + ", released " + zoomReleased + ", toggled " + zoomToggled + ", untoggled " + zoomUntoggled);
			}
			ctx.runOnClient(mc -> {
				Modules.ZOOM.bind().setMode(com.stellarclient.input.Keybind.Mode.HOLD);
				Modules.ZOOM.bind().reset();
			});

			// Freelook in Toggle mode: press once to look around, press again to stop.
			ctx.runOnClient(mc -> Modules.FREELOOK.bind().setMode(com.stellarclient.input.Keybind.Mode.TOGGLE));
			ctx.getInput().pressKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			boolean freelookOn = ctx.computeOnClient(mc -> Modules.FREELOOK.active());
			ctx.getInput().pressKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			boolean freelookOff = ctx.computeOnClient(mc -> !Modules.FREELOOK.active() && mc.options.getCameraType() == CameraType.FIRST_PERSON);
			ctx.runOnClient(mc -> Modules.FREELOOK.bind().setMode(com.stellarclient.input.Keybind.Mode.HOLD));
			if (!freelookOn || !freelookOff) throw new AssertionError("Freelook toggle: on " + freelookOn + ", off " + freelookOff);

			// Module keys: Toggle flips the module, Hold keeps it on only while held, mouse buttons work, and old
			// configs keep their key (except Zoom/Freelook, whose old module key clashed with the real one).
			ctx.runOnClient(mc -> {
				Modules.byId("fullbright").setEnabled(false);
				Modules.byId("fullbright").bind().setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_J));
			});
			ctx.getInput().pressKey(InputConstants.KEY_J);
			ctx.waitTicks(2);
			boolean toggledOn = ctx.computeOnClient(mc -> Modules.byId("fullbright").enabled);
			ctx.getInput().pressKey(InputConstants.KEY_J);
			ctx.waitTicks(2);
			boolean toggledOff = ctx.computeOnClient(mc -> !Modules.byId("fullbright").enabled);
			ctx.runOnClient(mc -> Modules.byId("fullbright").bind().setMode(com.stellarclient.input.Keybind.Mode.HOLD));
			ctx.getInput().holdKey(InputConstants.KEY_J);
			ctx.waitTicks(3);
			boolean heldOn = ctx.computeOnClient(mc -> Modules.byId("fullbright").enabled
				&& !StellarConfig.modulesToJson().getAsJsonObject("fullbright").get("enabled").getAsBoolean());
			ctx.getInput().releaseKey(InputConstants.KEY_J);
			ctx.waitTicks(3);
			boolean releasedOff = ctx.computeOnClient(mc -> !Modules.byId("fullbright").enabled);
			ctx.runOnClient(mc -> {
				Modules.byId("fullbright").bind().setMode(com.stellarclient.input.Keybind.Mode.TOGGLE);
				Modules.byId("fullbright").bind().setKey(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_4));
			});
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_4);
			ctx.waitTicks(2);
			String mouseBind = ctx.computeOnClient(mc -> Modules.byId("fullbright").enabled + " "
				+ StellarConfig.modulesToJson().getAsJsonObject("fullbright").get("key").getAsString());
			String migrated = ctx.computeOnClient(mc -> {
				com.google.gson.JsonObject old = com.google.gson.JsonParser.parseString(
					"{\"zoom\":{\"keybind\":33},\"camera\":{\"keybind\":45}}").getAsJsonObject();
				StellarConfig.applyModules(old);
				String out = Modules.ZOOM.bind().key().getName() + " " + Modules.byId("camera").bind().key().getValue();
				Modules.byId("camera").bind().setKey(InputConstants.UNKNOWN);
				Modules.byId("fullbright").setEnabled(false);
				Modules.byId("fullbright").bind().setKey(InputConstants.UNKNOWN);
				return out;
			});
			System.out.println("[stellar-test] module keys: " + toggledOn + " " + toggledOff + " " + heldOn + " " + releasedOff + " | " + mouseBind + " | " + migrated);
			if (!toggledOn || !toggledOff || !heldOn || !releasedOff || !mouseBind.startsWith("true key.mouse")
				|| !migrated.equals("key.keyboard.c 45")) {
				throw new AssertionError("Module keys: " + toggledOn + " " + toggledOff + " " + heldOn + " " + releasedOff + " | " + mouseBind + " | " + migrated);
			}

			// The menu's keybind row (key, Hold/Toggle, hint) and the full Keybinds page.
			ctx.setScreen(() -> new StellarMenuScreen(Modules.ZOOM));
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-56-zoom-keybind-row");
			ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null).query("stellar"));
			ctx.waitTicks(3);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-57-keybinds-page");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);

			// HUD batch: server TPS, inventory preview, held item, item counter.
			List<String> batch = List.of("tps", "inventory_hud", "item_counter", "held_item", "resource_packs", "mouse_movement", "music");
			world.getServer().runCommand("give @a cobblestone 100");
			ctx.runOnClient(mc -> {
				for (String id : batch) Modules.byId(id).setEnabled(true);
				((com.stellarclient.hud.modules.InventoryHudModule) Modules.byId("inventory_hud")).hideWhenEmpty.set(false);
			});
			for (int turn = 0; turn < 10; turn++) {
				ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 12));
				ctx.waitTicks(2);
			}
			ctx.waitTicks(60);
			ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 20));
			ctx.waitTicks(1);
			double tps = ctx.computeOnClient(mc -> com.stellarclient.hud.TpsTracker.tps());
			if (tps < 5 || tps > 20.01) throw new AssertionError("TPS estimate off: " + tps);
			ctx.takeScreenshot("stellar-45-hud-batch");
			ctx.runOnClient(mc -> {
				for (String id : batch) Modules.byId(id).setEnabled(false);
			});

			// Camera: a custom FOV past vanilla's limit.
			ctx.runOnClient(mc -> {
				Modules.CAMERA.setEnabled(true);
				Modules.CAMERA.fov.set(140.0);
			});
			ctx.waitTicks(3);
			float wideFov = ctx.computeOnClient(mc -> GameTestCompat.fov(mc));
			ctx.runOnClient(mc -> {
				Modules.CAMERA.fov.set(0.0);
				Modules.CAMERA.setEnabled(false);
			});
			if (wideFov < 125) throw new AssertionError("Custom FOV not applied: " + wideFov);

			// The Stellar card on the death screen.
			//? if >=1.21.11 {
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.DeathScreen(Component.literal("Player0 was slain by Stellar Bot"), false,
				net.minecraft.client.Minecraft.getInstance().player));
			//?} else
			/*ctx.setScreen(() -> new net.minecraft.client.gui.screens.DeathScreen(Component.literal("Player0 was slain by Stellar Bot"), false));*/
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-43-death-screen");
			ctx.setScreen(() -> null);

			// Keybinds: search, and conflicts are found.
			ctx.runOnClient(mc -> mc.options.keyDrop.setKey(mc.options.keySwapOffhand.getDefaultKey()));
			if (ctx.computeOnClient(mc -> com.stellarclient.movement.KeybindsScreen.conflicts(mc.options.keyMappings, mc.options.keyDrop).isEmpty())) {
				throw new AssertionError("Keybind conflict not found");
			}
			ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null).query("o"));
			ctx.waitTicks(3);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-41-keybinds");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				mc.options.keyDrop.setKey(mc.options.keyDrop.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
			});

			// Potion alerts warn before an effect runs out.
			world.getServer().runCommand("effect give @a minecraft:speed 6 1");
			waitFor(ctx, () -> com.stellarclient.social.Notifications.showing("Speed II is ending"), "a potion alert");
			world.getServer().runCommand("effect clear @a");

			// Stellar Chat: timestamps, stacking, mentions and clickable coordinates.
			ctx.runOnClient(mc -> {
				var chat = mc.gui.hud.getChat();
				chat.addClientSystemMessage(Component.literal("<Orion> meet me at 120 64 -340"));
				for (int i = 0; i < 3; i++) chat.addClientSystemMessage(Component.literal("<Comet> gg"));
				chat.addClientSystemMessage(Component.literal("<Nova_PvP> nice fight " + mc.getUser().getName() + "!"));
			});
			// The spam filter is off on a fresh install; switched on, it hides floods and repeated letters in player
			// chat only (never server lines, NPC lines or separator bars). Blocked words hide any message.
			boolean spamDefault = ctx.computeOnClient(mc -> com.stellarclient.module.Modules.CHAT.spamFilter.get());
			if (spamDefault) throw new AssertionError("The chat spam filter should be off by default");
			ctx.runOnClient(mc -> {
				com.stellarclient.module.Modules.CHAT.spamFilter.set(true);
				com.stellarclient.chat.ChatFilter.block("cheap coins");
				var chat = mc.gui.hud.getChat();
				chat.addClientSystemMessage(Component.literal("<Trader> CHEAP COINS at example shop"));
				chat.addPlayerMessage(Component.literal("<Loud> AAAAAAAAAAAAAAAAAAAA"), null, null);
				for (int i = 0; i < 6; i++) chat.addPlayerMessage(Component.literal("<Flooder> message " + i), null, null);
				for (int i = 0; i < 6; i++) chat.addServerSystemMessage(Component.literal("[NPC] Banker: line " + i));
				chat.addServerSystemMessage(Component.literal("▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬"));
				chat.addPlayerMessage(Component.literal("<Artist> ====================="), null, null);
				for (int i = 0; i < 6; i++) chat.addServerSystemMessage(Component.literal("<Server> notice " + i));
				com.stellarclient.chat.ChatFilter.unblock("cheap coins");
				com.stellarclient.module.Modules.CHAT.spamFilter.set(false);
			});
			String filtered = ctx.computeOnClient(mc -> {
				StringBuilder seen = new StringBuilder();
				for (var line : com.stellarclient.chat.StellarChat.HISTORY) seen.append(line.text().getString()).append('\n');
				return seen.toString();
			});
			if (filtered.contains("COINS") || filtered.contains("AAAAAAAAAAAA") || filtered.contains("message 4") || !filtered.contains("message 3") || !filtered.contains("are now hidden")
				|| !filtered.contains("Banker: line 5") || !filtered.contains("▬▬▬▬▬▬▬▬▬▬▬▬") || !filtered.contains("=================") || !filtered.contains("notice 5")) {
				throw new AssertionError("Chat filter let the wrong lines through:\n" + filtered);
			}
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)));
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-25-chat");
			// A party waypoint from a friend lands in your waypoints when you're in the same world.
			String partyPoint = ctx.computeOnClient(mc -> {
				var msg = com.google.gson.JsonParser.parseString("{\"t\":\"notify\",\"kind\":\"party_waypoint\",\"who\":{\"uuid\":\"x\",\"name\":\"Orion\"},"
					+ "\"point\":{\"name\":\"Loot\",\"x\":5,\"y\":70,\"z\":9,\"server\":\"" + com.stellarclient.config.Profiles.currentKey(mc)
					+ "\",\"dimension\":\"" + Waypoints.dimension(mc) + "\"}}").getAsJsonObject();
				com.stellarclient.social.Notifications.onSocial(msg);
				boolean added = Waypoints.remove(mc, "Loot (Orion)");
				return String.valueOf(added);
			});
			if (!partyPoint.equals("true")) throw new AssertionError("Party waypoint not added");

			// Recent players: people you shared a server with, with a button to add them.
			ctx.runOnClient(mc -> {
				com.stellarclient.social.RecentPlayers.add("Vega_PvP", "play.stellarpvp.net");
				try {
					ClientCommands.getActiveDispatcher().execute("stellar recent", (FabricClientCommandSource) mc.player.connection.getSuggestionsProvider());
				} catch (Exception e) {
					throw new AssertionError("Recent players command failed", e);
				}
			});
			if (!ctx.computeOnClient(mc -> com.stellarclient.chat.StellarChat.HISTORY.stream().anyMatch(l -> l.text().getString().contains("Vega_PvP")
				&& l.text().getString().contains("[+ Friend]")))) {
				throw new AssertionError("Recent players not listed");
			}

			// Chat history length: 150 lines stay at 200, and chat goes back to 100 with the default.
			String history = ctx.computeOnClient(mc -> {
				var chat = mc.gui.hud.getChat();
				var length = com.stellarclient.module.Modules.CHAT.historyLength;
				length.set(200.0);
				for (int i = 0; i < 150; i++) chat.addServerSystemMessage(Component.literal("history line " + i));
				boolean kept = com.stellarclient.chat.ChatTabs.lineCount >= 150;
				length.reset();
				chat.addServerSystemMessage(Component.literal("history end"));
				return kept + " " + com.stellarclient.chat.ChatTabs.lineCount;
			});
			if (!history.equals("true 100")) throw new AssertionError("Chat history length: " + history);
			//? if >=1.21.9 {
			// Player heads: one for a line an online player sent, none for a server line or while Streamer Mode hides names.
			String heads = ctx.computeOnClient(mc -> {
				var chat = mc.gui.hud.getChat();
				var modules = com.stellarclient.module.Modules.CHAT;
				String me = mc.getUser().getName();
				StringBuilder out = new StringBuilder();
				java.util.function.BooleanSupplier headShown = () -> com.stellarclient.chat.StellarChat.HISTORY.peekFirst().text().getSiblings().stream()
					.anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.ObjectContents);
				modules.playerHeads.set(true);
				for (String text : new String[] {"<" + me + "> hello", "[Rank] Tag " + me + ": hello", "Nobody_Here: hello", me + " joined the game"}) {
					chat.addServerSystemMessage(Component.literal(text));
					out.append(headShown.getAsBoolean()).append(' ');
				}
				com.stellarclient.module.Modules.STREAMER.enabled = true;
				chat.addServerSystemMessage(Component.literal("<" + me + "> hidden"));
				out.append(headShown.getAsBoolean());
				com.stellarclient.module.Modules.STREAMER.enabled = false;
				chat.addServerSystemMessage(Component.literal("<" + me + "> a longer line that has to wrap onto a second row, so the head can be checked at the start of the first one only"));
				modules.playerHeads.set(false);
				return out.toString();
			});
			if (!heads.equals("true true false false false")) throw new AssertionError("Player heads in chat: " + heads);
			ctx.waitTicks(20);
			ctx.takeScreenshot("stellar-25-chat-heads");
			//?}

			// Chat tabs: the Private tab shows only whispers.
			ctx.runOnClient(mc -> {
				com.stellarclient.chat.ChatTabs.select(com.stellarclient.chat.ChatTabs.Tab.PRIVATE);
				mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Orion whispers to you: rematch at spawn?"));
				mc.gui.hud.getChat().addClientSystemMessage(Component.literal("<Comet> anyone up for duels"));
			});
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-39-chat-tabs");
			ctx.runOnClient(mc -> com.stellarclient.chat.ChatTabs.select(com.stellarclient.chat.ChatTabs.Tab.ALL));
			// Ctrl+F in chat opens chat search.
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_F, 0, GameTestCompat.CTRL)));
			ctx.waitTick();
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.chat.ChatSearchScreen)) throw new AssertionError("Ctrl+F didn't open chat search: " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen())));
			ctx.runOnClient(mc -> ((com.stellarclient.chat.ChatSearchScreen) mc.gui.screen()).query("gg"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-38-chat-search");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			ctx.runOnClient(mc -> {
				try {
					ClientCommands.getActiveDispatcher().execute("stellar waypoint at 120 64 -340 Meetup",
						(FabricClientCommandSource) mc.player.connection.getSuggestionsProvider());
				} catch (Exception e) {
					throw new AssertionError("Waypoint command failed", e);
				}
			});
			waitFor(ctx, () -> !Waypoints.nearby(net.minecraft.client.Minecraft.getInstance()).isEmpty(), "chat waypoint to be added");
			ctx.runOnClient(Waypoints::clear);

			// Inventory Tools: shulker preview, durability percentages and drop protection.
			world.getServer().runCommand("item replace entity @a hotbar.0 with shulker_box[container=[{slot:0,item:{id:\"diamond_sword\",count:1}},"
				+ "{slot:1,item:{id:\"golden_apple\",count:12}},{slot:4,item:{id:\"ender_pearl\",count:16}},{slot:13,item:{id:\"totem_of_undying\",count:1}},"
				+ "{slot:26,item:{id:\"cooked_beef\",count:48}}]]");
			world.getServer().runCommand("item replace entity @a hotbar.1 with diamond_sword[damage=1200]");
			world.getServer().runCommand("item replace entity @a hotbar.2 with enchanted_book[stored_enchantments={\"minecraft:sharpness\":5,\"minecraft:mending\":1,\"minecraft:unbreaking\":3}]");
			world.getServer().runCommand("item replace entity @a hotbar.3 with potion[potion_contents={potion:\"minecraft:strong_strength\"}]");
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				mc.player.getInventory().setSelectedSlot(0);
			});
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
			ctx.waitTicks(5);
			int[] inv = ctx.computeOnClient(mc -> new int[] {
				(mc.getWindow().getGuiScaledWidth() - 176) / 2, (mc.getWindow().getGuiScaledHeight() - 166) / 2, mc.getWindow().getGuiScale()});
			ctx.getInput().setCursorPos((inv[0] + 16) * inv[2], (inv[1] + 150) * inv[2]);
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-26-shulker-preview");
			ctx.getInput().setCursorPos((inv[0] + 8 + 36 + 8) * inv[2], (inv[1] + 150) * inv[2]);
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-40-enchant-descriptions");
			// Inventory search: Ctrl+F, then type; non-matching items dim.
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_F, 0, GameTestCompat.CTRL)));
			ctx.getInput().typeChars("sharp");
			ctx.waitTicks(3);
			if (ctx.computeOnClient(mc -> !com.stellarclient.inventory.InventorySearch.filtering(mc.gui.screen())
				|| !com.stellarclient.inventory.InventorySearch.matches(mc.player.getInventory().getItem(2))
				|| com.stellarclient.inventory.InventorySearch.matches(mc.player.getInventory().getItem(1)))) {
				throw new AssertionError("Inventory search didn't filter by enchantment");
			}
			ctx.takeScreenshot("stellar-42-inventory-search");
			ctx.setScreen(() -> null);
			if (!ctx.computeOnClient(mc -> mc.player.getInventory().getItem(3).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level),
				mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).stream().anyMatch(c -> c.getString().contains("Melee attacks deal more damage")))) {
				throw new AssertionError("No effect description in the potion tooltip");
			}
			if (!ctx.computeOnClient(mc -> mc.player.getInventory().getItem(1).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level),
				mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).stream().anyMatch(c -> c.getString().startsWith("Durability: 23%")))) {
				throw new AssertionError("No durability line in the sword tooltip");
			}
			if (ctx.computeOnClient(mc -> com.stellarclient.inventory.InventoryTools.allowDrop(mc.player.getInventory().getItem(0)))) {
				throw new AssertionError("Drop protection let a shulker box go on the first press");
			}
			if (!ctx.computeOnClient(mc -> com.stellarclient.inventory.InventoryTools.allowDrop(mc.player.getInventory().getItem(0)))) {
				throw new AssertionError("Drop protection blocked the second press");
			}

			// Hit Color and Kill Effects on a target in front of you.
			ctx.runOnClient(mc -> {
				Modules.HIT_COLOR.setEnabled(true);
				Modules.KILL_EFFECTS.setEnabled(true);
				Modules.HIT_EFFECTS.setEnabled(true);
				Modules.DAMAGE_INDICATORS.setEnabled(true);
				Modules.HIT_EFFECTS.particles.set("Sparks");
				mc.player.setXRot(10);
			});
			world.getServer().runCommand("execute as @p at @s run summon pig ^ ^ ^3 {NoAI:1b}");
			ctx.waitTicks(5);
			world.getServer().runCommand("damage @e[type=pig,limit=1] 1");
			ctx.runOnClient(mc -> {
				var pig = mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, mc.player.getBoundingBox().inflate(8)).getFirst();
				Modules.KILL_EFFECTS.play(mc.level, pig.position().add(1.2, 1, 0), "Supernova");
			});
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-27-hit-color-kill-effect");
			if (ctx.computeOnClient(mc -> Modules.DAMAGE_INDICATORS.showing()) == 0) throw new AssertionError("No damage indicator for the pig");
			// Performance Tweaks: entity render distance and the particle cap.
			String tweaks = ctx.computeOnClient(mc -> {
				var t = Modules.TWEAKS;
				t.setEnabled(true);
				t.entityDistance.set(16.0);
				t.maxParticles.set(250.0);
				var pig = mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, mc.player.getBoundingBox().inflate(8)).getFirst();
				boolean near = t.hides(pig, pig.getX() + 3, pig.getY(), pig.getZ());
				boolean far = t.hides(pig, pig.getX() + 40, pig.getY(), pig.getZ());
				GameTestCompat.clearParticles(mc);
				for (int i = 0; i < 2000; i++) mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, pig.getX(), pig.getY() + 2, pig.getZ(), 0, 0.01, 0);
				return near + " " + far;
			});
			ctx.waitTick();
			String particles = ctx.computeOnClient(mc -> mc.particleEngine.countParticles());
			ctx.runOnClient(mc -> {
				Modules.TWEAKS.entityDistance.set(0.0);
				Modules.TWEAKS.maxParticles.set(0.0);
				Modules.TWEAKS.setEnabled(false);
			});
			if (!tweaks.equals("false true")) throw new AssertionError("Entity render distance wrong: " + tweaks);
			if (Integer.parseInt(particles.substring(particles.lastIndexOf("T ") + 2).trim()) > 300) throw new AssertionError("Particle cap not applied: " + particles);
			world.getServer().runCommand("kill @e[type=pig]");
			// Stellar Practice menu (outside Combat Hub), then a quick fight with a zombie (Insights ignores it).
			int insightsBefore = ctx.computeOnClient(mc -> com.stellarclient.insights.StellarInsights.fights().size());
			ctx.setScreen(() -> new com.stellarclient.practice.PracticeScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-31-practice-menu");
			ctx.setScreen(() -> null);
			world.getServer().runCommand("effect clear @a");
			world.getServer().runCommand("effect give @a minecraft:resistance 60 3 true");
			world.getServer().runCommand("execute at @p run summon zombie ^ ^ ^2 {PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:200d}],Health:200f}");
			waitFor(ctx, () -> {
				var p = net.minecraft.client.Minecraft.getInstance().player;
				return p.getHealth() < p.getMaxHealth() || p.hurtTime > 0;
			}, "the zombie to land a hit", 300);
			// Hit back a few times so Stellar Insights has a fight to report.
			for (int i = 0; i < 10; i++) {
				ctx.runOnClient(mc -> {
					var bots = mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, mc.player.getBoundingBox().inflate(6));
					if (!bots.isEmpty()) {
						mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, bots.getFirst().getEyePosition());
						mc.gameMode.attack(mc.player, bots.getFirst());
						//? if >=26.3 {
						mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
						//?} else
						/*mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, false);*/
					}
				});
				ctx.waitTicks(13);
			}
			world.getServer().runCommand("kill @e[type=zombie]");
			ctx.waitTicks(5);
			// Insights only keeps fights against players: the zombie fight ends (combat times out) without a report.
			ctx.waitTicks(220);
			if (ctx.computeOnClient(mc -> com.stellarclient.insights.StellarInsights.fights().size()) != insightsBefore) {
				throw new AssertionError("Insights recorded a fight against a mob");
			}
			ctx.setScreen(() -> new com.stellarclient.insights.InsightsScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-34-insights");
			ctx.setScreen(() -> null);

			// Stellar Studio: a vanilla screenshot gets Copy / Studio buttons, then the gallery.
			var shotMessage = new java.util.concurrent.atomic.AtomicReference<String>();
			ctx.runOnClient(mc -> net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(),
				message -> mc.execute(() -> {
					shotMessage.set(com.stellarclient.studio.StudioCommands.decorate(message).getString());
					mc.gui.hud.getChat().addClientSystemMessage(message);
				})));
			waitFor(ctx, () -> shotMessage.get() != null, "the screenshot to save");
			if (!shotMessage.get().contains("[Studio]")) throw new AssertionError("No Studio buttons on: " + shotMessage.get());
			ctx.setScreen(() -> new com.stellarclient.studio.StudioScreen(null));
			ctx.waitTicks(40);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-30-studio");
			// The optional watermark lands in the bottom-right corner.
			String mark = ctx.computeOnClient(mc -> {
				try {
					java.io.File tmp = java.io.File.createTempFile("stellar-watermark", ".png");
					try (var img = new com.mojang.blaze3d.platform.NativeImage(400, 200, false)) {
						img.fillRect(0, 0, 400, 200, 0xFF000000);
						img.writeToFile(tmp);
					}
					boolean ok = com.stellarclient.studio.Watermark.apply(tmp);
					try (var in = java.nio.file.Files.newInputStream(tmp.toPath()); var back = com.mojang.blaze3d.platform.NativeImage.read(in)) {
						int corner = 0;
						for (int y = 175; y < 195; y++) for (int x = 375; x < 395; x++) if ((back.getPixel(x, y) & 0xFFFFFF) != 0) corner++;
						int elsewhere = back.getPixel(20, 20) & 0xFFFFFF;
						tmp.delete();
						return ok + " " + corner + " " + elsewhere;
					}
				} catch (java.io.IOException e) {
					return "error " + e;
				}
			});
			if (!mark.startsWith("true ") || mark.endsWith(" 0 0") || !mark.endsWith(" 0")) throw new AssertionError("Watermark: " + mark);

			// The Studio editor: blur and draw on a copy, then save it.
			java.io.File shot = ctx.computeOnClient(mc -> com.stellarclient.studio.Screenshots.list().getFirst());
			ctx.setScreen(() -> new com.stellarclient.studio.StudioEditorScreen(new com.stellarclient.studio.StudioScreen(null), shot));
			ctx.waitTicks(3);
			String edit = ctx.computeOnClient(mc -> {
				var ed = (com.stellarclient.studio.StudioEditorScreen) mc.gui.screen();
				int w = ed.imageWidth(), h = ed.imageHeight();
				ed.blur(w / 10, h / 10, w / 3, h / 4);
				ed.stroke(w * 0.45, h * 0.6, w * 0.8, h * 0.75);
				int painted = ed.pixel((int) (w * 0.6), (int) (h * 0.6 + (h * 0.15) * (0.6 - 0.45) / 0.35));
				ed.crop(w / 20, h / 20, w - w / 20, h - h / 20);
				return w + "x" + h + " -> " + ed.imageWidth() + "x" + ed.imageHeight() + " painted " + Integer.toHexString(painted);
			});
			if (!edit.contains("painted fff87171")) throw new AssertionError("Studio editor: " + edit);
			animate(ctx, 300); // toolkit screens animate on the wall clock
			ctx.takeScreenshot("stellar-44-studio-editor");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_S, 0, GameTestCompat.CTRL)));
			waitFor(ctx, () -> ((com.stellarclient.studio.StudioEditorScreen) net.minecraft.client.Minecraft.getInstance().gui.screen()).lastSaved != null, "the edited copy to save");
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			ctx.waitTicks(3);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.studio.StudioScreen)) throw new AssertionError("Editor didn't return to Studio");
			ctx.setScreen(() -> null);
			ctx.setScreen(() -> new com.stellarclient.stats.StatisticsScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-28-statistics");
			if (ctx.computeOnClient(mc -> com.stellarclient.stats.StellarStats.session().playMs <= 0)) throw new AssertionError("No playtime tracked");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				Modules.HIT_COLOR.setEnabled(false);
				Modules.KILL_EFFECTS.setEnabled(false);
			});

			// 0.8: Stellar Social against a local dev server with bot players (needs Node.js).
			Process bots = startBots();
			if (bots != null) {
				try {
					ctx.runOnClient(mc -> {
						System.setProperty("stellar.social.url", "ws://127.0.0.1:" + BOTS_PORT);
						SocialClient.stop();
						SocialClient.start();
					});
					waitFor(ctx, SocialClient::online, "Stellar Social to connect");
					ctx.runOnClient(mc -> SocialClient.send("friend_add", "name", "Orion"));
					waitFor(ctx, () -> !SocialClient.partyInvites.isEmpty() && !SocialClient.incoming.isEmpty(), "Orion's party invite and Nova's request");
					// Accept through the real client command.
					ctx.runOnClient(mc -> {
						try {
							ClientCommands.getActiveDispatcher().execute("stellar party accept Orion",
								(FabricClientCommandSource) mc.player.connection.getSuggestionsProvider());
						} catch (Exception e) {
							throw new AssertionError("Command failed", e);
						}
					});
					waitFor(ctx, () -> SocialClient.party != null && SocialClient.party.members().size() == 2, "joining Orion's party");
					ctx.runOnClient(mc -> SocialClient.send("party_chat", "text", "queue up, warping in 10"));
					waitFor(ctx, () -> SocialClient.PARTY_CHAT.size() >= 2, "Orion's party chat reply");
					String orion = ctx.computeOnClient(mc -> SocialClient.friendByName("Orion").uuid());
					ctx.runOnClient(mc -> SocialClient.send("dm", "to", orion, "text", "yes! one sec"));
					waitFor(ctx, () -> SocialClient.dms(orion).size() >= 3, "Orion's reply");
					ctx.takeScreenshot("stellar-18-social-hud");
					ctx.setScreen(() -> new SocialScreen(null).show(false, orion));
					ctx.waitTicks(12);
					ctx.takeScreenshot("stellar-19-friends");
					ctx.setScreen(() -> new SocialScreen(null).show(true, null));
					ctx.waitTicks(12);
					ctx.takeScreenshot("stellar-20-party");
					// Accepting Nova's request: the row flashes green and folds away, Nova flies into the list.
					ctx.setScreen(() -> new SocialScreen(null).show(false, orion));
					ctx.waitTicks(12);
					ctx.runOnClient(mc -> ((SocialScreen) mc.gui.screen()).answerForTest(SocialClient.incoming.getFirst().uuid(), true));
					ctx.waitTicks(4);
					ctx.takeScreenshot("stellar-81-friend-accept");
					waitFor(ctx, () -> SocialClient.friendByName("Nova_PvP") != null, "Nova to become a friend");
					ctx.waitTicks(6);
					ctx.takeScreenshot("stellar-82-friend-added");
					ctx.setScreen(() -> null);

					// Stellar Workshop: browse the bots' crosshairs and install one.
					ctx.setScreen(() -> new com.stellarclient.workshop.WorkshopScreen(null).kind(com.stellarclient.workshop.Workshop.Kind.CROSSHAIR));
					waitFor(ctx, () -> com.stellarclient.workshop.Workshop.items.size() >= 3, "Workshop crosshairs");
					ctx.waitTicks(3);
					animate(ctx, 300); // toolkit screens animate on the wall clock
					ctx.takeScreenshot("stellar-35-workshop");
					ctx.runOnClient(mc -> com.stellarclient.workshop.Workshop.install(com.stellarclient.workshop.Workshop.items.stream()
						.filter(i -> i.name().equals("Orion Dot")).findFirst().orElseThrow()));
					waitFor(ctx, () -> Modules.CROSSHAIR.style.get().equals("Dot"), "the Workshop crosshair to install");

					// Stellar Sync: back up, change something, restore it.
					ctx.runOnClient(mc -> com.stellarclient.sync.StellarSync.push(false));
					waitFor(ctx, () -> com.stellarclient.sync.StellarSync.cloudAt > 0, "the Stellar Sync backup");
					ctx.runOnClient(mc -> {
						Modules.CROSSHAIR.style.set("Box");
						com.stellarclient.sync.StellarSync.restore();
					});
					waitFor(ctx, () -> Modules.CROSSHAIR.style.get().equals("Dot"), "Stellar Sync to restore the crosshair");
					ctx.setScreen(() -> new com.stellarclient.sync.SyncScreen(null));
					animate(ctx, 400);
					ctx.takeScreenshot("stellar-36-sync");
					ctx.setScreen(() -> null);
				} finally {
					bots.destroyForcibly();
					ctx.runOnClient(mc -> {
						SocialClient.stop();
						System.clearProperty("stellar.social.url");
					});
				}
			}

			stellarScreens(ctx, world);

			// Leave the saved config as it was, but with the session summary on (it's off on a fresh install).
			ctx.runOnClient(mc -> {
				Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults);
				StellarConfig.save();
				Modules.STATISTICS.summary.set(true);
			});
		}

		// Leaving the world shows the session summary (when switched on).
		ctx.waitTicks(10);
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen)) {
			throw new AssertionError("No session summary after leaving the world");
		}
		animate(ctx, 400);
		ctx.takeScreenshot("stellar-29-session-summary");
		ctx.runOnClient(mc -> Modules.STATISTICS.summary.reset());
		ctx.runOnClient(mc -> mc.gui.screen().onClose());
		ctx.waitTicks(2);

		// The launcher's Practice button: unpack Combat Hub, open it, enter an arena and spawn the bot.
		ctx.runOnClient(com.stellarclient.practice.PracticeWorld::open);
		waitFor(ctx, () -> com.stellarclient.practice.PracticeWorld.inPracticeWorld(net.minecraft.client.Minecraft.getInstance()),
			"Combat Hub to open", 12000);
		ctx.waitTicks(100);
		ctx.takeScreenshot("stellar-33-combat-hub");
		ctx.setScreen(() -> new com.stellarclient.practice.PracticeScreen(null));
		animate(ctx, 400);
		ctx.takeScreenshot("stellar-48-practice-shortcuts");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> com.stellarclient.practice.PracticeWorld.command(mc, "kit 2"));
		ctx.waitTicks(10);
		if (ctx.computeOnClient(mc -> mc.player.getInventory().isEmpty())) throw new AssertionError("/kit 2 gave no gear");
		ctx.runOnClient(mc -> com.stellarclient.practice.PracticeWorld.command(mc, "arena forest"));
		ctx.waitTicks(60);
		ctx.runOnClient(mc -> com.stellarclient.practice.PracticeWorld.command(mc, "spawnbot"));
		waitFor(ctx, () -> {
			var mc = net.minecraft.client.Minecraft.getInstance();
			return mc.level.players().stream().anyMatch(p -> p != mc.player);
		}, "the Combat Hub bot to spawn", 400);
		ctx.waitTicks(60);
		ctx.takeScreenshot("stellar-49-combat-hub-bot");
		ctx.setScreen(com.stellarclient.map.WorldMapScreen::new);
		ctx.waitTicks(5);
		animate(ctx, 300); // toolkit screens animate on the wall clock
		ctx.takeScreenshot("stellar-53-world-map-terrain");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			com.stellarclient.practice.PracticeWorld.command(mc, "removebot");
			mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
		});
		waitFor(ctx, () -> net.minecraft.client.Minecraft.getInstance().getSingleplayerServer() == null, "the practice world to close", 600);
		ctx.waitTicks(20);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
		});
		// Wear a few things so the title screen avatar and the wardrobe preview show cosmetics without a world.
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Wardrobe.toggle(Cosmetic.POLAR_SKY);
			// First launch: Stellar Boost only offers its preset (Apply / No thanks) and changes nothing by itself.
			com.stellarclient.performance.StellarBoost.offered = com.stellarclient.performance.PerformancePreset.COMPETITIVE;
			com.stellarclient.data.Links.setDiscordForTest("https://discord.gg/stellartest");
		});
		String linkCheck = ctx.computeOnClient(mc -> {
			com.google.gson.JsonObject bad = new com.google.gson.JsonObject();
			bad.addProperty("discord", "https://evil.example/discord.gg/x");
			com.stellarclient.data.Links.read(bad);
			boolean rejected = !com.stellarclient.data.Links.hasDiscord();
			com.stellarclient.data.Links.setDiscordForTest("https://discord.gg/stellartest");
			return rejected + " " + com.stellarclient.data.Links.discord();
		});
		if (!linkCheck.equals("true https://discord.gg/stellartest")) throw new AssertionError("Discord link check: " + linkCheck);
		ctx.waitTicks(10);
		titleAndPause(ctx);
		String declined = ctx.computeOnClient(mc -> {
			var before = mc.options.renderDistance().get() + " " + mc.options.framerateLimit().get();
			com.stellarclient.performance.StellarBoost.declineOffer();
			var after = mc.options.renderDistance().get() + " " + mc.options.framerateLimit().get();
			return (com.stellarclient.performance.StellarBoost.offered == null) + " " + before.equals(after);
		});
		if (!declined.equals("true true")) throw new AssertionError("Boost's No thanks: " + declined);
		ctx.runOnClient(mc -> com.stellarclient.performance.StellarBoost.autoTuned = null);
		realInput(ctx);
		ctx.setScreen(() -> new StellarMenuScreen(null));
		ctx.waitTicks(5);
		ctx.takeScreenshot("stellar-69-menu-discord");
		// The Down key (like the down arrow) moves the cards a row at a time, past the category headings.
		ctx.getInput().pressKey(InputConstants.KEY_DOWN);
		ctx.getInput().pressKey(InputConstants.KEY_DOWN);
		ctx.waitTicks(10);
		ctx.takeScreenshot("stellar-70-menu-scrolled");
		ctx.runOnClient(mc -> com.stellarclient.data.Links.setDiscordForTest(null));
		ctx.setScreen(() -> new WardrobeScreen(null).slot(Cosmetic.Slot.CAPE).spin(160));
		ctx.waitTicks(10);
		ctx.takeScreenshot("stellar-68-wardrobe-no-world");
		ctx.runOnClient(mc -> Wardrobe.clear());
		uiKit(ctx, "title");
		// The test runner wants to end on Minecraft's own title screen, so switch the Stellar one off for the finish.
		ctx.runOnClient(mc -> com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		ctx.waitTicks(2);
	}

	/**
	 * The UI toolkit demo ({@code /stellar uidemo}): every widget, then the overlays one at a time, the
	 * fallback shapes, and (on the title screen) two more window sizes. Screenshots: stellar-90-ui-kit-*.
	 */
	private static void uiKit(ClientGameTestContext ctx, String where) {
		String p = "stellar-90-ui-kit-" + where;
		ctx.setScreen(com.stellarclient.ui.demo.UiDemoScreen::new);
		animate(ctx, 600);
		ctx.takeScreenshot(p);
		boolean ok = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.ui.demo.UiDemoScreen);
		if (!ok) throw new AssertionError("The UI demo screen did not open");
		// Tooltip: rest the mouse on the heart button.
		double[] at = ctx.computeOnClient(mc -> {
			com.stellarclient.ui.demo.UiDemoScreen d = (com.stellarclient.ui.demo.UiDemoScreen) mc.gui.screen();
			float[] c = d.centreOf(d.heart);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		animate(ctx, 700);
		ctx.takeScreenshot(p + "-tooltip");
		ctx.getInput().setCursorPos(2, 2);
		demo(ctx, d -> d.showModal());
		animate(ctx, 400);
		ctx.takeScreenshot(p + "-modal");
		demo(ctx, d -> d.closeOverlays());
		animate(ctx, 300);
		demo(ctx, d -> d.reveal(d.swatch));
		animate(ctx, 100);
		demo(ctx, d -> d.openColorPicker());
		animate(ctx, 400);
		ctx.takeScreenshot(p + "-colorpicker");
		demo(ctx, d -> d.closeOverlays());
		animate(ctx, 300);
		demo(ctx, d -> d.reveal(d.dropdown));
		animate(ctx, 100);
		demo(ctx, d -> d.openDropdown());
		animate(ctx, 400);
		ctx.takeScreenshot(p + "-dropdown");
		demo(ctx, d -> d.closeOverlays());
		demo(ctx, d -> d.reveal(d.firstCard));
		animate(ctx, 300);
		ctx.takeScreenshot(p + "-cards");
		demo(ctx, d -> d.showToast());
		demo(ctx, d -> d.scrollDemo(10000));
		animate(ctx, 900);
		ctx.takeScreenshot(p + "-scrolled-toast");
		demo(ctx, d -> d.scrollDemo(0));
		ctx.runOnClient(mc -> Modules.SETTINGS.smoothShapes.set(false));
		animate(ctx, 300);
		ctx.takeScreenshot(p + "-fallback");
		ctx.runOnClient(mc -> Modules.SETTINGS.smoothShapes.set(true));
		// Vanilla 26.3 loses the Vulkan device when the game test resizes the window, so only resize on OpenGL.
		if (where.equals("title") && !"vulkan".equals(System.getProperty("stellar.graphicsBackend"))) {
			ctx.getInput().resizeWindow(1280, 720);
			animate(ctx, 500);
			ctx.takeScreenshot(p + "-1280x720");
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(1920, 1080);
			animate(ctx, 500);
			ctx.takeScreenshot(p + "-1080p-scale3");
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(0);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(854, 480);
			animate(ctx, 200);
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	/**
	 * Server HUD: a sidebar scoreboard, a boss bar and a title made with server commands, first as Minecraft draws
	 * them, then moved, resized, numbers hidden, hidden, shown again with a key, in the HUD editor, the Tab list
	 * with ping in ms, and toasts hidden. Screenshots: stellar-95-serverhud-*.
	 */
	private static void serverHud(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var sb = com.stellarclient.serverhud.ServerHud.SCOREBOARD;
		var boss = com.stellarclient.serverhud.ServerHud.BOSS_BAR;
		var titles = com.stellarclient.serverhud.ServerHud.TITLES;
		var tab = com.stellarclient.serverhud.ServerHud.TAB_LIST;
		var toasts = com.stellarclient.serverhud.ServerHud.TOASTS;
		var minimap = Modules.byId("minimap");
		boolean minimapWas = minimap != null && minimap.enabled;
		ctx.runOnClient(mc -> {
			for (var m : List.of(sb, boss, titles, tab, toasts)) m.resetToDefaults();
			if (minimap != null) minimap.setEnabled(false); // it sits where Minecraft puts the scoreboard
			mc.gui.toastManager().clear();
		});
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("scoreboard objectives add stellar dummy \"Stellar Duels\"");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar stellar");
		world.getServer().runCommand("scoreboard players set Orion stellar 12");
		world.getServer().runCommand("scoreboard players set Nova stellar 7");
		world.getServer().runCommand("scoreboard players set Vega stellar 3");
		world.getServer().runCommand("scoreboard players set @a stellar 1500");
		world.getServer().runCommand("bossbar add stellar:test \"Stellar Boss\"");
		world.getServer().runCommand("bossbar set stellar:test players @a");
		world.getServer().runCommand("bossbar set stellar:test color purple");
		world.getServer().runCommand("bossbar set stellar:test value 60");
		world.getServer().runCommand("title @a times 0 1200 0");
		world.getServer().runCommand("title @a subtitle \"Round 1\"");
		world.getServer().runCommand("title @a title \"FIGHT!\"");
		ctx.waitTicks(10);
		animate(ctx, 200);

		// 1. Minecraft's places: the scoreboard against the right edge, the boss bar centred at the top.
		String vanilla = ctx.computeOnClient(mc -> {
			int w = mc.getWindow().getGuiScaledWidth();
			if (!sb.shouldRender(mc) || !boss.shouldRender(mc)) return "nothing to show: scoreboard " + sb.shouldRender(mc) + ", boss " + boss.shouldRender(mc);
			if (!sb.atVanillaPlace() || sb.screenLeft(mc, w) + sb.screenWidth(mc) != w - 1) return "scoreboard not at Minecraft's place: " + sb.screenLeft(mc, w);
			if (boss.screenLeft(mc, w) != (w - 182) / 2 || boss.screenTop(mc, mc.getWindow().getGuiScaledHeight()) != 3) return "boss bar not at Minecraft's place";
			return "ok";
		});
		if (!vanilla.equals("ok")) throw new AssertionError("Server HUD defaults: " + vanilla);
		ctx.takeScreenshot("stellar-95-serverhud-default");

		// 2. Customised: scoreboard moved left, 1.5x, no red numbers, darker; boss bar moved and smaller; titles at half size.
		int[] widths = ctx.computeOnClient(mc -> {
			int before = sb.unscaledWidth(mc);
			int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
			sb.hideNumbers.set(true);
			sb.backgroundOpacity.set(100.0);
			sb.scale.set(1.5);
			sb.moveTo(mc, 160, 40, w, h);
			boss.scale.set(0.75);
			boss.moveTo(mc, 6, h - 40, w, h);
			titles.scale.set(0.5);
			return new int[] {before, sb.unscaledWidth(mc), sb.screenLeft(mc, w), sb.screenTop(mc, h), boss.screenLeft(mc, w)};
		});
		if (widths[1] >= widths[0]) throw new AssertionError("Hiding the numbers didn't narrow the scoreboard: " + widths[0] + " -> " + widths[1]);
		if (widths[2] != 160 || widths[3] != 40 || widths[4] != 6) throw new AssertionError("Server HUD didn't move: " + java.util.Arrays.toString(widths));
		if (ctx.computeOnClient(mc -> sb.atVanillaPlace() || boss.atVanillaPlace())) throw new AssertionError("Moved elements still at Minecraft's place");
		animate(ctx, 150);
		ctx.takeScreenshot("stellar-95-serverhud-custom");

		// 3. Hidden, then the scoreboard comes back with its key (numpad 7 here) through the real keyboard.
		ctx.runOnClient(mc -> {
			sb.setEnabled(false);
			boss.setEnabled(false);
			titles.setEnabled(false);
		});
		animate(ctx, 150);
		ctx.takeScreenshot("stellar-95-serverhud-hidden");
		ctx.runOnClient(mc -> sb.bind().setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_NUMPAD7)));
		ctx.getInput().pressKey(InputConstants.KEY_NUMPAD7);
		ctx.waitTicks(3);
		if (!ctx.computeOnClient(mc -> sb.enabled)) throw new AssertionError("The scoreboard key didn't show it again");
		ctx.getInput().pressKey(InputConstants.KEY_NUMPAD7);
		ctx.waitTicks(3);
		if (ctx.computeOnClient(mc -> sb.enabled)) throw new AssertionError("The scoreboard key didn't hide it");
		ctx.getInput().pressKey(InputConstants.KEY_NUMPAD7);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			sb.bind().setKey(InputConstants.UNKNOWN);
			boss.setEnabled(true);
			titles.setEnabled(true);
		});

		// 4. The HUD editor shows both as elements; Reset puts the scoreboard back in Minecraft's place.
		ctx.setScreen(() -> new HudEditorScreen(null, sb));
		animate(ctx, 500);
		ctx.takeScreenshot("stellar-95-serverhud-editor");
		ctx.runOnClient(mc -> {
			sb.resetPosition();
			sb.scale.reset();
		});
		if (!ctx.computeOnClient(mc -> sb.atVanillaPlace())) throw new AssertionError("Reset didn't return the scoreboard to Minecraft's place");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);

		// 5. Tab list: Minecraft's bars, then ping in ms, no heads, bigger.
		world.getServer().runCommand("scoreboard objectives setdisplay list stellar");
		ctx.getInput().holdKey(InputConstants.KEY_TAB);
		animate(ctx, 150);
		ctx.takeScreenshot("stellar-95-serverhud-tab");
		ctx.runOnClient(mc -> {
			tab.setEnabled(true);
			tab.heads.set(false);
			tab.scale.set(1.5);
		});
		animate(ctx, 150);
		ctx.takeScreenshot("stellar-95-serverhud-tab-custom");
		ctx.getInput().releaseKey(InputConstants.KEY_TAB);
		if (!ctx.computeOnClient(mc -> tab.numbers() && !tab.showHeads(true))) throw new AssertionError("Tab list options not on");

		// 6. Toasts: an advancement and a recipe toast are dropped while hidden, and show again once allowed.
		ctx.runOnClient(mc -> {
			toasts.setEnabled(true);
			mc.gui.toastManager().clear();
		});
		world.getServer().runCommand("advancement grant @a only minecraft:story/mine_stone");
		world.getServer().runCommand("recipe give @a minecraft:diamond_sword");
		ctx.waitTicks(10);
		animate(ctx, 300);
		ctx.takeScreenshot("stellar-95-serverhud-toast-hidden");
		String hiddenToasts = ctx.computeOnClient(mc -> {
			var tm = mc.gui.toastManager();
			return (tm.getToast(net.minecraft.client.gui.components.toasts.AdvancementToast.class, net.minecraft.client.gui.components.toasts.Toast.NO_TOKEN) != null ? "advancement " : "")
				+ (tm.getToast(net.minecraft.client.gui.components.toasts.RecipeToast.class, net.minecraft.client.gui.components.toasts.Toast.NO_TOKEN) != null ? "recipe" : "");
		});
		if (!hiddenToasts.isEmpty()) throw new AssertionError("Toasts showed while hidden: " + hiddenToasts);
		ctx.runOnClient(mc -> toasts.setEnabled(false));
		world.getServer().runCommand("advancement grant @a only minecraft:story/upgrade_tools");
		ctx.waitTicks(10);
		animate(ctx, 600);
		boolean shown = ctx.computeOnClient(mc -> mc.gui.toastManager()
			.getToast(net.minecraft.client.gui.components.toasts.AdvancementToast.class, net.minecraft.client.gui.components.toasts.Toast.NO_TOKEN) != null);
		ctx.takeScreenshot("stellar-95-serverhud-toast");
		if (!shown) throw new AssertionError("An advancement toast didn't show with Toasts off");

		// Clean up.
		world.getServer().runCommand("title @a clear");
		world.getServer().runCommand("bossbar remove stellar:test");
		world.getServer().runCommand("scoreboard objectives remove stellar");
		ctx.runOnClient(mc -> {
			for (var m : List.of(sb, boss, titles, tab, toasts)) m.resetToDefaults();
			if (minimap != null) minimap.setEnabled(minimapWas);
			mc.gui.toastManager().clear();
		});
		ctx.waitTicks(2);
	}

	/**
	 * The Feather-style Stellar screens: wardrobe, social, profiles and every other Stellar screen, each
	 * with its main states, plus a small window and 1080p. Screenshots: stellar-94-*.
	 * {@code STELLAR_SCREENS=wardrobe,social} runs only the named sections (all when unset).
	 */
	private static void stellarScreens(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String only = System.getenv("STELLAR_SCREENS");
		java.util.function.Predicate<String> want = s -> only == null || only.isBlank() || java.util.Arrays.asList(only.split(",")).contains(s);
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		if (want.test("loading")) {
			// Startup look: the window title, and the loading screen (shown on a resource reload) in Stellar's colours.
			String title = ctx.computeOnClient(mc -> {
				try {
					java.lang.reflect.Method m = net.minecraft.client.Minecraft.class.getDeclaredMethod("createTitle");
					m.setAccessible(true);
					return (String) m.invoke(mc);
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
			});
			if (!title.startsWith("Stellar Client ")) throw new AssertionError("Window title doesn't start with Stellar Client: " + title);
			// Medal and other clip recorders find the game by the word Minecraft in the title.
			if (!title.contains("Minecraft")) throw new AssertionError("Window title lost the word Minecraft (Medal won't see the game): " + title);
			ctx.runOnClient(mc -> mc.reloadResourcePacks());
			ctx.waitTicks(1);
			ctx.takeScreenshot("stellar-90-loading");
			for (int i = 0; i < 600 && ctx.computeOnClient(mc -> mc.gui.overlay() != null); i++) ctx.waitTicks(1);
			if (ctx.computeOnClient(mc -> mc.gui.overlay() != null)) throw new AssertionError("The loading screen never went away");
		}
		if (want.test("wardrobe")) {
			// Wardrobe: the capes tab, a rarity filter, search, hover try-on, preview, the equip moment, 1080p.
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.ABYSS);
			});
			ctx.setScreen(() -> new WardrobeScreen(new StellarMenuScreen(null)).slot(Cosmetic.Slot.CAPE).spin(160));
			animate(ctx, 600);
			ctx.takeScreenshot("stellar-94-wardrobe");
			float[] koi = ctx.computeOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).tileCentre(Cosmetic.KOI));
			if (koi == null) throw new AssertionError("Koi has no tile in the wardrobe");
			int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
			ctx.getInput().setCursorPos(koi[0] * scale, koi[1] * scale);
			animate(ctx, 600);
			ctx.takeScreenshot("stellar-94-wardrobe-hover");
			ctx.getInput().setCursorPos(2, 2);
			ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).previewForTest(Cosmetic.RED_TIDE));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-wardrobe-preview");
			ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).equipForTest(Cosmetic.RED_TIDE));
			animate(ctx, 250);
			ctx.takeScreenshot("stellar-94-wardrobe-equip");
			if (!ctx.computeOnClient(mc -> Wardrobe.isEquipped(Cosmetic.RED_TIDE) && !Wardrobe.isEquipped(Cosmetic.ABYSS))) throw new AssertionError("Equip didn't swap Abyss for Red Tide");
			animate(ctx, 1800);
			ctx.takeScreenshot("stellar-94-wardrobe-equipped");
			ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).rarityForTest("Legendary"));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-wardrobe-legendary");
			ctx.runOnClient(mc -> {
				WardrobeScreen w = (WardrobeScreen) mc.gui.screen();
				w.rarityForTest("All rarities");
				w.searchForTest("moon");
			});
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-wardrobe-search");
			ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).searchForTest("zzz"));
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-94-wardrobe-empty");
			if (resize) {
				ctx.runOnClient(mc -> ((WardrobeScreen) mc.gui.screen()).searchForTest(""));
				ctx.getInput().resizeWindow(1920, 1080);
				animate(ctx, 600);
				ctx.takeScreenshot("stellar-94-wardrobe-1080p");
				ctx.getInput().resizeWindow(854, 480);
				animate(ctx, 200);
			}
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen)) throw new AssertionError("Wardrobe Back didn't return to its parent");
			ctx.runOnClient(mc -> Wardrobe.clear());
			ctx.setScreen(() -> null);
		}
		if (want.test("profiles")) {
			// Profiles: a list with an active and a linked profile, typing a name, presets, delete confirm, empty state.
			ctx.runOnClient(mc -> {
				Profiles.saveCurrent("Bedwars");
				Profiles.saveCurrent("Practice");
				Profiles.toggleLink("Practice", Profiles.SINGLEPLAYER);
			});
			ctx.setScreen(() -> new ProfilesScreen(null));
			animate(ctx, 500);
			ctx.getInput().typeChars("Ranked 1v1");
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-profiles");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			animate(ctx, 400);
			if (ctx.computeOnClient(mc -> Profiles.get("Ranked 1v1")) == null) throw new AssertionError("Enter didn't save the typed profile");
			ctx.takeScreenshot("stellar-94-profiles-saved");
			ctx.runOnClient(mc -> ((ProfilesScreen) mc.gui.screen()).confirmDeleteForTest("Bedwars"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-profiles-delete");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof ProfilesScreen && Profiles.get("Bedwars") != null)) throw new AssertionError("Esc on the delete dialog should keep the profile and the screen");
			ctx.runOnClient(mc -> ((ProfilesScreen) mc.gui.screen()).presets(true));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-profiles-presets");
			ctx.runOnClient(mc -> {
				for (String n : List.of("Bedwars", "Practice", "Ranked 1v1")) Profiles.delete(n);
			});
			ctx.setScreen(() -> new ProfilesScreen(null));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-profiles-empty");
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.setScreen(() -> null);
		}
		if (want.test("configs")) {
			// Configs: save the current setup, change things, apply it back, share-code round trip, the public
			// catalogue and a public config's details, download + apply, then the button on Minecraft's Options.
			ctx.runOnClient(mc -> {
				for (var c : com.stellarclient.configs.Configs.list()) com.stellarclient.configs.Configs.delete(c.name());
				mc.options.fov().set(70);
				mc.options.sensitivity().set(0.5);
				mc.options.keyDrop.setKey(InputConstants.getKey("key.keyboard.q"));
				net.minecraft.client.KeyMapping.resetMapping();
			});
			ctx.setScreen(() -> new com.stellarclient.configs.ConfigsScreen(null));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-95-configs-empty");
			ctx.getInput().typeChars("Hypixel");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			animate(ctx, 400);
			if (ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.get("Hypixel")) == null) throw new AssertionError("Enter didn't save the typed config");
			if (ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.get("Hypixel").parts().size()) != 4) throw new AssertionError("A new config should hold all four parts");
			// Change the setup, then apply the config: everything comes back, and the changed setup is the backup.
			ctx.runOnClient(mc -> {
				mc.options.fov().set(100);
				mc.options.sensitivity().set(0.8);
				mc.options.keyDrop.setKey(InputConstants.getKey("key.keyboard.r"));
				net.minecraft.client.KeyMapping.resetMapping();
				Modules.NO_FOG.setEnabled(!Modules.NO_FOG.enabled);
			});
			boolean fogBefore = ctx.computeOnClient(mc -> Modules.NO_FOG.enabled);
			ctx.runOnClient(mc -> ((com.stellarclient.configs.ConfigsScreen) mc.gui.screen()).confirmApplyForTest("Hypixel"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-95-configs-apply");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.configs.ConfigsScreen && mc.options.fov().get() == 100)) throw new AssertionError("Esc on the apply dialog should change nothing");
			ctx.runOnClient(mc -> com.stellarclient.configs.Configs.apply(com.stellarclient.configs.Configs.get("Hypixel")));
			ctx.waitTicks(5);
			String applied = ctx.computeOnClient(mc -> mc.options.fov().get() + " " + mc.options.sensitivity().get() + " " + mc.options.keyDrop.saveString() + " " + Modules.NO_FOG.enabled);
			if (!applied.equals("70 0.5 key.keyboard.q " + !fogBefore)) throw new AssertionError("Applying the config gave " + applied);
			if (ctx.computeOnClient(mc -> {
				var b = com.stellarclient.configs.Configs.get(com.stellarclient.configs.Configs.BACKUP);
				return b == null ? -1 : b.data().getAsJsonObject("game").get("fov").getAsInt();
			}) != 100) throw new AssertionError("The backup should hold the setup from before the apply");
			// Share code round trip.
			String code = ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.exportCode(com.stellarclient.configs.Configs.get("Hypixel")));
			if (!code.startsWith(com.stellarclient.configs.Configs.CODE_PREFIX)) throw new AssertionError("Bad share code " + code);
			var imported = ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.importCode(code));
			if (imported == null || !imported.name().equals("Hypixel 2") || imported.parts().size() != 4) throw new AssertionError("Share code didn't import as Hypixel 2");
			if (ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.importCode("not a code")) != null) throw new AssertionError("Junk imported as a config");
			ctx.setScreen(() -> new com.stellarclient.configs.ConfigsScreen(null));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-95-configs-mine");
			// Public configs: the catalogue, one config's details, download, apply now.
			int count = ctx.computeOnClient(mc -> com.stellarclient.configs.PublicConfigs.all().size());
			if (count < 4) throw new AssertionError("Public configs should list at least four players, has " + count);
			ctx.runOnClient(mc -> ((com.stellarclient.configs.ConfigsScreen) mc.gui.screen()).showPublic(null));
			animate(ctx, 600);
			ctx.takeScreenshot("stellar-95-configs-public");
			String first = ctx.computeOnClient(mc -> com.stellarclient.configs.PublicConfigs.all().get(0).id());
			ctx.runOnClient(mc -> ((com.stellarclient.configs.ConfigsScreen) mc.gui.screen()).showPublic(first));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-95-configs-detail");
			ctx.runOnClient(mc -> ((com.stellarclient.configs.ConfigsScreen) mc.gui.screen()).downloadForTest(first, false));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-95-configs-downloaded");
			String from = ctx.computeOnClient(mc -> com.stellarclient.configs.PublicConfigs.byId(first).name());
			var saved = ctx.computeOnClient(mc -> com.stellarclient.configs.Configs.list().stream().filter(c -> from.equals(c.from())).findFirst().orElse(null));
			if (saved == null) throw new AssertionError("Download didn't save the public config");
			ctx.runOnClient(mc -> com.stellarclient.configs.Configs.apply(saved));
			ctx.waitTicks(10);
			String wantFov = ctx.computeOnClient(mc -> {
				var g = com.stellarclient.configs.PublicConfigs.byId(first).game();
				return g.has("fov") ? String.valueOf(g.get("fov").getAsInt()) : String.valueOf(mc.options.fov().get());
			});
			if (!ctx.computeOnClient(mc -> String.valueOf(mc.options.fov().get())).equals(wantFov)) throw new AssertionError("Applying a public config didn't set its FOV " + wantFov);
			// Every public config reads: names, a source, a settings value or a keybind.
			String bad = ctx.computeOnClient(mc -> {
				for (var pc : com.stellarclient.configs.PublicConfigs.all()) {
					if (pc.sources().isEmpty()) return pc.id() + " has no source";
					if (pc.game().size() == 0 && pc.keybinds().size() == 0 && pc.packs().isEmpty()) return pc.id() + " is empty";
					for (var e : pc.keybinds().entrySet()) {
						if (net.minecraft.client.KeyMapping.get(e.getKey()) == null) return pc.id() + " binds unknown action " + e.getKey();
						if (InputConstants.getKey(e.getValue().getAsString()) == InputConstants.UNKNOWN && !"key.keyboard.unknown".equals(e.getValue().getAsString())) return pc.id() + " uses unknown key " + e.getValue();
					}
				}
				return null;
			});
			if (bad != null) throw new AssertionError("Public config problem: " + bad);
			// Back to the setup from before the public config.
			ctx.runOnClient(mc -> com.stellarclient.configs.Configs.apply(com.stellarclient.configs.Configs.get(com.stellarclient.configs.Configs.BACKUP)));
			ctx.waitTicks(10);
			if (ctx.computeOnClient(mc -> mc.options.fov().get()) != 70) throw new AssertionError("Applying the backup didn't undo the public config");
			// Minecraft's own Options screen has the Stellar Configs button, and it opens the screen.
			ctx.setScreen(() -> com.stellarclient.compat.Screens.options(null));
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-95-configs-options-button");
			float[] cfgButton = ctx.computeOnClient(mc -> {
				for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen())) {
					if (w.getMessage().getString().equals("Stellar Configs")) return new float[] {w.getX() + w.getWidth() / 2f, w.getY() + w.getHeight() / 2f};
				}
				return null;
			});
			if (cfgButton == null) throw new AssertionError("Minecraft's Options screen has no Stellar Configs button");
			clickAt(ctx, cfgButton[0], cfgButton[1]);
			ctx.waitTicks(3);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.configs.ConfigsScreen)) throw new AssertionError("Stellar Configs on the Options screen didn't open Configs");
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen)) throw new AssertionError("Configs Back didn't return to Options");
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> {
				for (var c : com.stellarclient.configs.Configs.list()) com.stellarclient.configs.Configs.delete(c.name());
				Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults);
			});
			ctx.setScreen(() -> null);
		}
		if (want.test("pvpstyles")) {
			pvpStyles(ctx, resize);
		}
		if (want.test("social")) {
			// Social against the local dev server: friends with a request, a conversation, party invite, party chat,
			// accepting a request, 1080p, then the offline card.
			Process bots = startBots();
			if (bots != null) {
				try {
					ctx.runOnClient(mc -> {
						System.setProperty("stellar.social.url", "ws://127.0.0.1:" + BOTS_PORT);
						SocialClient.stop();
						SocialClient.start();
					});
					waitFor(ctx, SocialClient::online, "Stellar Social to connect");
					ctx.runOnClient(mc -> SocialClient.send("friend_add", "name", "Orion"));
					waitFor(ctx, () -> !SocialClient.partyInvites.isEmpty() && !SocialClient.incoming.isEmpty() && SocialClient.friendByName("Orion") != null,
						"Orion's party invite and Nova's request");
					String orion = ctx.computeOnClient(mc -> SocialClient.friendByName("Orion").uuid());
					ctx.setScreen(() -> new SocialScreen(null).show(false, null));
					animate(ctx, 600);
					ctx.takeScreenshot("stellar-94-social-friends");
					ctx.runOnClient(mc -> SocialClient.send("dm", "to", orion, "text", "gg! want to queue bedwars after this?"));
					waitFor(ctx, () -> SocialClient.dms(orion).stream().filter(l -> !l.mine()).count() >= 2, "Orion's reply");
					ctx.setScreen(() -> new SocialScreen(null).show(false, orion));
					animate(ctx, 600);
					ctx.takeScreenshot("stellar-94-social-chat");
					ctx.setScreen(() -> new SocialScreen(null).show(true, null));
					animate(ctx, 600);
					ctx.takeScreenshot("stellar-94-social-party-invite");
					ctx.runOnClient(mc -> SocialClient.send("party_accept", "id", SocialClient.partyInvites.getFirst().id()));
					waitFor(ctx, () -> SocialClient.party != null && SocialClient.party.members().size() == 2, "joining Orion's party");
					ctx.runOnClient(mc -> SocialClient.send("party_chat", "text", "queue up, warping in 10"));
					waitFor(ctx, () -> SocialClient.PARTY_CHAT.size() >= 2, "Orion's party chat reply");
					animate(ctx, 600);
					ctx.takeScreenshot("stellar-94-social-party");
					ctx.setScreen(() -> new SocialScreen(null).show(false, orion));
					animate(ctx, 500);
					ctx.runOnClient(mc -> ((SocialScreen) mc.gui.screen()).answerForTest(SocialClient.incoming.getFirst().uuid(), true));
					animate(ctx, 150);
					ctx.takeScreenshot("stellar-94-social-accept");
					waitFor(ctx, () -> SocialClient.friendByName("Nova_PvP") != null, "Nova to become a friend");
					animate(ctx, 700);
					ctx.takeScreenshot("stellar-94-social-accepted");
					if (resize) {
						ctx.getInput().resizeWindow(1920, 1080);
						animate(ctx, 500);
						ctx.takeScreenshot("stellar-94-social-1080p");
						ctx.getInput().resizeWindow(854, 480);
						animate(ctx, 200);
					}
					ctx.runOnClient(mc -> SocialClient.send("party_leave"));
					ctx.setScreen(() -> null);
				} finally {
					bots.destroyForcibly();
					ctx.runOnClient(mc -> SocialClient.stop());
				}
			}
			// Offline: a server that can't be reached, then Social not configured at all.
			ctx.runOnClient(mc -> {
				System.setProperty("stellar.social.url", "ws://127.0.0.1:1");
				SocialClient.stop();
				SocialClient.start();
			});
			waitFor(ctx, () -> SocialClient.status() == SocialClient.Status.OFFLINE, "Social to report it can't connect");
			ctx.setScreen(() -> new SocialScreen(null));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-social-offline");
			// Switched off in the launcher (-Dstellar.social.disabled=true): never connects, and says so.
			String launcherOff = ctx.computeOnClient(mc -> {
				System.setProperty("stellar.social.disabled", "true");
				SocialClient.stop();
				SocialClient.start();
				return SocialClient.status() + " " + SocialClient.online();
			});
			if (!launcherOff.equals("DISABLED false")) throw new AssertionError("Social switched off in the launcher: " + launcherOff);
			ctx.setScreen(() -> new SocialScreen(null));
			animate(ctx, 500);
			ctx.takeScreenshot("stellar-94-social-launcher-off");
			ctx.waitTicks(80);
			if (ctx.computeOnClient(mc -> SocialClient.status()) != SocialClient.Status.DISABLED) throw new AssertionError("Social tried to connect while switched off");
			ctx.runOnClient(mc -> System.clearProperty("stellar.social.disabled"));
			ctx.runOnClient(mc -> {
				SocialClient.stop();
				System.clearProperty("stellar.social.url");
			});
			ctx.setScreen(() -> null);
		}
		if (want.test("stats")) {
			// Statistics: session, all-time (week chart, most played, reset confirm), Back returns to the parent, and 1080p.
			ctx.setScreen(() -> new com.stellarclient.stats.StatisticsScreen(new StellarMenuScreen(null)));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-stats");
			ctx.runOnClient(mc -> ((com.stellarclient.stats.StatisticsScreen) mc.gui.screen()).allTime(true));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-stats-alltime");
			ctx.runOnClient(mc -> ((com.stellarclient.stats.StatisticsScreen) mc.gui.screen()).confirmReset());
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-94-stats-reset");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 250);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.stats.StatisticsScreen)) throw new AssertionError("Esc on the reset dialog closed the statistics screen");
			if (!"vulkan".equals(System.getProperty("stellar.graphicsBackend"))) {
				ctx.getInput().resizeWindow(1920, 1080);
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-stats-1080p");
				ctx.getInput().resizeWindow(854, 480);
				animate(ctx, 200);
			}
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen)) throw new AssertionError("Statistics Back didn't return to its parent");
			ctx.setScreen(() -> null);
		}
		if (want.test("session")) {
			// The summary shown after leaving a world, with a made-up session so every tile has a value.
			com.stellarclient.stats.StatBlock s = new com.stellarclient.stats.StatBlock();
			s.kills = 14;
			s.deaths = 5;
			s.hits = 212;
			s.attacks = 268;
			s.longestCombo = 9;
			s.highestStreak = 6;
			s.playMs = 47 * 60_000L + 12_000L;
			s.distance = 3812;
			s.fpsSum = 240L * 100;
			s.fpsSamples = 100;
			s.pingSum = 38L * 100;
			s.pingSamples = 100;
			ctx.setScreen(() -> new com.stellarclient.stats.SessionSummaryScreen(null, s));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-session");
			ctx.setScreen(() -> null);
		}
		if (want.test("insights")) {
			// Report and replay. Without a recorded fight (quick mode), shoot the empty state and add two made-up fights.
			List<com.stellarclient.insights.Fight> added = new java.util.ArrayList<>();
			if (ctx.computeOnClient(mc -> com.stellarclient.insights.StellarInsights.fights().isEmpty())) {
				ctx.setScreen(() -> new com.stellarclient.insights.InsightsScreen(null));
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-insights-empty");
				ctx.runOnClient(mc -> {
					for (int k = 0; k < 2; k++) {
						com.stellarclient.insights.Fight f = new com.stellarclient.insights.Fight();
						f.startedAt = System.currentTimeMillis() - (k + 1) * 600_000L;
						f.durationMs = 18_000 + k * 6_000;
						f.opponent = k == 0 ? "Orion" : "Nova_PvP";
						f.result = k == 0 ? "win" : "loss";
						f.hits = 23 - k * 8;
						f.attacks = 30;
						f.swings = 34;
						f.crits = 6 - k * 3;
						f.longestCombo = 7 - k * 3;
						f.combosLost = 1 + k * 2;
						f.damageDealt = 31 - k * 10;
						f.damageTaken = 14 + k * 12;
						f.hotbarSwitches = 9;
						for (int t = 0; t < f.durationMs; t += 200) {
							double a = t / 1400.0;
							f.frames.add(new float[] {t, (float) (Math.cos(a) * 3 + t / 4000.0), (float) (Math.sin(a) * 3), (float) Math.toDegrees(a) + 90,
								(float) (Math.cos(a + 2.6) * 2.4), (float) (Math.sin(a + 2.6) * 2.4 + 0.5)});
							if (t % 800 == 0) {
								com.stellarclient.insights.Fight.Event e = new com.stellarclient.insights.Fight.Event();
								e.t = t;
								e.type = t % 4000 == 0 ? "crit" : t % 2400 == 0 ? "hurt" : t % 5600 == 0 ? "combo_lost" : "hit";
								f.events.add(e);
							}
						}
						com.stellarclient.insights.StellarInsights.fights().add(f);
						added.add(f);
					}
				});
			}
			try {
				ctx.setScreen(() -> new com.stellarclient.insights.InsightsScreen(null));
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-insights");
				ctx.setScreen(() -> new com.stellarclient.insights.InsightsScreen(null)
					.showReplay(com.stellarclient.insights.StellarInsights.fights().getFirst().durationMs * 0.6));
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-insights-replay");
				ctx.setScreen(() -> null);
			} finally {
				ctx.runOnClient(mc -> com.stellarclient.insights.StellarInsights.fights().removeAll(added));
			}
		}
		if (want.test("practice")) {
			// Outside Combat Hub: the intro, the reset confirmation, then the in-hub shortcuts (previewed).
			ctx.setScreen(() -> new com.stellarclient.practice.PracticeScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-practice");
			ctx.runOnClient(mc -> ((com.stellarclient.practice.PracticeScreen) mc.gui.screen()).confirmReset());
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-94-practice-reset");
			ctx.setScreen(() -> new com.stellarclient.practice.PracticeScreen(null).previewShortcuts());
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-practice-hub");
			ctx.setScreen(() -> null);
		}
		if (want.test("boost")) {
			// The main view, then the results view with a made-up before/after (the real run is stellar-21/22).
			ctx.setScreen(() -> new com.stellarclient.performance.BoostScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-boost");
			Object[] saved = ctx.computeOnClient(mc -> new Object[] {StellarBoost.before, StellarBoost.after, StellarBoost.applied});
			try {
				ctx.runOnClient(mc -> {
					long t = System.currentTimeMillis();
					StellarBoost.before = new com.stellarclient.performance.Benchmark.Result("Before", 142, 71, 7.0, 82, 1480, 4096, 12, t);
					StellarBoost.after = new com.stellarclient.performance.Benchmark.Result("After", 236, 128, 4.2, 91, 1210, 4096, 8, t);
					StellarBoost.applied = com.stellarclient.performance.PerformancePreset.values()[2];
				});
				ctx.setScreen(() -> new com.stellarclient.performance.BoostScreen(null));
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-boost-results");
			} finally {
				ctx.runOnClient(mc -> {
					StellarBoost.before = (com.stellarclient.performance.Benchmark.Result) saved[0];
					StellarBoost.after = (com.stellarclient.performance.Benchmark.Result) saved[1];
					StellarBoost.applied = (com.stellarclient.performance.PerformancePreset) saved[2];
				});
			}
			ctx.setScreen(() -> null);
		}
		if (want.test("sync")) {
			// Connected to the local Stellar Social dev server: status, then the restore confirmation.
			Process bots = startBots();
			if (bots != null) {
				try {
					ctx.runOnClient(mc -> {
						System.setProperty("stellar.social.url", "ws://127.0.0.1:" + BOTS_PORT);
						SocialClient.stop();
						SocialClient.start();
					});
					waitFor(ctx, SocialClient::online, "Stellar Social to connect");
					ctx.runOnClient(mc -> com.stellarclient.sync.StellarSync.push(false));
					waitFor(ctx, () -> com.stellarclient.sync.StellarSync.cloudAt > 0, "the Stellar Sync backup");
					ctx.setScreen(() -> new com.stellarclient.sync.SyncScreen(null));
					animate(ctx, 400);
					ctx.takeScreenshot("stellar-94-sync");
					ctx.runOnClient(mc -> ((com.stellarclient.sync.SyncScreen) mc.gui.screen()).confirmRestore());
					animate(ctx, 300);
					ctx.takeScreenshot("stellar-94-sync-restore");
					ctx.setScreen(() -> null);
				} finally {
					bots.destroyForcibly();
					ctx.runOnClient(mc -> {
						SocialClient.stop();
						System.clearProperty("stellar.social.url");
					});
				}
			}
			// Offline.
			ctx.setScreen(() -> new com.stellarclient.sync.SyncScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-sync-offline");
			ctx.setScreen(() -> null);
		}
		if (want.test("chatsearch")) {
			ctx.runOnClient(mc -> {
				var chat = mc.gui.hud.getChat();
				chat.addClientSystemMessage(Component.literal("<Orion> gg, that last trade was close"));
				chat.addClientSystemMessage(Component.literal("Nova_PvP joined the game").withStyle(net.minecraft.ChatFormatting.YELLOW));
				chat.addClientSystemMessage(Component.literal("<Comet> anyone up for duels? I'll be at spawn in a minute, bring your best kit and we can run a best of five"));
				chat.addClientSystemMessage(Component.literal("<Nova_PvP> gg wp"));
			});
			ctx.setScreen(() -> new com.stellarclient.chat.ChatSearchScreen(null));
			animate(ctx, 400);
			ctx.getInput().typeChars("gg");
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-chatsearch");
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.chat.ChatSearchScreen)) throw new AssertionError("Typing closed chat search");
			ctx.runOnClient(mc -> ((com.stellarclient.chat.ChatSearchScreen) mc.gui.screen()).query("zzz-nothing"));
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-chatsearch-empty");
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() == null)) throw new AssertionError("Esc didn't close chat search");
		}
		if (want.test("orbit")) {
			// Held open through the real key, the mouse in the middle, then pointing at Waypoint.
			ctx.getInput().holdKey(InputConstants.KEY_Z);
			waitFor(ctx, () -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof OrbitScreen, "Stellar Orbit to open");
			double[] centre = ctx.computeOnClient(mc -> new double[] {mc.getWindow().getScreenWidth() / 2.0, mc.getWindow().getScreenHeight() / 2.0});
			ctx.getInput().setCursorPos(centre[0], centre[1]);
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-orbit");
			ctx.runOnClient(mc -> ((OrbitScreen) mc.gui.screen()).forcedHover = 3);
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-94-orbit-hover");
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			ctx.getInput().releaseKey(InputConstants.KEY_Z);
			ctx.waitTicks(2);
		}
		ctx.getInput().setCursorPos(2, 2);
		if (want.test("studio")) {
			// Stellar Studio: the gallery, the delete confirmation, the editor and the gallery at 1080p.
			// A few screenshots from different angles, so the gallery has something to show.
			for (int i = 0; i < 4; i++) {
				int turn = i;
				ctx.runOnClient(mc -> {
					mc.player.setYRot(turn * 90f);
					mc.player.setXRot(turn == 2 ? -30f : 10f);
				});
				ctx.waitTicks(3);
				var grabbed = new java.util.concurrent.atomic.AtomicBoolean();
				ctx.runOnClient(mc -> net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(),
					message -> mc.execute(() -> grabbed.set(true))));
				waitFor(ctx, grabbed::get, "a screenshot for Studio");
			}
			ctx.runOnClient(mc -> {
				mc.player.setYRot(0);
				mc.player.setXRot(0);
			});
			ctx.setScreen(() -> new com.stellarclient.studio.StudioScreen(null));
			animate(ctx, 900); // thumbnails load in the background
			ctx.takeScreenshot("stellar-94-studio");
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.studio.StudioScreen s && s.testSelected() != null)) {
				throw new AssertionError("Studio opened with nothing selected");
			}
			ctx.runOnClient(mc -> ((com.stellarclient.studio.StudioScreen) mc.gui.screen()).testConfirmDelete());
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-studio-delete");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.studio.StudioScreen)) {
				throw new AssertionError("Esc on the delete dialog closed Studio");
			}
			if (!"vulkan".equals(System.getProperty("stellar.graphicsBackend"))) {
				ctx.runOnClient(mc -> {
					mc.options.guiScale().set(3);
					mc.resizeGui();
				});
				ctx.getInput().resizeWindow(1920, 1080);
				animate(ctx, 700);
				ctx.takeScreenshot("stellar-94-studio-1080p");
				ctx.runOnClient(mc -> {
					mc.options.guiScale().set(0);
					mc.resizeGui();
				});
				ctx.getInput().resizeWindow(854, 480);
				animate(ctx, 200);
			}
			java.io.File shot = ctx.computeOnClient(mc -> ((com.stellarclient.studio.StudioScreen) mc.gui.screen()).testSelected());
			ctx.setScreen(() -> new com.stellarclient.studio.StudioEditorScreen(new com.stellarclient.studio.StudioScreen(null), shot));
			animate(ctx, 400);
			ctx.runOnClient(mc -> {
				var ed = (com.stellarclient.studio.StudioEditorScreen) mc.gui.screen();
				int w = ed.imageWidth(), h = ed.imageHeight();
				ed.blur(w / 10, h / 10, w / 3, h / 4);
				ed.stroke(w * 0.45, h * 0.6, w * 0.8, h * 0.75);
			});
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-studio-editor");
			ctx.runOnClient(mc -> mc.gui.screen().onClose());
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.studio.StudioScreen)) throw new AssertionError("Editor didn't return to Studio");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		}
		if (want.test("workshop")) {
			// Stellar Workshop against the local dev server's bots: crosshairs, then the share dialog.
			Process bots = startBots();
			if (bots == null) System.out.println("[stellar-test] Workshop screens skipped: no Node.js dev server");
			else try {
				ctx.runOnClient(mc -> {
					System.setProperty("stellar.social.url", "ws://127.0.0.1:" + BOTS_PORT);
					SocialClient.stop();
					SocialClient.start();
				});
				waitFor(ctx, SocialClient::online, "Stellar Social to connect");
				ctx.setScreen(() -> new com.stellarclient.workshop.WorkshopScreen(null).kind(com.stellarclient.workshop.Workshop.Kind.CROSSHAIR));
				waitFor(ctx, () -> com.stellarclient.workshop.Workshop.items.size() >= 3, "Workshop crosshairs");
				animate(ctx, 600);
				ctx.takeScreenshot("stellar-94-workshop");
				ctx.runOnClient(mc -> ((com.stellarclient.workshop.WorkshopScreen) mc.gui.screen()).testShare());
				animate(ctx, 400);
				ctx.takeScreenshot("stellar-94-workshop-share");
				ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
				animate(ctx, 300);
				ctx.setScreen(() -> new com.stellarclient.workshop.WorkshopScreen(null).kind(com.stellarclient.workshop.Workshop.Kind.HUD));
				animate(ctx, 600);
				ctx.takeScreenshot("stellar-94-workshop-hud");
				ctx.setScreen(() -> null);
			} finally {
				bots.destroyForcibly();
				ctx.runOnClient(mc -> {
					SocialClient.stop();
					System.clearProperty("stellar.social.url");
				});
			}
			// Offline: the empty state.
			ctx.setScreen(() -> new com.stellarclient.workshop.WorkshopScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-workshop-offline");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		}
		if (want.test("waypoints")) {
			// The waypoint editor: a new waypoint, an existing one, and the delete confirmation.
			ctx.setScreen(() -> new com.stellarclient.waypoints.WaypointEditorScreen(null, 120, 64, -340, "minecraft:overworld"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-waypoints-new");
			String saved = ctx.computeOnClient(mc -> {
				((com.stellarclient.waypoints.WaypointEditorScreen) mc.gui.screen()).testSave("Stellar Base", com.stellarclient.waypoints.Waypoints.PALETTE[8], "⌂", true);
				return com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Stellar Base"))
					.map(w -> w.x + " " + w.y + " " + w.z + " " + w.icon).findFirst().orElse("missing");
			});
			if (!saved.equals("120 64 -340 ⌂")) throw new AssertionError("Waypoint editor saved: " + saved);
			ctx.runOnClient(mc -> {
				var base = com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Stellar Base")).findFirst().orElseThrow();
				mc.gui.setScreen(new com.stellarclient.waypoints.WaypointEditorScreen(null, base));
			});
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-waypoints-edit");
			ctx.runOnClient(mc -> ((com.stellarclient.waypoints.WaypointEditorScreen) mc.gui.screen()).testConfirmDelete());
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-waypoints-delete");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			ctx.runOnClient(mc -> com.stellarclient.waypoints.Waypoints.remove(mc, "Stellar Base"));
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		}
		if (want.test("keybinds")) {
			// The keybinds page: everything, a search, and the conflicts filter.
			ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-keybinds");
			ctx.runOnClient(mc -> mc.options.keyDrop.setKey(mc.options.keySwapOffhand.getDefaultKey()));
			ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null).conflictsOnly(true));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-keybinds-conflicts");
			ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null).query("zoom"));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-keybinds-search");
			// Rebind with the real mouse and keyboard: click Zoom's key, press V.
			double[] keyAt = ctx.computeOnClient(mc -> {
				float[] c = ((com.stellarclient.movement.KeybindsScreen) mc.gui.screen()).testKeyCentre("Zoom");
				int scale = mc.getWindow().getGuiScale();
				return c == null ? null : new double[] {c[0] * scale, c[1] * scale};
			});
			if (keyAt == null) throw new AssertionError("No Zoom row in the keybinds search");
			ctx.getInput().setCursorPos(keyAt[0], keyAt[1]);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-keybinds-listening");
			ctx.getInput().pressKey(InputConstants.KEY_V);
			ctx.waitTicks(2);
			String rebound = ctx.computeOnClient(mc -> Modules.ZOOM.key.saveString());
			ctx.runOnClient(mc -> {
				Modules.ZOOM.key.setKey(Modules.ZOOM.key.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
			});
			ctx.getInput().setCursorPos(2, 2);
			if (!rebound.equals("key.keyboard.v")) throw new AssertionError("Keybinds page rebind: " + rebound);
			ctx.runOnClient(mc -> ((com.stellarclient.movement.KeybindsScreen) mc.gui.screen()).testConfirmReset());
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-keybinds-reset");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				mc.options.keyDrop.setKey(mc.options.keyDrop.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
			});
			ctx.waitTicks(2);
		}
		if (want.test("chatqol")) {
			chatQol(ctx);
		}
		if (want.test("serverhud")) {
			serverHud(ctx, world);
		}
		if (want.test("map")) {
			// The world map: chrome, the waypoint popup, the seed dialog and slime chunks.
			ctx.runOnClient(mc -> {
				com.stellarclient.waypoints.Waypoints.add(mc, "Home", mc.player.getBlockX() + 30, mc.player.getBlockY(), mc.player.getBlockZ() - 20);
				com.stellarclient.waypoints.Waypoints.add(mc, "Mine", mc.player.getBlockX() - 25, mc.player.getBlockY(), mc.player.getBlockZ() + 15);
			});
			ctx.waitTicks(40); // let the map scan a little
			ctx.setScreen(com.stellarclient.map.WorldMapScreen::new);
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-map");
			ctx.runOnClient(mc -> {
				var home = com.stellarclient.waypoints.Waypoints.nearby(mc).stream().filter(w -> w.name.equals("Home")).findFirst().orElseThrow();
				((com.stellarclient.map.WorldMapScreen) mc.gui.screen()).testSelect(home);
			});
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-map-popup");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.map.WorldMapScreen)) throw new AssertionError("Esc on the popup closed the map");
			// Right-click spot: the editor opens over the map, Esc goes back to the map.
			ctx.runOnClient(mc -> ((com.stellarclient.map.WorldMapScreen) mc.gui.screen()).testAddWaypoint(mc.player.getBlockX() + 12, mc.player.getBlockY(), mc.player.getBlockZ() + 12));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-map-editor");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.map.WorldMapScreen)) throw new AssertionError("Esc in the editor didn't go back to the map");
			ctx.runOnClient(mc -> ((com.stellarclient.map.WorldMapScreen) mc.gui.screen()).testSeedPrompt());
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-94-map-seed");
			ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0)));
			animate(ctx, 300);
			ctx.runOnClient(mc -> com.stellarclient.map.WorldMapScreen.testSlime(true));
			animate(ctx, 200);
			ctx.takeScreenshot("stellar-94-map-slime");
			ctx.runOnClient(mc -> com.stellarclient.map.WorldMapScreen.testSlime(false));
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				com.stellarclient.waypoints.Waypoints.remove(mc, "Home");
				com.stellarclient.waypoints.Waypoints.remove(mc, "Mine");
			});
			ctx.waitTicks(2);
		}
		if (want.test("tiertagger")) {
			// Tier Tagger: fake MCTiers results in the cache (no network), the tag text and colour, the tab list with
			// made-up players, your own nametag, and Streamer Mode still hiding the name. Screenshots: stellar-95-tiertagger-*.
			System.setProperty("stellar.tiers.offline", "true");
			String parsed = ctx.computeOnClient(mc -> {
				// Shape of a real https://mctiers.net/api/v2/profile/<uuid> answer (trimmed).
				com.stellarclient.tiers.Tiers.Result r = com.stellarclient.tiers.Tiers.parse("{\"uuid\":\"06ec3577-3299-45fa-bbdf-613b1f86c8ab\",\"name\":\"X\",\"region\":\"NA\",\"points\":330,\"overall\":1,"
					+ "\"rankings\":{\"axe\":{\"tier\":2,\"pos\":1,\"peak_tier\":2,\"peak_pos\":1,\"attained\":1792525381,\"retired\":true},"
					+ "\"sword\":{\"tier\":3,\"pos\":0,\"peak_tier\":2,\"peak_pos\":0,\"attained\":1792525381,\"retired\":false},"
					+ "\"nethop\":{\"tier\":1,\"pos\":0,\"peak_tier\":null,\"peak_pos\":null,\"attained\":1792525381,\"retired\":true}},\"badges\":[],\"tests\":[]}", 1L);
				return r.rankings().get("axe").label() + " " + r.rankings().get("sword").label() + " " + r.rankings().get("nethop").label() + " " + r.rankings().size();
			});
			if (!parsed.equals("RLT2 HT3 RHT1 3")) throw new AssertionError("Tier Tagger parser: " + parsed);
			java.util.UUID[] fake = new java.util.UUID[6];
			String[] fakeNames = {"Orion_PvP", "CrystalKing", "LunaMace", "AxeEnjoyer", "PotGod", "NoTierNate"};
			String tagCheck = ctx.computeOnClient(mc -> {
				com.stellarclient.tiers.TierTaggerModule tt = Modules.TIER_TAGGER;
				tt.resetToDefaults();
				tt.setEnabled(true);
				java.util.function.BiFunction<Integer, Boolean, com.stellarclient.tiers.Tiers.Ranking> rank = (t, h) -> new com.stellarclient.tiers.Tiers.Ranking(t, h, false);
				com.stellarclient.tiers.Tiers.put(mc.player.getUUID(), new com.stellarclient.tiers.Tiers.Result(System.currentTimeMillis(), java.util.Map.of(
					"sword", rank.apply(3, true), "mace", rank.apply(2, false), "vanilla", new com.stellarclient.tiers.Tiers.Ranking(1, true, true))));
				StringBuilder out = new StringBuilder();
				java.util.function.Consumer<String> check = label -> {
					Component tag = tt.tag(com.stellarclient.tiers.Tiers.get(mc.player.getUUID()));
					out.append(label).append('=').append(tag == null ? "null" : tag.getString() + "#" + Integer.toHexString(tag.getStyle().getColor().getValue())).append(' ');
				};
				check.accept("highest");
				tt.retired.set(false);
				check.accept("active");
				tt.gamemode.set("Sword");
				check.accept("sword");
				tt.gamemode.set("Axe");
				check.accept("axe");
				tt.unranked.set("-");
				check.accept("axe-");
				tt.resetToDefaults();
				tt.setEnabled(true);
				tt.gamemode.set("Sword");
				// Made-up players in the tab list, each with a different tier; the last one isn't ranked.
				int[][] tiers = {{1, 1}, {2, 0}, {3, 1}, {4, 0}, {5, 1}};
				String[] modes = {"vanilla", "mace", "uhc", "axe", "pot"};
				try {
					java.lang.reflect.Field mapField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("playerInfoMap");
					java.lang.reflect.Field listedField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("listedPlayers");
					mapField.setAccessible(true);
					listedField.setAccessible(true);
					@SuppressWarnings("unchecked") java.util.Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo> map = (java.util.Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo>) mapField.get(mc.getConnection());
					@SuppressWarnings("unchecked") java.util.Set<net.minecraft.client.multiplayer.PlayerInfo> listed = (java.util.Set<net.minecraft.client.multiplayer.PlayerInfo>) listedField.get(mc.getConnection());
					for (int i = 0; i < fake.length; i++) {
						fake[i] = java.util.UUID.randomUUID();
						net.minecraft.client.multiplayer.PlayerInfo info = new net.minecraft.client.multiplayer.PlayerInfo(new com.mojang.authlib.GameProfile(fake[i], fakeNames[i]), false);
						map.put(fake[i], info);
						listed.add(info);
						java.util.Map<String, com.stellarclient.tiers.Tiers.Ranking> r = i < tiers.length
							? java.util.Map.of("sword", rank.apply(tiers[i][0], tiers[i][1] == 1), modes[i], rank.apply(Math.max(1, tiers[i][0] - 1), true))
							: java.util.Map.of();
						com.stellarclient.tiers.Tiers.put(fake[i], new com.stellarclient.tiers.Tiers.Result(System.currentTimeMillis(), r));
					}
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
				net.minecraft.client.multiplayer.PlayerInfo me = mc.getConnection().getPlayerInfo(mc.player.getUUID());
				out.append("tab=").append(mc.gui.hud.getTabList().getNameForDisplay(me).getString());
				return out.toString();
			});
			String myName = ctx.computeOnClient(mc -> mc.getUser().getName());
			String wantTags = "highest=RHT1#a2d6ff active=LT2#a0a7b2 sword=HT3#f89f5a axe=null axe-=-#aaaaaa tab=";
			if (!tagCheck.startsWith(wantTags) || !tagCheck.endsWith("HT3 | " + myName)) throw new AssertionError("Tier Tagger tags: " + tagCheck);
			ctx.getInput().holdKey(InputConstants.KEY_TAB);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-95-tiertagger-tab");
			ctx.getInput().releaseKey(InputConstants.KEY_TAB);
			ctx.runOnClient(mc -> {
				Modules.TIER_TAGGER.gamemode.set("Highest");
				Modules.TIER_TAGGER.showMode.set(true);
				Modules.TIER_TAGGER.position.set("After name");
				Modules.TIER_TAGGER.unranked.set("-");
			});
			ctx.getInput().holdKey(InputConstants.KEY_TAB);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-95-tiertagger-tab-highest-after");
			ctx.getInput().releaseKey(InputConstants.KEY_TAB);
			ctx.runOnClient(mc -> {
				Modules.TIER_TAGGER.resetToDefaults();
				Modules.TIER_TAGGER.setEnabled(true);
				Modules.TIER_TAGGER.gamemode.set("Sword");
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-95-tiertagger-nametag");
			// Streamer Mode: names are still replaced in the tab list and on nametags; the tag shows no name.
			String streamerCheck = ctx.computeOnClient(mc -> {
				Modules.STREAMER.setEnabled(true);
				Modules.STREAMER.names.set("Everyone");
				net.minecraft.client.multiplayer.PlayerInfo me = mc.getConnection().getPlayerInfo(mc.player.getUUID());
				net.minecraft.client.multiplayer.PlayerInfo other = mc.getConnection().getPlayerInfo(fake[0]);
				return mc.gui.hud.getTabList().getNameForDisplay(me).getString() + "/" + mc.gui.hud.getTabList().getNameForDisplay(other).getString();
			});
			if (!streamerCheck.endsWith("HT3 | You/HT1 | Player") || streamerCheck.contains(myName) || streamerCheck.contains(fakeNames[0])) {
				throw new AssertionError("Tier Tagger with Streamer Mode: " + streamerCheck);
			}
			ctx.waitTicks(3);
			ctx.takeScreenshot("stellar-95-tiertagger-nametag-streamer");
			ctx.getInput().holdKey(InputConstants.KEY_TAB);
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-95-tiertagger-tab-streamer");
			ctx.getInput().releaseKey(InputConstants.KEY_TAB);
			ctx.runOnClient(mc -> {
				Modules.STREAMER.resetToDefaults();
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});
			ctx.setScreen(() -> new StellarMenuScreen(Modules.TIER_TAGGER));
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-95-tiertagger-settings");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				try {
					java.lang.reflect.Field mapField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("playerInfoMap");
					java.lang.reflect.Field listedField = net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredField("listedPlayers");
					mapField.setAccessible(true);
					listedField.setAccessible(true);
					java.util.Map<?, ?> map = (java.util.Map<?, ?>) mapField.get(mc.getConnection());
					java.util.Set<?> listed = (java.util.Set<?>) listedField.get(mc.getConnection());
					for (java.util.UUID id : fake) {
						listed.remove(map.remove(id));
						com.stellarclient.tiers.Tiers.forget(id);
					}
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
				com.stellarclient.tiers.Tiers.forget(mc.player.getUUID());
				Modules.TIER_TAGGER.resetToDefaults();
			});
			System.clearProperty("stellar.tiers.offline");
		}
		if (want.test("combatvisuals")) {
			// Hitboxes, Block Outline, TNT Timer, Hurt Camera and the Jump Reset indicator in a small arena.
			combatVisuals(ctx, world);
		}
		ctx.getInput().setCursorPos(2, 2);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	/**
	 * PvP Styles (STELLAR_SCREENS=pvpstyles): the Stellar menu's PvP Styles tab opens the screen with a real click,
	 * the catalogue lists every style, search matches aliases ("boxing" finds Sword), a style's module switch
	 * really flips the module, "Turn on all essentials" turns them on and turns nothing off, a built-in chip lands
	 * on that module's settings, Esc goes back. Screenshots of the list and three styles at 854x480 and 1080p
	 * (stellar-96-pvpstyles-*). Every module is put back as it was.
	 */
	private static void pvpStyles(ClientGameTestContext ctx, boolean resize) {
		java.util.Map<String, Boolean> before = ctx.computeOnClient(mc -> {
			java.util.Map<String, Boolean> m = new java.util.HashMap<>();
			for (com.stellarclient.module.Module mod : Modules.all()) m.put(mod.id(), mod.enabled);
			return m;
		});
		try {
			// Start with two of Crystal's essentials off, and one non-essential on that must stay on.
			String[] setup = ctx.computeOnClient(mc -> {
				var crystal = com.stellarclient.pvpstyles.PvpStyles.byId("crystal");
				List<String> off = new java.util.ArrayList<>();
				String keep = null;
				for (var p : crystal.available()) {
					var m = p.module();
					if (!m.hasToggle()) continue;
					if (p.tier() == com.stellarclient.pvpstyles.PvpStyles.Tier.ESSENTIAL && off.size() < 2) {
						m.setEnabled(false);
						off.add(m.id());
					} else if (p.tier() != com.stellarclient.pvpstyles.PvpStyles.Tier.ESSENTIAL && keep == null) {
						m.setEnabled(true);
						keep = m.id();
					}
				}
				return new String[] {String.join(",", off), keep};
			});
			if (setup[0].isEmpty() || setup[1] == null) throw new AssertionError("Crystal needs switchable essential and non-essential modules, got " + String.join("|", java.util.Arrays.asList(setup)));

			// The Stellar menu's PvP Styles tab, with a real click.
			ctx.setScreen(() -> new StellarMenuScreen(null));
			animate(ctx, 400);
			click(ctx, "the PvP Styles tab", tooltip("PvP Styles"));
			expectScreen(ctx, com.stellarclient.pvpstyles.PvpStylesScreen.class, "the PvP Styles tab to open PvP Styles");
			animate(ctx, 500);
			int count = ctx.computeOnClient(mc -> com.stellarclient.pvpstyles.PvpStyles.all().size());
			if (count != 12) throw new AssertionError("PvP Styles should list 12 styles, has " + count);
			List<String> shown = ctx.computeOnClient(mc -> pvp(mc).shownStyles());
			if (shown.size() != 12) throw new AssertionError("The list should show all 12 styles, shows " + shown);
			String unknown = ctx.computeOnClient(mc -> {
				for (var s : com.stellarclient.pvpstyles.PvpStyles.all()) {
					for (var p : s.stellar()) if (p.module() == null) return s.id() + " lists unknown module " + p.moduleId();
					for (var b : s.builtin()) for (String id : b.moduleIds()) if (Modules.byId(id) == null) return s.id() + " built-in " + b.name() + " names unknown module " + id;
					for (var p : s.mods()) if (!p.modrinthUrl().startsWith("https://modrinth.com/")) return s.id() + " has a bad link " + p.modrinthUrl();
				}
				return null;
			});
			if (unknown != null) throw new AssertionError("PvP styles catalogue: " + unknown);
			ctx.takeScreenshot("stellar-96-pvpstyles-list");

			// Search matches aliases: "boxing" is Sword, "bedwars" is Hypixel & Duels. Esc clears the search.
			ctx.getInput().typeChars("boxing");
			animate(ctx, 300);
			shown = ctx.computeOnClient(mc -> pvp(mc).shownStyles());
			if (!shown.equals(List.of("sword"))) throw new AssertionError("Searching boxing should find only Sword, found " + shown);
			ctx.takeScreenshot("stellar-96-pvpstyles-search");
			escape(ctx);
			ctx.getInput().typeChars("bedwars");
			animate(ctx, 300);
			shown = ctx.computeOnClient(mc -> pvp(mc).shownStyles());
			if (!shown.equals(List.of("hypixel"))) throw new AssertionError("Searching bedwars should find Hypixel & Duels, found " + shown);
			escape(ctx);
			ctx.getInput().typeChars("zzzz");
			animate(ctx, 300);
			ctx.takeScreenshot("stellar-96-pvpstyles-search-empty");
			escape(ctx);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.pvpstyles.PvpStylesScreen s && s.shownStyles().size() == 12)) {
				throw new AssertionError("Esc should clear the search and stay on PvP Styles");
			}

			// Open Crystal with a real click.
			click(ctx, "Crystal's card", n -> n == pvp(net.minecraft.client.Minecraft.getInstance()).cardFor("crystal"));
			animate(ctx, 500);
			if (!ctx.computeOnClient(mc -> pvp(mc).detail() != null && pvp(mc).detail().id().equals("crystal"))) throw new AssertionError("Clicking Crystal didn't open its details");
			ctx.takeScreenshot("stellar-96-pvpstyles-crystal");

			// A module's switch really flips the module.
			String keep = setup[1];
			java.util.function.Predicate<com.stellarclient.ui.core.Node> keepToggle = n -> n == pvp(net.minecraft.client.Minecraft.getInstance()).toggleFor(keep);
			wheelTo(ctx, keep + "'s switch", keepToggle);
			click(ctx, keep + "'s switch", keepToggle);
			animate(ctx, 200);
			if (ctx.computeOnClient(mc -> Modules.byId(keep).enabled)) throw new AssertionError("Clicking " + keep + "'s switch didn't turn it off");
			click(ctx, keep + "'s switch", keepToggle);
			animate(ctx, 200);
			if (!ctx.computeOnClient(mc -> Modules.byId(keep).enabled)) throw new AssertionError("Clicking " + keep + "'s switch again didn't turn it back on");

			// Turn on all essentials: confirm, then every essential is on and nothing that was on is off.
			java.util.Set<String> onBefore = ctx.computeOnClient(mc -> {
				java.util.Set<String> s = new java.util.HashSet<>();
				for (var m : Modules.all()) if (m.enabled) s.add(m.id());
				return s;
			});
			java.util.function.Predicate<com.stellarclient.ui.core.Node> essentials = n -> n == pvp(net.minecraft.client.Minecraft.getInstance()).essentialsButton();
			wheelTo(ctx, "Turn on all essentials", essentials);
			click(ctx, "Turn on all essentials", essentials);
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-96-pvpstyles-essentials-confirm");
			click(ctx, "the Turn on button", button("Turn on"));
			animate(ctx, 400);
			String essentialsResult = ctx.computeOnClient(mc -> {
				for (var p : com.stellarclient.pvpstyles.PvpStyles.byId("crystal").available()) {
					if (p.tier() == com.stellarclient.pvpstyles.PvpStyles.Tier.ESSENTIAL && p.module().hasToggle() && !p.module().enabled) return p.moduleId() + " is still off";
				}
				for (String id : onBefore) if (!Modules.byId(id).enabled) return id + " was turned off";
				return null;
			});
			if (essentialsResult != null) throw new AssertionError("Turn on all essentials: " + essentialsResult);
			for (String id : setup[0].split(",")) if (!ctx.computeOnClient(mc -> Modules.byId(id).enabled)) throw new AssertionError(id + " should be on after Turn on all essentials");
			ctx.takeScreenshot("stellar-96-pvpstyles-essentials-done");

			// A built-in chip opens that module's settings in the Stellar menu.
			String chipModule = ctx.computeOnClient(mc -> com.stellarclient.pvpstyles.PvpStyles.byId("crystal").builtin().get(0).moduleIds().get(0));
			java.util.function.Predicate<com.stellarclient.ui.core.Node> chip = n -> n == pvp(net.minecraft.client.Minecraft.getInstance()).chipFor(chipModule);
			animate(ctx, 3800); // let the toast go
			ctx.runOnClient(mc -> pvp(mc).scrollToSection("builtin")); // a long page: jump most of the way, then the wheel
			animate(ctx, 200);
			wheelTo(ctx, "the " + chipModule + " chip", chip);
			ctx.takeScreenshot("stellar-96-pvpstyles-crystal-builtin");
			click(ctx, "the " + chipModule + " chip", chip);
			expectScreen(ctx, StellarMenuScreen.class, "a built-in chip to open the Stellar menu");
			animate(ctx, 400);
			if (!ctx.computeOnClient(mc -> menu(mc).settingsPage() != null && menu(mc).settingsPage().module.id().equals(chipModule))) {
				throw new AssertionError("The built-in chip should land on " + chipModule + "'s settings");
			}
			ctx.takeScreenshot("stellar-96-pvpstyles-chip-settings");
			escape(ctx);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen m && m.settingsPage() == null)) throw new AssertionError("Esc on the settings should go back to the mod grid");

			// Back into PvP Styles from the tab; Esc goes from a style to the list, then back to the menu.
			click(ctx, "the PvP Styles tab", tooltip("PvP Styles"));
			expectScreen(ctx, com.stellarclient.pvpstyles.PvpStylesScreen.class, "the PvP Styles tab to open PvP Styles again");
			animate(ctx, 400);
			click(ctx, "Mace's card", n -> n == pvp(net.minecraft.client.Minecraft.getInstance()).cardFor("mace"));
			animate(ctx, 300);
			escape(ctx);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.pvpstyles.PvpStylesScreen s && s.detail() == null)) throw new AssertionError("Esc on a style should go back to the list");
			escape(ctx);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen)) throw new AssertionError("Esc on the list should go back to the Stellar menu");

			// Screenshots: the list and three styles (top, tips, mods, built-ins) at 854x480 and 1080p.
			List<int[]> sizes = resize ? List.of(new int[] {854, 480}, new int[] {1920, 1080}) : List.<int[]>of(new int[] {854, 480});
			for (int[] size : sizes) {
				String tag = size[0] + "x" + size[1];
				if (resize) ctx.getInput().resizeWindow(size[0], size[1]);
				ctx.setScreen(() -> new com.stellarclient.pvpstyles.PvpStylesScreen(null));
				animate(ctx, 600);
				ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-list");
				for (String id : List.of("crystal", "mace", "general")) {
					ctx.runOnClient(mc -> pvp(mc).show(id));
					animate(ctx, 500);
					ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-top");
					ctx.runOnClient(mc -> pvp(mc).scrollToSection("tips"));
					animate(ctx, 200);
					ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-tips");
					ctx.runOnClient(mc -> pvp(mc).scrollToSection("mods"));
					animate(ctx, 200);
					ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-mods");
					// Mods made for this style come before the ones every style uses.
					String order = ctx.computeOnClient(mc -> {
						var mods = pvp(mc).detail().mods();
						for (int i = 1; i < mods.size(); i++) if (mods.get(i).specific() && !mods.get(i - 1).specific()) return mods.get(i).slug() + " is made for " + id + " but sorts after a shared mod";
						return null;
					});
					if (order != null) throw new AssertionError(order);
					if (ctx.computeOnClient(mc -> pvp(mc).detail().mods().stream().anyMatch(m -> !m.specific()))) {
						ctx.runOnClient(mc -> pvp(mc).scrollToSection("shared"));
						animate(ctx, 200);
						ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-shared");
					}
					String grey = ctx.computeOnClient(mc -> pvp(mc).detail().mods().stream().filter(m -> m.grey()).map(m -> m.slug()).findFirst().orElse(null));
					if (grey != null) {
						ctx.runOnClient(mc -> pvp(mc).scrollToMod(grey));
						animate(ctx, 200);
						ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-grey");
					}
					ctx.runOnClient(mc -> pvp(mc).scrollToEnd());
					animate(ctx, 200);
					ctx.takeScreenshot("stellar-96-pvpstyles-" + tag + "-" + id + "-builtin");
				}
			}
			if (resize) {
				ctx.getInput().resizeWindow(854, 480);
				animate(ctx, 200);
			}

			// The pause menu's PvP Styles icon opens the screen; Esc comes back.
			ctx.setScreen(com.stellarclient.gui.StellarPauseScreen::new);
			animate(ctx, 400);
			ctx.takeScreenshot("stellar-96-pvpstyles-pause");
			click(ctx, "the pause menu's PvP Styles icon", tooltip("PvP Styles"));
			expectScreen(ctx, com.stellarclient.pvpstyles.PvpStylesScreen.class, "the pause menu's PvP Styles icon to open PvP Styles");
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in PvP Styles to return to the pause menu");
		} finally {
			// Put every module back as it was.
			ctx.runOnClient(mc -> {
				for (com.stellarclient.module.Module mod : Modules.all()) {
					Boolean was = before.get(mod.id());
					if (was != null && mod.enabled != was) mod.setEnabled(was);
				}
				StellarConfig.save();
			});
			ctx.setScreen(() -> null);
		}
		String changed = ctx.computeOnClient(mc -> {
			for (com.stellarclient.module.Module mod : Modules.all()) if (before.get(mod.id()) != null && mod.enabled != before.get(mod.id())) return mod.id();
			return null;
		});
		if (changed != null) throw new AssertionError("PvP Styles test left " + changed + " changed");
	}

	private static com.stellarclient.pvpstyles.PvpStylesScreen pvp(net.minecraft.client.Minecraft mc) {
		return mc.gui.screen() instanceof com.stellarclient.pvpstyles.PvpStylesScreen s ? s : null;
	}

	/**
	 * Chat and connection quality of life (STELLAR_SCREENS=chatqol): an Auto Text key sends exactly one message
	 * per press with a cooldown and never repeats while held; the
	 * disconnected screen shows Reconnect and a cancellable countdown; Disconnect on a server asks first, in
	 * Stellar's Esc menu and in Minecraft's. Screenshots: stellar-96-chatqol-*.
	 */
	private static void chatQol(ClientGameTestContext ctx) {
		String p = "stellar-96-chatqol-";
		// ---- Auto Text
		ctx.runOnClient(mc -> {
			Modules.AUTO_TEXT.resetToDefaults();
			Modules.AUTO_TEXT.setEnabled(true);
			Modules.AUTO_TEXT.entries.add(InputConstants.getKey("key.keyboard.h"), "gg");
			Modules.AUTO_TEXT.entries.add(InputConstants.getKey("key.keyboard.n"), "/help");
			Modules.AUTO_TEXT.entries.add(InputConstants.UNKNOWN, "/duel");
		});
		ctx.setScreen(() -> new com.stellarclient.chat.AutoTextScreen(null));
		animate(ctx, 400);
		ctx.takeScreenshot(p + "autotext");
		if (ctx.computeOnClient(mc -> ((com.stellarclient.chat.AutoTextScreen) mc.gui.screen()).testRowCount()) != 3) throw new AssertionError("Auto Text should list 3 hotkeys");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		int base = ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.sentCount());
		ctx.getInput().pressKey(InputConstants.KEY_H);
		ctx.waitTicks(3);
		int afterOne = ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.sentCount());
		String first = ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.lastSent());
		if (afterOne != base + 1 || !"gg".equals(first)) throw new AssertionError("One press should send exactly one gg, sent " + (afterOne - base) + " (" + first + ")");
		ctx.getInput().pressKey(InputConstants.KEY_H);
		ctx.waitTicks(3);
		if (ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.sentCount()) != base + 1) throw new AssertionError("A second press inside the cooldown sent again");
		animate(ctx, 1100);
		// Held for well over the cooldown: still one message.
		ctx.getInput().holdKey(InputConstants.KEY_H);
		ctx.waitTicks(2);
		animate(ctx, 1500);
		ctx.getInput().releaseKey(InputConstants.KEY_H);
		ctx.waitTicks(2);
		int held = ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.sentCount()) - base;
		if (held != 2) throw new AssertionError("Holding the key should send once, total sent " + held);
		ctx.getInput().pressKey(InputConstants.KEY_N);
		ctx.waitTicks(3);
		if (!"/help".equals(ctx.computeOnClient(mc -> com.stellarclient.chat.ChatMacros.lastSent()))) throw new AssertionError("N should run /help");
		ctx.takeScreenshot(p + "autotext-sent");
		// A server whose rules forbid it switches it off.
		boolean blocked = ctx.computeOnClient(mc -> {
			com.stellarclient.data.ServerRules.read(com.google.gson.JsonParser.parseString(
				"{\"servers\":[{\"name\":\"Strict\",\"match\":[\"strict.example\"],\"off\":[\"auto_text\"]}]}").getAsJsonObject());
			com.stellarclient.data.ServerRules.apply("strict.example", false);
			boolean off = !Modules.AUTO_TEXT.enabled && !com.stellarclient.data.ServerRules.allows("auto_text");
			com.stellarclient.data.ServerRules.apply("", false);
			com.stellarclient.data.ServerRules.load();
			return off && Modules.AUTO_TEXT.enabled;
		});
		if (!blocked) throw new AssertionError("Server rules should switch Auto Text off and back on");

		// ---- Auto Reconnect
		ctx.runOnClient(mc -> {
			Modules.AUTO_RECONNECT.resetToDefaults();
			Modules.AUTO_RECONNECT.testRemember("Hypixel", "mc.hypixel.net");
		});
		java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> lost = () -> new net.minecraft.client.gui.screens.DisconnectedScreen(
			new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new net.minecraft.client.gui.screens.TitleScreen()),
			Component.translatable("disconnect.lost"), Component.literal("Timed out"));
		ctx.setScreen(lost);
		animate(ctx, 300);
		ctx.takeScreenshot(p + "reconnect");
		String label = ctx.computeOnClient(mc -> {
			var b = Modules.AUTO_RECONNECT.reconnectButton();
			//? if >=26.4 {
			/*return b == null || !b.isVisible() ? null : b.getMessage().getString();
			*///?} else
			return b == null || !b.visible ? null : b.getMessage().getString();
		});
		if (!"Reconnect".equals(label)) throw new AssertionError("The disconnected screen should show Reconnect, got " + label);
		if (ctx.computeOnClient(mc -> Modules.AUTO_RECONNECT.counting())) throw new AssertionError("Auto-reconnect should be off by default");
		ctx.runOnClient(mc -> Modules.AUTO_RECONNECT.auto.set(true));
		ctx.setScreen(lost);
		animate(ctx, 1200);
		ctx.takeScreenshot(p + "reconnect-countdown");
		String counting = ctx.computeOnClient(mc -> Modules.AUTO_RECONNECT.reconnectButton().getMessage().getString());
		if (!ctx.computeOnClient(mc -> Modules.AUTO_RECONNECT.counting()) || !counting.startsWith("Reconnect (")) throw new AssertionError("The countdown didn't start: " + counting);
		// Cancel with the real mouse.
		double[] cancelAt = ctx.computeOnClient(mc -> {
			var b = Modules.AUTO_RECONNECT.cancelButton();
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(b.getX() + b.getWidth() / 2.0) * scale, (b.getY() + b.getHeight() / 2.0) * scale};
		});
		ctx.getInput().setCursorPos(cancelAt[0], cancelAt[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(2, 2);
		if (ctx.computeOnClient(mc -> Modules.AUTO_RECONNECT.counting())) throw new AssertionError("Cancel didn't stop the countdown");
		animate(ctx, 5000);
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen)) throw new AssertionError("A cancelled countdown still reconnected");
		ctx.takeScreenshot(p + "reconnect-cancelled");
		ctx.runOnClient(mc -> Modules.AUTO_RECONNECT.resetToDefaults());
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);

		// ---- Smart Disconnect: Stellar's Esc menu asks in a dialog; Esc keeps you in the game.
		ctx.runOnClient(mc -> {
			Modules.SMART_DISCONNECT.resetToDefaults();
			com.stellarclient.connection.SmartDisconnectModule.testAsMultiplayer = true;
		});
		ctx.setScreen(com.stellarclient.gui.StellarPauseScreen::new);
		animate(ctx, 400);
		double[] leaveAt = ctx.computeOnClient(mc -> {
			String text = net.minecraft.network.chat.CommonComponents.disconnectButtonLabel(mc.isLocalServer()).getString();
			float[] c = ((com.stellarclient.gui.StellarPauseScreen) mc.gui.screen()).centreOf(text);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(leaveAt[0], leaveAt[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.getInput().setCursorPos(2, 2);
		animate(ctx, 400);
		ctx.takeScreenshot(p + "disconnect-confirm");
		if (!ctx.computeOnClient(mc -> mc.level != null && mc.gui.screen() instanceof com.stellarclient.gui.StellarPauseScreen s && s.modalOpen())) throw new AssertionError("Disconnect on a server should ask first");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		if (!ctx.computeOnClient(mc -> mc.level != null && mc.gui.screen() instanceof com.stellarclient.gui.StellarPauseScreen s && !s.modalOpen())) throw new AssertionError("Esc on the dialog should keep you in the game");
		// Minecraft's own Esc menu asks with its yes/no screen.
		ctx.runOnClient(mc -> Modules.SETTINGS.pauseScreen.set(false));
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
		ctx.waitTicks(3);
		double[] vanillaAt = ctx.computeOnClient(mc -> {
			String text = net.minecraft.network.chat.CommonComponents.disconnectButtonLabel(mc.isLocalServer()).getString();
			int scale = mc.getWindow().getGuiScale();
			for (var child : mc.gui.screen().children()) {
				if (child instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(text)) {
					return new double[] {(b.getX() + b.getWidth() / 2.0) * scale, (b.getY() + b.getHeight() / 2.0) * scale};
				}
			}
			return null;
		});
		if (vanillaAt == null) throw new AssertionError("No Disconnect button on Minecraft's Esc menu");
		ctx.getInput().setCursorPos(vanillaAt[0], vanillaAt[1]);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.getInput().setCursorPos(2, 2);
		ctx.waitTicks(3);
		ctx.takeScreenshot(p + "disconnect-confirm-vanilla");
		if (!ctx.computeOnClient(mc -> mc.level != null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.ConfirmScreen)) throw new AssertionError("Minecraft's Disconnect should ask first");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		if (!ctx.computeOnClient(mc -> mc.level != null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen)) throw new AssertionError("Stay should go back to the Esc menu");
		ctx.runOnClient(mc -> {
			Modules.SETTINGS.pauseScreen.set(true);
			com.stellarclient.connection.SmartDisconnectModule.testAsMultiplayer = false;
			Modules.AUTO_TEXT.resetToDefaults();
			Modules.SMART_DISCONNECT.resetToDefaults();
		});
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	/**
	 * The Feather-style mod menu and settings pages: grid, hover, list, search, a filter pill, favourites,
	 * a settings page with every control type, the colour picker and dropdown, the reset dialog, a HUD mod's
	 * preview pane, a search deep link, then smaller windows. Screenshots: stellar-92-menu-*.
	 */
	private static void modMenu(ClientGameTestContext ctx) {
		String p = "stellar-92-menu-";
		java.util.function.Consumer<java.util.function.Consumer<StellarMenuScreen>> menu =
			action -> ctx.runOnClient(mc -> action.accept((StellarMenuScreen) mc.gui.screen()));
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		if (resize) {
			// Feather's reference size: 1080p at GUI scale 2.
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(2);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(1920, 1080);
		}
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR.favorite = true;
			Modules.ZOOM.favorite = true;
			Modules.byId("keystrokes").favorite = true;
		});
		ctx.setScreen(() -> new StellarMenuScreen(null));
		animate(ctx, 800);
		ctx.takeScreenshot(p + "grid");

		// Hover: rest the mouse on the second card.
		double[] at = ctx.computeOnClient(mc -> {
			StellarMenuScreen s = (StellarMenuScreen) mc.gui.screen();
			com.stellarclient.ui.core.Node card = s.grid().itemFor(Modules.byId("keystrokes"));
			if (card == null) card = s.grid().firstItem();
			float[] c = s.centreOf(card);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		animate(ctx, 700);
		ctx.takeScreenshot(p + "hover");
		ctx.getInput().setCursorPos(2, 2);

		menu.accept(s -> s.grid().view(com.stellarclient.gui.menu.ModGridPage.View.LIST));
		animate(ctx, 500);
		ctx.takeScreenshot(p + "list");
		menu.accept(s -> s.grid().view(com.stellarclient.gui.menu.ModGridPage.View.GRID));

		// Typing anywhere goes to the search, ranked by name, initials, aliases and setting names.
		ctx.getInput().typeChars("key");
		animate(ctx, 500);
		String found = ctx.computeOnClient(mc -> {
			StellarMenuScreen s = (StellarMenuScreen) mc.gui.screen();
			com.stellarclient.ui.core.Node first = s.grid().firstItem();
			return s.grid().search.value() + "|" + (first instanceof com.stellarclient.gui.menu.MenuCard c && c.module() != null ? c.module().name() : "?");
		});
		if (!found.startsWith("key|Key")) throw new AssertionError("Menu search for key: " + found);
		ctx.takeScreenshot(p + "search-key");
		menu.accept(s -> s.search(""));

		menu.accept(s -> s.grid().filter("pvp"));
		animate(ctx, 500);
		ctx.takeScreenshot(p + "filter-pvp");
		menu.accept(s -> s.grid().favoritesOnly(true));
		animate(ctx, 500);
		ctx.takeScreenshot(p + "favourites");
		menu.accept(s -> s.grid().filter("all"));

		// A settings page with every control: toggle, slider, colour swatch, dropdown, segmented, keybind.
		ctx.setScreen(() -> new StellarMenuScreen(Modules.CROSSHAIR));
		animate(ctx, 600);
		String controls = ctx.computeOnClient(mc -> {
			com.stellarclient.gui.menu.ModSettingsPage page = ((StellarMenuScreen) mc.gui.screen()).settingsPage();
			StringBuilder missing = new StringBuilder();
			for (Class<? extends com.stellarclient.ui.core.Node> type : List.of(com.stellarclient.ui.widgets.Toggle.class,
				com.stellarclient.ui.widgets.Slider.class, com.stellarclient.ui.widgets.ColorSwatch.class, com.stellarclient.ui.widgets.Dropdown.class,
				com.stellarclient.ui.widgets.Segmented.class, com.stellarclient.ui.widgets.KeybindField.class)) {
				if (page.firstControl(type) == null) missing.append(type.getSimpleName()).append(' ');
			}
			return missing.toString();
		});
		if (!controls.isEmpty()) throw new AssertionError("Crosshair settings page lacks: " + controls);
		ctx.takeScreenshot(p + "settings");
		menu.accept(s -> s.settingsPage().reveal(s.settingsPage().firstControl(com.stellarclient.ui.widgets.ColorSwatch.class).parent()));
		animate(ctx, 100);
		menu.accept(s -> s.settingsPage().firstControl(com.stellarclient.ui.widgets.ColorSwatch.class).activate());
		animate(ctx, 500);
		ctx.takeScreenshot(p + "colorpicker");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		menu.accept(s -> s.settingsPage().firstControl(com.stellarclient.ui.widgets.Dropdown.class).activate());
		animate(ctx, 400);
		ctx.takeScreenshot(p + "dropdown");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		menu.accept(s -> s.settingsPage().askReset());
		animate(ctx, 400);
		ctx.takeScreenshot(p + "reset-confirm");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		// Esc goes back to the grid, not out of the menu.
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		boolean backToGrid = ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen s && s.settingsPage() == null);
		if (!backToGrid) throw new AssertionError("Esc on a settings page should go back to the grid");

		// A HUD mod: the live preview pane next to its settings.
		ctx.setScreen(() -> new StellarMenuScreen(Modules.byId("keystrokes")));
		animate(ctx, 600);
		ctx.takeScreenshot(p + "preview");
		// A search that matched a setting opens the page on that row, flashing it.
		menu.accept(s -> s.openSettings(Modules.byId("coordinates"), "Background opacity"));
		animate(ctx, 600);
		ctx.takeScreenshot(p + "deeplink");

		if (resize) {
			ctx.setScreen(() -> new StellarMenuScreen(null));
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeGui();
			});
			animate(ctx, 600);
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 100);
			ctx.takeScreenshot(p + "1080p-scale3");
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(2);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(1280, 720);
			animate(ctx, 600);
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 100);
			ctx.takeScreenshot(p + "720p");
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(0);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(854, 480);
			animate(ctx, 600);
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 100);
			ctx.takeScreenshot(p + "small");
			ctx.setScreen(() -> new StellarMenuScreen(Modules.CROSSHAIR));
			animate(ctx, 600);
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 100);
			ctx.takeScreenshot(p + "small-settings");
		}
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR.favorite = false;
			Modules.ZOOM.favorite = false;
			Modules.byId("keystrokes").favorite = false;
		});
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	/**
	 * The Feather-style HUD editor and toasts: Right Shift opens the editor (blurred world, labelled boxes,
	 * STELLAR SETTINGS), hover and selection states, a mid-drag snap to the screen centre with its guide, scroll
	 * scaling, the shortcut legend, the quick-options card, toasts that pause on hover, two window sizes, and the
	 * STELLAR SETTINGS button opening the mod menu. Screenshots: stellar-93-hud-*.
	 */
	private static void hudEditorFeather(ClientGameTestContext ctx) {
		String p = "stellar-93-hud-";
		HudModule fps = StellarHud.MODULES.get(0);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(2, 2);
		ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
		ctx.waitForScreen(HudEditorScreen.class);
		animate(ctx, 600);
		ctx.takeScreenshot(p + "editor");

		// Hover the FPS element: brighter box, its name tag grows a gear and a hide button.
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		int[] at = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
			fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()), fps.screenWidth(mc), fps.screenHeight(mc)});
		ctx.getInput().setCursorPos((at[0] + 4) * scale, (at[1] + 4) * scale);
		animate(ctx, 300);
		ctx.takeScreenshot(p + "hover");

		// Click selects it: accent outline and resize handles.
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		animate(ctx, 300);
		ctx.takeScreenshot(p + "selected");

		// Drag it toward the screen centre: within the 6 px magnet it snaps there and the guide shows.
		int[] screen = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
		int targetLeft = screen[0] / 2 - at[2] / 2 + 3;
		int targetTop = screen[1] / 6;
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		int steps = 8;
		for (int i = 1; i <= steps; i++) {
			double cx = at[0] + 4 + (targetLeft - at[0]) * i / (double) steps;
			double cy = at[1] + 4 + (targetTop - at[1]) * i / (double) steps;
			ctx.getInput().setCursorPos(cx * scale, cy * scale);
			ctx.waitTick();
		}
		animate(ctx, 250);
		ctx.takeScreenshot(p + "snap");
		int snapped = ctx.computeOnClient(mc -> fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()) + fps.screenWidth(mc) / 2);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		if (Math.abs(snapped - screen[0] / 2) > 1) {
			throw new AssertionError("FPS should snap to the screen centre (" + screen[0] / 2 + "), its centre is at " + snapped);
		}

		// Scroll over it: +5% per notch, with the size chip.
		double scaleBefore = ctx.computeOnClient(mc -> fps.scale.get());
		int[] now = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
			fps.screenTop(mc, mc.getWindow().getGuiScaledHeight())});
		ctx.getInput().setCursorPos((now[0] + 4) * scale, (now[1] + 4) * scale);
		ctx.waitTick();
		ctx.getInput().scroll(1);
		ctx.getInput().scroll(1);
		animate(ctx, 200);
		double scaleAfter = ctx.computeOnClient(mc -> fps.scale.get());
		if (Math.abs(scaleAfter - scaleBefore - 0.10) > 1e-6) throw new AssertionError("Two scroll notches should add 0.10, got " + scaleBefore + " -> " + scaleAfter);
		ctx.takeScreenshot(p + "scaled");

		// Undo both steps (the scroll burst, then the drag): back where it started.
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Z);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
		}
		int[] back = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
			fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()), (int) Math.round(fps.scale.get() * 100)});
		if (back[0] != at[0] || back[1] != at[1] || back[2] != Math.round(scaleBefore * 100)) {
			throw new AssertionError("Undo did not put FPS back: " + back[0] + "," + back[1] + " x" + back[2]);
		}

		// The "?" button opens the shortcut legend; Esc closes it and leaves the editor open.
		ctx.getInput().setCursorPos(19 * scale, (screen[1] - 19) * scale);
		ctx.waitTick();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		animate(ctx, 400);
		boolean legend = ctx.computeOnClient(mc -> mc.gui.screen() instanceof HudEditorScreen e && e.legendOpen());
		if (!legend) throw new AssertionError("The ? button did not open the shortcut legend");
		ctx.takeScreenshot(p + "legend");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		boolean stillOpen = ctx.computeOnClient(mc -> mc.gui.screen() instanceof HudEditorScreen e && !e.legendOpen());
		if (!stillOpen) throw new AssertionError("Esc should close the legend first, not the editor");

		// Right-click: the quick-options card.
		ctx.getInput().setCursorPos((at[0] + 4) * scale, (at[1] + 4) * scale);
		ctx.waitTick();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		animate(ctx, 400);
		ctx.takeScreenshot(p + "popover");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);

		// Toasts: drawn above the editor (never blurred), and the time bar stops while the mouse rests on one.
		ctx.runOnClient(mc -> {
			com.stellarclient.social.Notifications.toast("PvP Engine", "Practice preset applied.", 0xFFA78BFA);
			com.stellarclient.social.Notifications.toast("Stellar Sync", "Your settings were restored from the cloud.", 0xFF4ADE80);
		});
		animate(ctx, 500);
		ctx.takeScreenshot(p + "toast");
		ctx.getInput().setCursorPos((screen[0] - 40) * scale, (screen[1] - 52 - 16) * scale);
		animate(ctx, 5600);
		boolean held = ctx.computeOnClient(mc -> com.stellarclient.social.Notifications.showing("Stellar Sync"));
		if (!held) throw new AssertionError("A hovered toast should not time out");
		ctx.getInput().setCursorPos(2, 2);

		// Window sizes: a small window and 1080p (OpenGL only; vanilla loses the Vulkan device on resize).
		if (!"vulkan".equals(System.getProperty("stellar.graphicsBackend"))) {
			ctx.getInput().resizeWindow(640, 400);
			animate(ctx, 400);
			ctx.takeScreenshot(p + "small");
			ctx.getInput().resizeWindow(1920, 1080);
			animate(ctx, 400);
			ctx.takeScreenshot(p + "1080p");
			ctx.getInput().resizeWindow(854, 480);
			animate(ctx, 300);
		}
		ctx.setScreen(() -> null);
		animate(ctx, 200);
		ctx.runOnClient(mc -> com.stellarclient.social.Notifications.toast("Toggle Sprint", "On", 0xFF4ADE80));
		animate(ctx, 500);
		ctx.takeScreenshot(p + "toast-world");

		// STELLAR SETTINGS, clicked with the mouse, opens the mod menu.
		ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
		ctx.waitForScreen(HudEditorScreen.class);
		animate(ctx, 300);
		double[] button = ctx.computeOnClient(mc -> {
			float[] c = ((HudEditorScreen) mc.gui.screen()).settingsButtonCentre();
			int s = mc.getWindow().getGuiScale();
			return new double[] {c[0] * s, c[1] * s};
		});
		ctx.getInput().setCursorPos(button[0], button[1]);
		animate(ctx, 200);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitForScreen(StellarMenuScreen.class);
		ctx.setScreen(() -> null);
		ctx.getInput().setCursorPos(2, 2);
		ctx.waitTicks(2);
	}

	/**
	 * The Feather-style title screen, Esc menu and the hand-over to vanilla menus. Screenshots: stellar-91-title-*
	 * (fresh, hover states, Options and Singleplayer over the End backdrop, 854x480 and 1920x1080) and
	 * stellar-91-pause-* (in a world, hover, Options from the menu, small window).
	 */
	/** Every module back to its default, then the HUD and options most steps here were written for ({@link #classic}). */
	static void resetAll(net.minecraft.client.Minecraft mc) {
		Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults);
		classic(mc);
	}

	/**
	 * What was on by default before the everyday-client defaults: CPS, Coordinates, Keystrokes, the minimap with its
	 * radar and cave mode, Bow Charge, totem pops on nametags, Freelook and PvP Optimizer (other players' shields too).
	 */
	static void classic(net.minecraft.client.Minecraft mc) {
		for (String id : List.of("cps", "coordinates", "keystrokes", "minimap", "bow_charge", "nametag_pops", "freelook", "pvp_optimizer")) {
			Modules.byId(id).setEnabledQuietly(true);
		}
		var map = (com.stellarclient.map.MinimapModule) Modules.byId("minimap");
		map.players.set(true);
		map.mobs.set(true);
		map.caves.set("Auto");
		Modules.SHIELD_COLORS.others.set(true);
	}

	/** A fresh install: only FPS, Potion Effects and Armor Status on the HUD, and the privacy and fair-play defaults. */
	private static void freshDefaults(ClientGameTestContext ctx) {
		String state = ctx.computeOnClient(mc -> {
			StringBuilder wrong = new StringBuilder();
			java.util.Set<String> hudOn = new java.util.TreeSet<>();
			for (HudModule m : StellarHud.MODULES) if (m.enabled && m.category() == com.stellarclient.module.Category.HUD) hudOn.add(m.id());
			// Scoreboard, boss bar and titles are Minecraft's own elements (on = shown as usual).
			hudOn.removeAll(List.of("scoreboard", "boss_bar"));
			if (!hudOn.equals(new java.util.TreeSet<>(List.of("armor_status", "fps", "potion_effects")))) wrong.append("HUD on: ").append(hudOn).append('\n');
			for (String id : List.of("cps", "coordinates", "keystrokes", "minimap", "bow_charge", "nametag_pops", "freelook", "pvp_optimizer", "tier_tagger")) {
				if (Modules.byId(id).enabled) wrong.append(id).append(" is on\n");
			}
			var map = (com.stellarclient.map.MinimapModule) Modules.byId("minimap");
			if (map.players.get() || map.mobs.get() || !map.caves.is("Off")) wrong.append("minimap radar or caves on\n");
			if (Modules.SHIELD_COLORS.others.get()) wrong.append("other players' shields on\n");
			if (Modules.SYNC.auto.get()) wrong.append("automatic Sync backups on\n");
			if (Modules.STATISTICS.summary.get()) wrong.append("session summary on\n");
			if (Modules.INSIGHTS.report.get()) wrong.append("fight summary in chat on\n");
			if (Modules.SETTINGS.hoverSounds.get()) wrong.append("hover sounds on\n");
			if (Modules.INVENTORY.watermark.get()) wrong.append("inventory watermark on\n");
			if (Modules.CHAT.timestamps.get() || Modules.CHAT.spamFilter.get()) wrong.append("chat timestamps or spam filter on\n");
			if (!Modules.SOCIAL.shareServer.get() || !Modules.SOCIAL.shareServer.name().contains("friends see")) wrong.append("share-server setting text\n");
			return wrong.toString();
		});
		if (!state.isEmpty()) throw new AssertionError("Fresh-install defaults are wrong:\n" + state);
	}

	/** Stellar's title and pause screens show other mods' buttons; the swap icon reaches Minecraft's title screen. */
	private static void modCompat(ClientGameTestContext ctx) {
		String sp = "stellar-98-modcompat-";
		ctx.runOnClient(mc -> {
			com.stellarclient.gui.title.MenuTransitions.vanillaForTests = false;
			Modules.SETTINGS.pauseScreen.set(true);
		});
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		animate(ctx, 1500);
		String title = ctx.computeOnClient(mc -> String.valueOf(com.stellarclient.gui.title.ModButtons.fromTitle().stream()
			.map(com.stellarclient.gui.title.ModButtons.Entry::label).toList()));
		System.out.println("[modcompat] title buttons from mods: " + title);
		ctx.takeScreenshot(sp + "title");
		titleHover(ctx, "Minecraft title screen (its Stellar Menu button brings you back)", 900);
		ctx.takeScreenshot(sp + "title-hover-swap");
		restCursor(ctx);

		// Minecraft's own title screen, and back.
		ctx.runOnClient(com.stellarclient.gui.title.MenuTransitions::openVanillaTitle);
		animate(ctx, 800);
		boolean vanilla = ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().getClass() == net.minecraft.client.gui.screens.TitleScreen.class);
		if (!vanilla) throw new AssertionError("the swap icon did not open Minecraft's title screen");
		ctx.takeScreenshot(sp + "vanilla-title");
		ctx.runOnClient(mc -> mc.gui.setScreen(com.stellarclient.compat.Screens.options(mc.gui.screen())));
		animate(ctx, 300);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 300);
		boolean stays = ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().getClass() == net.minecraft.client.gui.screens.TitleScreen.class);
		if (!stays) throw new AssertionError("back from Options did not stay on Minecraft's title screen");
		ctx.runOnClient(com.stellarclient.gui.title.MenuTransitions::openStellarTitle);
		animate(ctx, 600);
		boolean back = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarTitleScreen);
		if (!back) throw new AssertionError("Stellar Menu did not return to the Stellar title screen");

		// A mod's title button (Flashback's replays, or Replay Mod's viewer) opens its screen.
		boolean opened = ctx.computeOnClient(mc -> {
			for (com.stellarclient.gui.title.ModButtons.Entry e : com.stellarclient.gui.title.ModButtons.fromTitle()) {
				if (!e.label().toLowerCase(java.util.Locale.ROOT).contains("replay")) continue;
				e.press().run();
				System.out.println("[modcompat] pressed '" + e.label() + "' -> " + (mc.gui.screen() == null ? "null" : mc.gui.screen().getClass().getName()));
				return true;
			}
			return false;
		});
		if (opened) {
			animate(ctx, 800);
			ctx.takeScreenshot(sp + "replays");
		}
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		animate(ctx, 400);

		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(40);
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
			animate(ctx, 800);
			boolean pause = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarPauseScreen);
			if (!pause) throw new AssertionError("PauseScreen(true) did not open the Stellar pause menu");
			String buttons = ctx.computeOnClient(mc -> String.valueOf(com.stellarclient.gui.title.ModButtons.fromPause().stream()
				.map(com.stellarclient.gui.title.ModButtons.Entry::label).toList()));
			System.out.println("[modcompat] pause buttons from mods: " + buttons);
			ctx.takeScreenshot(sp + "pause");
			ctx.setScreen(() -> null);
			ctx.waitTicks(5);
		}
	}

	private static void titleAndPause(ClientGameTestContext ctx) {
		String sp = "stellar-91-";
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		ctx.runOnClient(mc -> {
			com.stellarclient.gui.title.MenuTransitions.vanillaForTests = false;
			Modules.SETTINGS.pauseScreen.set(true);
		});
		// Asking for Minecraft's title screen must give Stellar's, with no vanilla frame in between.
		// Replay the first-launch entrance and catch it part way (backdrop rising from black, rows staggering in).
		ctx.runOnClient(mc -> com.stellarclient.gui.StellarTitleScreen.replayIntro());
		restCursor(ctx);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		boolean swapped = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarTitleScreen);
		if (!swapped) throw new AssertionError("setScreen(new TitleScreen()) did not open the Stellar title screen");
		animate(ctx, 300);
		ctx.takeScreenshot(sp + "title-intro");
		animate(ctx, 1500);
		ctx.takeScreenshot(sp + "title-fresh");

		// Hover states: a column button, the accent button, Quit and a toolbar icon (with its tooltip).
		titleHover(ctx, "multiplayer", 400);
		ctx.takeScreenshot(sp + "title-hover-multiplayer");
		titleHover(ctx, "mods", 400);
		ctx.takeScreenshot(sp + "title-hover-mods");
		titleHover(ctx, "quit", 400);
		ctx.takeScreenshot(sp + "title-hover-quit");
		titleHover(ctx, "Options", 900);
		ctx.takeScreenshot(sp + "title-hover-toolbar");
		restCursor(ctx);

		// Vanilla menus keep the End backdrop (and fade in), and Back returns to the same Stellar screen.
		ctx.runOnClient(mc -> mc.gui.setScreen(com.stellarclient.compat.Screens.options(mc.gui.screen())));
		animate(ctx, 500);
		ctx.takeScreenshot(sp + "title-options");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		animate(ctx, 400);
		boolean back = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarTitleScreen);
		if (!back) throw new AssertionError("Esc in Options did not return to the Stellar title screen");
		ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(mc.gui.screen())));
		animate(ctx, 500);
		ctx.takeScreenshot(sp + "title-singleplayer");
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		animate(ctx, 400);

		if (resize) {
			// Minecraft's automatic GUI scale (4 at 1080p) and GUI scale 2, the size Feather's layout is measured at.
			ctx.getInput().resizeWindow(1920, 1080);
			restCursor(ctx);
			animate(ctx, 700);
			ctx.takeScreenshot(sp + "title-1920x1080");
			titleHover(ctx, "cosmetics", 400);
			ctx.takeScreenshot(sp + "title-1920x1080-hover");
			guiScale(ctx, 2);
			restCursor(ctx);
			animate(ctx, 700);
			ctx.takeScreenshot(sp + "title-1920x1080-scale2");
			guiScale(ctx, 0);
			ctx.getInput().resizeWindow(1280, 720);
			restCursor(ctx);
			animate(ctx, 600);
			ctx.takeScreenshot(sp + "title-1280x720");
			ctx.getInput().resizeWindow(854, 480);
			restCursor(ctx);
			animate(ctx, 600);
			ctx.takeScreenshot(sp + "title-854x480");
			// The disclaimer always shows in full, even on the smallest window at the biggest GUI scale.
			for (int scale : new int[] {0, 3, 4}) {
				guiScale(ctx, scale);
				animate(ctx, 400);
				if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarTitleScreen t && t.shows("disclaimer"))) {
					throw new AssertionError("Title screen disclaimer hidden or cut at 854x480, GUI scale " + scale);
				}
				if (scale != 0) ctx.takeScreenshot(sp + "title-854x480-scale" + scale);
			}
			guiScale(ctx, 0);
		}

		// The Esc menu in a world: Minecraft's PauseScreen request opens Stellar's.
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
			boolean pause = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarPauseScreen);
			if (!pause) throw new AssertionError("PauseScreen(true) did not open the Stellar pause menu");
			ctx.waitTicks(2);
			boolean paused = ctx.computeOnClient(mc -> mc.gui.isPausing() && mc.isPaused());
			if (!paused) throw new AssertionError("The Stellar pause menu did not pause singleplayer");
			restCursor(ctx);
			animate(ctx, 500);
			ctx.takeScreenshot(sp + "pause-menu");
			pauseHover(ctx, "Stellar Settings", 400);
			ctx.takeScreenshot(sp + "pause-hover");
			restCursor(ctx);
			ctx.runOnClient(mc -> mc.gui.setScreen(com.stellarclient.compat.Screens.options(mc.gui.screen())));
			animate(ctx, 400);
			ctx.takeScreenshot(sp + "pause-options");
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			animate(ctx, 400);
			boolean backToPause = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.gui.StellarPauseScreen);
			if (!backToPause) throw new AssertionError("Esc in Options did not return to the Stellar pause menu");
			if (resize) {
				ctx.getInput().resizeWindow(1920, 1080);
				restCursor(ctx);
				animate(ctx, 600);
				ctx.takeScreenshot(sp + "pause-1920x1080");
				guiScale(ctx, 2);
				animate(ctx, 600);
				ctx.takeScreenshot(sp + "pause-1920x1080-scale2");
				guiScale(ctx, 0);
				ctx.getInput().resizeWindow(854, 480);
				restCursor(ctx);
				animate(ctx, 600);
			}
			// The F3+Esc "paused" overlay stays vanilla.
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(false));
			boolean vanillaOverlay = ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen);
			if (!vanillaOverlay) throw new AssertionError("The F3+Esc pause overlay was replaced");
			// Esc on the Stellar menu goes back to the game.
			ctx.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
			boolean closed = ctx.computeOnClient(mc -> mc.gui.screen() == null);
			if (!closed) throw new AssertionError("Esc did not close the Stellar pause menu");
		}
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		animate(ctx, 400);
	}

	/**
	 * Real mouse and keyboard only. Every press goes through the game's own input handlers (the cursor in window
	 * pixels, 26.3's SDL button numbers), the way a player clicks; the test only reads the node tree to find where a
	 * control is and to check the result. Title screen, HUD editor, mod menu and settings controls, Esc menu,
	 * Wardrobe, Profiles and Social, plus Tab / Enter and Esc back to the right parent. Screenshots: stellar-95-input-*.
	 */
	private static void realInput(ClientGameTestContext ctx) {
		String p = "stellar-95-input-";
		ctx.runOnClient(mc -> {
			com.stellarclient.gui.title.MenuTransitions.vanillaForTests = false;
			Modules.SETTINGS.pauseScreen.set(true);
		});

		// ---- Title screen: hover + click Singleplayer, Esc back; Stellar Mods; a top-right icon; Tab + Enter.
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		animate(ctx, 900);
		expectScreen(ctx, com.stellarclient.gui.StellarTitleScreen.class, "the Stellar title screen");
		pointAt(ctx, "Singleplayer", button("Singleplayer"));
		animate(ctx, 300);
		if (!ctx.computeOnClient(mc -> findUi(mc, button("Singleplayer")).isHovered())) throw new AssertionError("Singleplayer isn't hovered under the cursor");
		ctx.takeScreenshot(p + "title-hover");
		pressLeft(ctx);
		expectWorldList(ctx, "Singleplayer to open the world list (or Create World, with no worlds yet)");
		animate(ctx, 300);
		ctx.takeScreenshot(p + "title-singleplayer");
		escape(ctx);
		expectScreen(ctx, com.stellarclient.gui.StellarTitleScreen.class, "Esc in the world list to return to the title screen");
		animate(ctx, 400);
		click(ctx, "Stellar Mods", button("Stellar Mods"));
		expectScreen(ctx, StellarMenuScreen.class, "Stellar Mods to open the mod menu");
		animate(ctx, 400);
		ctx.takeScreenshot(p + "title-mods");
		escape(ctx);
		expectScreen(ctx, com.stellarclient.gui.StellarTitleScreen.class, "Esc in the mod menu to return to the title screen");
		animate(ctx, 400);
		click(ctx, "the Profiles icon", tooltip("Profiles"));
		expectScreen(ctx, ProfilesScreen.class, "the Profiles icon to open Profiles");
		animate(ctx, 300);
		escape(ctx);
		expectScreen(ctx, com.stellarclient.gui.StellarTitleScreen.class, "Esc in Profiles to return to the title screen");
		animate(ctx, 400);
		restCursor(ctx);
		// Focus stays on the icon clicked last, so Tab carries on from there round to Singleplayer.
		tabTo(ctx, "Button Singleplayer");
		animate(ctx, 200);
		ctx.takeScreenshot(p + "title-tab");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		expectWorldList(ctx, "Enter on Singleplayer to open the world list");
		escape(ctx);
		expectScreen(ctx, com.stellarclient.gui.StellarTitleScreen.class, "Esc to return to the title screen");

		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(20);

			// ---- HUD editor: Right Shift, drag FPS to the centre (snaps), scroll to scale, Ctrl+Z twice, STELLAR SETTINGS.
			ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
			ctx.waitForScreen(HudEditorScreen.class);
			animate(ctx, 400);
			HudModule fps = StellarHud.MODULES.get(0);
			int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
			int[] screen = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
			int[] at = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, screen[0]), fps.screenTop(mc, screen[1]), fps.screenWidth(mc), fps.screenHeight(mc)});
			double scaleBefore = ctx.computeOnClient(mc -> fps.scale.get());
			int targetLeft = screen[0] / 2 - at[2] / 2 + 3;
			drag(ctx, at[0] + 4, at[1] + 4, targetLeft + 4, screen[1] / 5f + 4, 8, true);
			int[] moved = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, screen[0]), fps.screenTop(mc, screen[1]), fps.screenWidth(mc)});
			if (moved[0] == at[0] && moved[1] == at[1]) throw new AssertionError("Dragging FPS with the mouse didn't move it");
			// The box grows and shrinks with the frame rate's digits: centred at a width it had in between is right.
			int off1 = moved[0] + Math.min(at[2], moved[2]) / 2 - screen[0] / 2, off2 = moved[0] + Math.max(at[2], moved[2]) / 2 - screen[0] / 2;
			if (off1 > 1 || off2 < -1) throw new AssertionError("FPS didn't snap to the centre: left " + moved[0] + ", width " + at[2] + " then " + moved[2]);
			ctx.takeScreenshot(p + "editor-dragged");
			ctx.getInput().setCursorPos((moved[0] + 4) * scale, (moved[1] + 4) * scale);
			ctx.waitTicks(2);
			ctx.getInput().scroll(1);
			animate(ctx, 150);
			double scaled = ctx.computeOnClient(mc -> fps.scale.get());
			if (Math.abs(scaled - scaleBefore - 0.05) > 1e-6) throw new AssertionError("Scrolling over FPS: scale " + scaleBefore + " -> " + scaled);
			for (int i = 0; i < 2; i++) {
				ctx.getInput().holdControl();
				ctx.getInput().pressKey(InputConstants.KEY_Z);
				ctx.getInput().releaseControl();
				ctx.waitTicks(2);
			}
			int[] undone = ctx.computeOnClient(mc -> new int[] {fps.screenLeft(mc, screen[0]), fps.screenTop(mc, screen[1]), (int) Math.round(fps.scale.get() * 100)});
			if (undone[0] != at[0] || undone[1] != at[1] || undone[2] != Math.round(scaleBefore * 100)) {
				throw new AssertionError("Ctrl+Z twice didn't undo the drag and scale: " + undone[0] + "," + undone[1] + " x" + undone[2]);
			}
			click(ctx, "STELLAR SETTINGS", n -> n.getClass().getSimpleName().equals("SettingsButton"));
			expectScreen(ctx, StellarMenuScreen.class, "STELLAR SETTINGS to open the mod menu");
			animate(ctx, 500);

			// ---- Mod menu: a filter pill, the search, a card's Enabled button, its gear. The pills need a wide
			// window (narrow ones get a filter dropdown), so this part runs at 1080p, GUI scale 2.
			boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
			if (resize) {
				guiScale(ctx, 2);
				ctx.getInput().resizeWindow(1920, 1080);
				animate(ctx, 500);
				ctx.takeScreenshot(p + "menu");
				com.stellarclient.ui.widgets.Pill pill = (com.stellarclient.ui.widgets.Pill) ctx.computeOnClient(mc ->
					findAllUi(mc, n -> n instanceof com.stellarclient.ui.widgets.Pill).get(1));
				String pillName = pill.text();
				click(ctx, "the " + pillName + " filter pill", n -> n == pill);
				String filter = ctx.computeOnClient(mc -> (String) read(menu(mc).grid(), "filter"));
				if (filter.equals(com.stellarclient.gui.menu.ModGridPage.ALL)) throw new AssertionError("Clicking the " + pillName + " pill didn't change the filter");
				animate(ctx, 300);
				ctx.takeScreenshot(p + "menu-pill");
			}
			click(ctx, "the search field", n -> n instanceof com.stellarclient.ui.widgets.SearchField);
			ctx.getInput().typeChars("crosshair");
			animate(ctx, 400);
			String searched = ctx.computeOnClient(mc -> menu(mc).grid().search.value() + "|" + (ui(mc).focused() == menu(mc).grid().search));
			if (!searched.equals("crosshair|true")) throw new AssertionError("Typing in the clicked search field: " + searched);
			java.util.function.Predicate<com.stellarclient.ui.core.Node> card = n -> n instanceof com.stellarclient.gui.menu.MenuCard c && c.module() == Modules.CROSSHAIR;
			boolean wasOn = ctx.computeOnClient(mc -> Modules.CROSSHAIR.enabled);
			click(ctx, "Crosshair's Enabled button", n -> n.getClass().getSimpleName().equals("StateButton") && card.test(n.parent()));
			if (ctx.computeOnClient(mc -> Modules.CROSSHAIR.enabled) == wasOn) throw new AssertionError("Crosshair's Enabled button didn't toggle the mod");
			animate(ctx, 200);
			ctx.takeScreenshot(p + "menu-toggled");
			click(ctx, "Crosshair's gear", n -> n instanceof com.stellarclient.ui.widgets.IconButton && "Settings".equals(n.tooltip()) && card.test(n.parent()));
			if (!ctx.computeOnClient(mc -> menu(mc).settingsPage() != null && menu(mc).settingsPage().module == Modules.CROSSHAIR)) {
				throw new AssertionError("The gear didn't open Crosshair's settings");
			}
			animate(ctx, 500);
			ctx.takeScreenshot(p + "settings");

			// ---- Settings page: slider drag, toggle, segmented, colour swatch + picker, dropdown, keybind.
			String settings = ctx.computeOnClient(mc -> settingsOf(Modules.CROSSHAIR));
			java.util.function.Predicate<com.stellarclient.ui.core.Node> slider = n -> n instanceof com.stellarclient.ui.widgets.Slider && ownSetting(n);
			wheelTo(ctx, "a slider", slider);
			float[] sl = box(ctx, slider);
			drag(ctx, sl[0] + sl[2] * 0.7f, sl[1] + sl[3] / 2f, sl[0] + sl[2] - 1, sl[1] + sl[3] / 2f, 4, false);
			settings = expectChange(ctx, settings, "Dragging the slider");
			java.util.function.Predicate<com.stellarclient.ui.core.Node> toggle = n -> n instanceof com.stellarclient.ui.widgets.Toggle && ownSetting(n);
			wheelTo(ctx, "a toggle", toggle);
			click(ctx, "a toggle", toggle);
			settings = expectChange(ctx, settings, "Clicking a toggle");
			java.util.function.Predicate<com.stellarclient.ui.core.Node> segmented = n -> n instanceof com.stellarclient.ui.widgets.Segmented
				&& n.parent() instanceof com.stellarclient.ui.widgets.SettingRow;
			wheelTo(ctx, "a segmented control", segmented);
			float[] seg = box(ctx, segmented);
			clickAt(ctx, seg[0] + seg[2] * 0.92f, seg[1] + seg[3] / 2f);
			String afterSeg = ctx.computeOnClient(mc -> settingsOf(Modules.CROSSHAIR));
			if (afterSeg.equals(settings)) clickAt(ctx, seg[0] + seg[2] * 0.08f, seg[1] + seg[3] / 2f);
			settings = expectChange(ctx, settings, "Clicking a segmented control");
			java.util.function.Predicate<com.stellarclient.ui.core.Node> swatch = n -> n instanceof com.stellarclient.ui.widgets.ColorSwatch && ownSetting(n);
			wheelTo(ctx, "a colour swatch", swatch);
			click(ctx, "a colour swatch", swatch);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.ColorSwatch) findUi(mc, swatch)).isOpen())) throw new AssertionError("Clicking a swatch didn't open the colour picker");
			float[] picker = box(ctx, n -> n instanceof com.stellarclient.ui.widgets.ColorPicker);
			clickAt(ctx, picker[0] + 8 + 20, picker[1] + 8 + 15);
			settings = expectChange(ctx, settings, "Clicking in the colour picker's square");
			ctx.takeScreenshot(p + "colorpicker");
			escape(ctx);
			animate(ctx, 300);
			if (ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.ColorSwatch) findUi(mc, swatch)).isOpen() || !(mc.gui.screen() instanceof StellarMenuScreen))) {
				throw new AssertionError("Esc should close only the colour picker");
			}
			java.util.function.Predicate<com.stellarclient.ui.core.Node> dropdown = n -> n instanceof com.stellarclient.ui.widgets.Dropdown && ownSetting(n);
			wheelTo(ctx, "a dropdown", dropdown);
			click(ctx, "a dropdown", dropdown);
			animate(ctx, 300);
			int[] choice = ctx.computeOnClient(mc -> {
				com.stellarclient.ui.widgets.Dropdown d = (com.stellarclient.ui.widgets.Dropdown) findUi(mc, dropdown);
				List<String> options = read(d, "options");
				int current = options.indexOf(((java.util.function.Supplier<String>) read(d, "get")).get());
				return new int[] {d.isOpen() ? 1 : 0, current + 1 < options.size() ? current + 1 : current - 1};
			});
			if (choice[0] == 0) throw new AssertionError("Clicking the dropdown didn't open its list");
			ctx.takeScreenshot(p + "dropdown");
			click(ctx, "dropdown option " + choice[1], n -> n.getClass().getSimpleName().equals("Row") && n.parent() != null
				&& n.parent().children().indexOf(n) == choice[1] && n.parent().parent() instanceof com.stellarclient.ui.core.Overlay);
			animate(ctx, 300);
			settings = expectChange(ctx, settings, "Picking a dropdown option");
			if (ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.Dropdown) findUi(mc, dropdown)).isOpen())) throw new AssertionError("The dropdown stayed open after picking");
			// Keyboard: Tab to a setting's toggle, Space flips it.
			restCursor(ctx);
			for (int i = 0; i < 40 && !ctx.computeOnClient(mc -> toggle.test(ui(mc).focused())); i++) {
				ctx.getInput().pressKey(InputConstants.KEY_TAB);
				ctx.waitTicks(1);
			}
			if (!ctx.computeOnClient(mc -> toggle.test(ui(mc).focused()))) throw new AssertionError("Tab never reached a setting's toggle");
			ctx.getInput().pressKey(InputConstants.KEY_SPACE);
			ctx.waitTicks(2);
			settings = expectChange(ctx, settings, "Space on a focused toggle");
			java.util.function.Predicate<com.stellarclient.ui.core.Node> keybind = n -> n instanceof com.stellarclient.ui.widgets.KeybindField;
			wheelTo(ctx, "a keybind field", keybind);
			click(ctx, "a keybind field", keybind);
			if (!ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.KeybindField) findUi(mc, keybind)).listening())) throw new AssertionError("Clicking a keybind field didn't start listening");
			animate(ctx, 200);
			ctx.takeScreenshot(p + "keybind-listening");
			ctx.getInput().pressKey(InputConstants.KEY_K);
			ctx.waitTicks(2);
			String bound = ctx.computeOnClient(mc -> {
				com.stellarclient.ui.widgets.KeybindField k = (com.stellarclient.ui.widgets.KeybindField) findUi(mc, keybind);
				return k.listening() + " " + ((java.util.function.Supplier<InputConstants.Key>) read(k, "get")).get().getName();
			});
			if (!bound.equals("false key.keyboard.k")) throw new AssertionError("Pressing K on a listening keybind field: " + bound);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen)) throw new AssertionError("Pressing a key to bind left the menu");
			// The middle button binds while listening; a right-click clears the binding.
			click(ctx, "the keybind field again", keybind);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
			ctx.waitTicks(2);
			String middle = ctx.computeOnClient(mc -> ((java.util.function.Supplier<InputConstants.Key>) read(findUi(mc, keybind), "get")).get().getName()
				+ " " + InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_MIDDLE).getName());
			if (!middle.split(" ")[0].equals(middle.split(" ")[1])) throw new AssertionError("Middle-click on a listening keybind field bound " + middle);
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(2);
			String cleared = ctx.computeOnClient(mc -> ((java.util.function.Supplier<InputConstants.Key>) read(findUi(mc, keybind), "get")).get().getName());
			if (!cleared.equals(InputConstants.UNKNOWN.getName())) throw new AssertionError("Right-click on a keybind field left " + cleared);
			escape(ctx);
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen s && s.settingsPage() == null)) throw new AssertionError("Esc on the settings page should go back to the grid");
			escape(ctx);
			ctx.waitTicks(2);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen s && s.grid().search.value().isEmpty())) throw new AssertionError("Esc on the grid should clear the search first");
			escape(ctx);
			expectScreen(ctx, null, "Esc on the grid to close the menu");
			ctx.runOnClient(mc -> {
				Modules.CROSSHAIR.resetToDefaults();
				net.minecraft.client.KeyMapping.resetMapping();
			});
			if (resize) {
				guiScale(ctx, 0);
				ctx.getInput().resizeWindow(854, 480);
				ctx.waitTicks(5);
			}

			// ---- Esc menu: Back to Game, Options and back, Edit HUD and back, Tab + Enter.
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in game to open the Stellar pause menu");
			animate(ctx, 400);
			click(ctx, "Back to Game", button("Back to Game"));
			expectScreen(ctx, null, "Back to Game to close the pause menu");
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in game to reopen the pause menu");
			animate(ctx, 400);
			click(ctx, "Options", button("Options"));
			expectScreen(ctx, net.minecraft.client.gui.screens.options.OptionsScreen.class, "Options to open");
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in Options to return to the pause menu");
			animate(ctx, 400);
			click(ctx, "Edit HUD", button("Edit HUD"));
			expectScreen(ctx, HudEditorScreen.class, "Edit HUD to open the editor");
			animate(ctx, 300);
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in the HUD editor to return to the pause menu");
			animate(ctx, 400);
			restCursor(ctx);
			tabTo(ctx, "Button Back to Game");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			expectScreen(ctx, null, "Enter on Back to Game to close the pause menu");

			// ---- Wardrobe (from the pause menu): click a tile, Equip, drag the player round.
			ctx.runOnClient(mc -> Wardrobe.clear());
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "the pause menu");
			animate(ctx, 400);
			click(ctx, "the Cosmetics icon", tooltip("Cosmetics"));
			expectScreen(ctx, WardrobeScreen.class, "the Cosmetics icon to open the Wardrobe");
			animate(ctx, 700);
			java.util.function.Predicate<com.stellarclient.ui.core.Node> tile = n -> n.getClass().getSimpleName().equals("Tile");
			Cosmetic item = ctx.computeOnClient(mc -> (Cosmetic) read(findUi(mc, tile), "item"));
			// Since the Stardust store, an unowned item offers Buy instead of Equip: make the first one free for this step.
			ctx.runOnClient(mc -> com.stellarclient.cosmetics.Stardust.receiveForTest(
				"{\"stardust\":420,\"owned\":[\"SOLITUDE\",\"TORII\",\"GOLDEN_HOUR\",\"KOI\"],\"prices\":{\"" + item.name() + "\":0},\"earnedToday\":64,\"dailyCap\":240}"));
			animate(ctx, 200);
			click(ctx, "the first tile", tile);
			animate(ctx, 300);
			String equipText = ctx.computeOnClient(mc -> describe(findUi(mc, n -> n instanceof com.stellarclient.ui.widgets.Button b && b.text().startsWith("Equip"))));
			if (!equipText.equals("Button Equip " + item.displayName)) throw new AssertionError("After clicking " + item.displayName + " the button reads " + equipText);
			click(ctx, "Equip", button("Equip " + item.displayName));
			if (!ctx.computeOnClient(mc -> Wardrobe.isEquipped(item))) throw new AssertionError("Equip didn't put on " + item.displayName);
			animate(ctx, 400);
			ctx.takeScreenshot(p + "wardrobe-equipped");
			java.util.function.Predicate<com.stellarclient.ui.core.Node> avatar = n -> n instanceof com.stellarclient.ui.widgets.AvatarView;
			float angleBefore = ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.AvatarView) findUi(mc, avatar)).spinner().angle());
			float[] av = box(ctx, avatar);
			drag(ctx, av[0] + av[2] / 2f, av[1] + av[3] / 2f, av[0] + av[2] / 2f + 50, av[1] + av[3] / 2f, 5, false);
			float angleAfter = ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.AvatarView) findUi(mc, avatar)).spinner().angle());
			if (Math.abs(angleAfter - angleBefore) < 10) throw new AssertionError("Dragging the player didn't spin it: " + angleBefore + " -> " + angleAfter);
			animate(ctx, 300);
			ctx.takeScreenshot(p + "wardrobe-spun");
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in the Wardrobe to return to the pause menu");
			ctx.runOnClient(mc -> Wardrobe.clear());
			// Back to the wallet the rest of the test expects (normal prices).
			ctx.runOnClient(mc -> com.stellarclient.cosmetics.Stardust.receiveForTest(
				"{\"stardust\":420,\"owned\":[\"SOLITUDE\",\"TORII\",\"GOLDEN_HOUR\",\"KOI\"],\"prices\":{},\"earnedToday\":64,\"dailyCap\":240}"));
			animate(ctx, 400);

			// ---- Profiles: type a name, click Save.
			click(ctx, "the Profiles icon", tooltip("Profiles"));
			expectScreen(ctx, ProfilesScreen.class, "the Profiles icon to open Profiles");
			animate(ctx, 400);
			click(ctx, "the profile name field", n -> n instanceof com.stellarclient.ui.widgets.TextField);
			ctx.getInput().typeChars("Real Input");
			click(ctx, "Save current setup", button("Save current setup"));
			animate(ctx, 300);
			if (ctx.computeOnClient(mc -> Profiles.get("Real Input")) == null) throw new AssertionError("Typing a name and clicking Save didn't save a profile");
			ctx.takeScreenshot(p + "profiles-saved");
			escape(ctx);
			expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in Profiles to return to the pause menu");
			ctx.runOnClient(mc -> Profiles.delete("Real Input"));
			animate(ctx, 400);

			// ---- Social against the local dev server: the tabs, typing a name, Add.
			Process bots = startBots();
			if (bots == null) System.out.println("[stellar-test] Real-input Social steps skipped: no Node.js dev server");
			else try {
				ctx.runOnClient(mc -> {
					System.setProperty("stellar.social.url", "ws://127.0.0.1:" + BOTS_PORT);
					SocialClient.stop();
					SocialClient.start();
				});
				waitFor(ctx, SocialClient::online, "Stellar Social to connect");
				click(ctx, "the Stellar friends icon", tooltip("Stellar friends"));
				expectScreen(ctx, SocialScreen.class, "the friends icon to open Social");
				animate(ctx, 500);
				java.util.function.Predicate<com.stellarclient.ui.core.Node> party = n -> n instanceof com.stellarclient.ui.widgets.Pill pl && pl.text().equals("Party");
				click(ctx, "the Party tab", party);
				if (!ctx.computeOnClient(mc -> (boolean) read(mc.gui.screen(), "partyTab"))) throw new AssertionError("Clicking Party didn't switch tabs");
				animate(ctx, 300);
				ctx.takeScreenshot(p + "social-party");
				click(ctx, "the Friends tab", n -> n instanceof com.stellarclient.ui.widgets.Pill pl && pl.text().equals("Friends"));
				if (ctx.computeOnClient(mc -> (boolean) read(mc.gui.screen(), "partyTab"))) throw new AssertionError("Clicking Friends didn't switch back");
				animate(ctx, 300);
				click(ctx, "the add-friend field", n -> n == read(Minecraft().gui.screen(), "addField"));
				ctx.getInput().typeChars("Orion");
				String typed = ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.TextField) read(mc.gui.screen(), "addField")).value());
				if (!typed.equals("Orion")) throw new AssertionError("Typing in the add-friend field gave '" + typed + "'");
				ctx.takeScreenshot(p + "social-typed");
				click(ctx, "Add", button("Add"));
				waitFor(ctx, () -> SocialClient.friendByName("Orion") != null, "Orion to be added from the Add button");
				animate(ctx, 300);
				ctx.takeScreenshot(p + "social-added");
				escape(ctx);
				expectScreen(ctx, com.stellarclient.gui.StellarPauseScreen.class, "Esc in Social to return to the pause menu");
			} finally {
				bots.destroyForcibly();
				ctx.runOnClient(mc -> {
					SocialClient.stop();
					System.clearProperty("stellar.social.url");
				});
			}
			escape(ctx);
			expectScreen(ctx, null, "Esc on the pause menu to go back to the game");
			ctx.runOnClient(StellarClientGameTest::resetAll);
		}
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
		});
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(2, 2);
	}

	/** Presses Tab until the focus lands on the named control (it must get there within one round). */
	private static void tabTo(ClientGameTestContext ctx, String target) {
		List<String> seen = new java.util.ArrayList<>();
		for (int i = 0; i < 30; i++) {
			ctx.getInput().pressKey(InputConstants.KEY_TAB);
			ctx.waitTicks(1);
			String now = ctx.computeOnClient(mc -> describe(ui(mc).focused()));
			if (now.equals(target)) return;
			seen.add(now);
		}
		throw new AssertionError("Tab never reached " + target + "; it went " + seen);
	}

	/** What Singleplayer opens: the world list, or Create World straight away when there are no worlds. */
	private static void expectWorldList(ClientGameTestContext ctx, String what) {
		for (int i = 0; i < 60; i++) {
			if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
				|| mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen)) return;
			ctx.waitTicks(2);
		}
		throw new AssertionError("Expected " + what + "; the screen is " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen())));
	}

	// ---- real-input helpers: find a node on the open toolkit screen, point the real cursor at it, click or drag.

	private static net.minecraft.client.Minecraft Minecraft() {
		return net.minecraft.client.Minecraft.getInstance();
	}

	@SuppressWarnings("unchecked")
	private static <T> T read(Object o, String name) {
		for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
			try {
				java.lang.reflect.Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				return (T) f.get(o);
			} catch (NoSuchFieldException e) {
				// look in the superclass
			} catch (IllegalAccessException e) {
				throw new AssertionError(e);
			}
		}
		throw new AssertionError("No field " + name + " on " + o.getClass().getName());
	}

	private static com.stellarclient.ui.core.UiRoot ui(net.minecraft.client.Minecraft mc) {
		return mc.gui.screen() instanceof com.stellarclient.ui.core.UiScreen s ? read(s, "root") : null;
	}

	private static StellarMenuScreen menu(net.minecraft.client.Minecraft mc) {
		return (StellarMenuScreen) mc.gui.screen();
	}

	/** Every shown node matching, top overlay first, then the screen's tree in drawing order. */
	private static List<com.stellarclient.ui.core.Node> findAllUi(net.minecraft.client.Minecraft mc, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		List<com.stellarclient.ui.core.Node> out = new java.util.ArrayList<>();
		com.stellarclient.ui.core.UiRoot r = ui(mc);
		if (r == null) return out;
		List<com.stellarclient.ui.core.Overlay> overlays = read(r, "overlays");
		for (int i = overlays.size() - 1; i >= 0; i--) {
			if (!overlays.get(i).closing()) collect(overlays.get(i), p, out);
		}
		collect(r.tree, p, out);
		return out;
	}

	private static com.stellarclient.ui.core.Node findUi(net.minecraft.client.Minecraft mc, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		List<com.stellarclient.ui.core.Node> all = findAllUi(mc, p);
		return all.isEmpty() ? null : all.getFirst();
	}

	private static void collect(com.stellarclient.ui.core.Node n, java.util.function.Predicate<com.stellarclient.ui.core.Node> p, List<com.stellarclient.ui.core.Node> out) {
		if (!n.visible) return;
		if (p.test(n)) out.add(n);
		for (com.stellarclient.ui.core.Node c : n.children()) collect(c, p, out);
	}

	private static String describe(com.stellarclient.ui.core.Node n) {
		if (n == null) return "nothing";
		if (n instanceof com.stellarclient.ui.widgets.Button b) return "Button " + b.text();
		return n.getClass().getSimpleName() + (n.tooltip() != null ? " (" + n.tooltip() + ")" : "");
	}

	private static java.util.function.Predicate<com.stellarclient.ui.core.Node> button(String text) {
		return n -> n instanceof com.stellarclient.ui.widgets.Button b && b.text().equals(text);
	}

	private static java.util.function.Predicate<com.stellarclient.ui.core.Node> tooltip(String text) {
		return n -> text.equals(n.tooltip()) && n.interactive();
	}

	/** Screen box (GUI px: x, y, w, h) of the first shown node matching. */
	private static float[] box(ClientGameTestContext ctx, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		float[] b = ctx.computeOnClient(mc -> {
			com.stellarclient.ui.core.Node n = findUi(mc, p);
			return n == null ? null : new float[] {n.x - n.scrollOffsetX(), n.y - n.scrollOffsetY(), n.w, n.h};
		});
		if (b == null) throw new AssertionError("Nothing on screen matches");
		return b;
	}

	/**
	 * Moves the real cursor to the middle of a control, after checking that the control is what the mouse
	 * would hit there (not covered, not scrolled away).
	 */
	private static void pointAt(ClientGameTestContext ctx, String what, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		Object[] r = ctx.computeOnClient(mc -> {
			com.stellarclient.ui.core.Node n = findUi(mc, p);
			if (n == null) return new Object[] {"not on screen (" + mc.gui.screen() + ")"};
			float cx = n.x - n.scrollOffsetX() + n.w / 2f;
			float cy = n.y - n.scrollOffsetY() + n.h / 2f;
			com.stellarclient.ui.core.Node top = ui(mc).pick(cx, cy);
			if (top != n) return new Object[] {"the mouse would hit " + describe(top) + " at its centre"};
			return new Object[] {null, cx, cy};
		});
		if (r[0] != null) throw new AssertionError(what + ": " + r[0]);
		moveCursor(ctx, (float) r[1], (float) r[2]);
	}

	private static void moveCursor(ClientGameTestContext ctx, float guiX, float guiY) {
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(guiX * scale, guiY * scale);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, String what, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		pointAt(ctx, what, p);
		pressLeft(ctx);
	}

	private static void clickAt(ClientGameTestContext ctx, float guiX, float guiY) {
		moveCursor(ctx, guiX, guiY);
		pressLeft(ctx);
	}

	private static void pressLeft(ClientGameTestContext ctx) {
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	/** Left-drag in GUI px, in {@code steps} moves; {@code hold} keeps the button down a moment at the end (snap guides). */
	private static void drag(ClientGameTestContext ctx, float x0, float y0, float x1, float y1, int steps, boolean hold) {
		moveCursor(ctx, x0, y0);
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		for (int i = 1; i <= steps; i++) {
			ctx.getInput().setCursorPos((x0 + (x1 - x0) * i / steps) * scale, (y0 + (y1 - y0) * i / steps) * scale);
			ctx.waitTick();
		}
		if (hold) animate(ctx, 200);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	private static void escape(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	/** Waits for a screen of this type (null: no screen, back in the game). */
	private static void expectScreen(ClientGameTestContext ctx, Class<?> type, String what) {
		for (int i = 0; i < 60; i++) {
			if (ctx.computeOnClient(mc -> type == null ? mc.gui.screen() == null : type.isInstance(mc.gui.screen()))) return;
			ctx.waitTicks(2);
		}
		String now = ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen()));
		throw new AssertionError("Expected " + what + "; the screen is " + now);
	}

	/** Scrolls the mouse wheel over the control's scroll area until the control can be clicked. */
	private static void wheelTo(ClientGameTestContext ctx, String what, java.util.function.Predicate<com.stellarclient.ui.core.Node> p) {
		for (int i = 0; i < 40; i++) {
			float[] r = ctx.computeOnClient(mc -> {
				com.stellarclient.ui.core.Node n = findUi(mc, p);
				if (n == null) return null;
				float cx = n.x - n.scrollOffsetX() + n.w / 2f;
				float cy = n.y - n.scrollOffsetY() + n.h / 2f;
				if (ui(mc).pick(cx, cy) == n) return new float[] {0};
				com.stellarclient.ui.core.Node sp = n.parent();
				while (sp != null && !(sp instanceof com.stellarclient.ui.core.ScrollPanel)) sp = sp.parent();
				if (sp == null) return new float[] {2};
				float sx = sp.x - sp.scrollOffsetX(), sy = sp.y - sp.scrollOffsetY();
				return new float[] {1, sx + sp.w / 2f, sy + sp.h / 2f, cy > sy + sp.h / 2f ? -1 : 1};
			});
			if (r == null) throw new AssertionError(what + ": not on screen");
			if (r[0] == 0) return;
			if (r[0] == 2) throw new AssertionError(what + ": covered, and not in a scroll area");
			moveCursor(ctx, r[1], r[2]);
			ctx.getInput().scroll(r[3]);
			animate(ctx, 150);
		}
		throw new AssertionError(what + ": the mouse wheel never brought it into view");
	}

	/** True for the control of one of the open settings page's own module settings (not Enabled, the key or the preview). */
	private static boolean ownSetting(com.stellarclient.ui.core.Node n) {
		com.stellarclient.gui.menu.ModSettingsPage page = menu(Minecraft()).settingsPage();
		if (page == null) return false;
		for (com.stellarclient.setting.Setting<?> s : page.module.settings()) {
			com.stellarclient.ui.widgets.SettingRow r = page.rowFor(s);
			if (r != null && r.control() == n) return true;
		}
		return false;
	}

	/** Every setting of a module, plus on/off and its key and key mode. */
	private static String settingsOf(com.stellarclient.module.Module m) {
		StringBuilder b = new StringBuilder("enabled=" + m.enabled + ";key=" + m.bind().key().getName() + ";mode=" + m.bind().mode() + ";");
		for (com.stellarclient.setting.Setting<?> s : m.settings()) b.append(s.id()).append('=').append(s.toJson()).append(';');
		return b.toString();
	}

	private static String expectChange(ClientGameTestContext ctx, String before, String what) {
		String now = ctx.computeOnClient(mc -> settingsOf(Modules.CROSSHAIR));
		if (now.equals(before)) throw new AssertionError(what + " didn't change any Crosshair setting");
		return now;
	}

	/** Rests the mouse left of the column, over nothing (the player model turns towards it, as it does when you use the buttons). */
	private static void restCursor(ClientGameTestContext ctx) {
		double[] at = ctx.computeOnClient(mc -> new double[] {mc.getWindow().getScreenWidth() * 0.25, mc.getWindow().getScreenHeight() * 0.45});
		ctx.getInput().setCursorPos(at[0], at[1]);
	}

	private static void guiScale(ClientGameTestContext ctx, int scale) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
	}

	private static void titleHover(ClientGameTestContext ctx, String part, long ms) {
		double[] at = ctx.computeOnClient(mc -> {
			float[] c = ((com.stellarclient.gui.StellarTitleScreen) mc.gui.screen()).centreOf(part);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		animate(ctx, ms);
	}

	private static void pauseHover(ClientGameTestContext ctx, String label, long ms) {
		double[] at = ctx.computeOnClient(mc -> {
			float[] c = ((com.stellarclient.gui.StellarPauseScreen) mc.gui.screen()).centreOf(label);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		animate(ctx, ms);
	}

	private static void demo(ClientGameTestContext ctx, java.util.function.Consumer<com.stellarclient.ui.demo.UiDemoScreen> action) {
		ctx.runOnClient(mc -> action.accept((com.stellarclient.ui.demo.UiDemoScreen) mc.gui.screen()));
	}

	/** Lets {@code ms} of wall-clock time pass in 50 ms frames, so toolkit animations (wall-clock based) run. */
	private static void animate(ClientGameTestContext ctx, long ms) {
		for (long t = 0; t < ms; t += 50) settle(ctx, 50);
	}

	/** Lets wall-clock time pass on the client thread, then draws a frame. */
	private static void settle(ClientGameTestContext ctx, long ms) {
		ctx.runOnClient(mc -> {
			try {
				Thread.sleep(ms);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		ctx.waitTicks(1);
	}


	/** Crosshair indicators against a zombie: target info, charge ring after a swing, markers and hit arcs. */
	private static void crosshairIndicators(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("fill -6 99 -12 6 99 6 minecraft:grass_block");
		world.getServer().runCommand("fill -6 100 -12 6 106 6 minecraft:air");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		world.getServer().runCommand("summon minecraft:zombie 0 100 -2.6 {NoAI:1b,Rotation:[0f,0f],Health:14f}");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR_INDICATORS.setEnabled(true);
			mc.player.setXRot(18);
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot("ind-1-target");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.takeScreenshot("ind-2-hit-and-charge");
		ctx.runOnClient(mc -> Modules.CROSSHAIR_INDICATORS.onHit(true));
		ctx.takeScreenshot("ind-3-crit");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR_INDICATORS.onKill();
			// hits from your left and from behind
			double yaw = Math.toRadians(mc.player.getYRot());
			// your left is (cos yaw, sin yaw); behind you is (sin yaw, -cos yaw)
			Modules.CROSSHAIR_INDICATORS.hurtFromForTest(Math.atan2(Math.sin(yaw), Math.cos(yaw)));
			Modules.CROSSHAIR_INDICATORS.hurtFromForTest(Math.atan2(-Math.cos(yaw), Math.sin(yaw)));
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("ind-4-kill-and-hurt");
		ctx.runOnClient(mc -> Modules.CROSSHAIR_INDICATORS.setEnabled(false));
	}

	/** Bow Charge while drawing a bow: red just after you start, orange nearly drawn, green when full. */
	private static void bowCharge(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("kill @e[type=minecraft:zombie]");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:bow");
		world.getServer().runCommand("give @a minecraft:arrow 16");
		ctx.runOnClient(mc -> mc.player.setXRot(-4));
		ctx.waitTicks(5);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		int[] at = {3, 16, 26};
		int[] want = {0xFFFF4A4A, 0xFFFF9A2E, 0xFF5BE37A};
		String[] name = {"bow-1-fresh", "bow-2-almost", "bow-3-done"};
		int waited = 0;
		for (int i = 0; i < at.length; i++) {
			ctx.waitTicks(at[i] - waited);
			waited = at[i];
			int c = ctx.computeOnClient(mc -> com.stellarclient.pvp.BowChargeModule.color(com.stellarclient.pvp.BowChargeModule.charge(mc.player, 0)));
			ctx.takeScreenshot(name[i]);
			if (c != want[i]) throw new AssertionError(name[i] + ": colour " + Integer.toHexString(c));
		}
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(2);
		float after = ctx.computeOnClient(mc -> com.stellarclient.pvp.BowChargeModule.charge(mc.player, 0));
		if (after >= 0) throw new AssertionError("Bow Charge still showing after the shot");
	}

	/**
	 * The Stellar PvP pack is listed, turns on, and supplies the fire and attack indicator textures; then
	 * screenshots of low fire, the charging bar, the full ring and the hotbar indicator.
	 */
	private static void stellarPack(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String id = ctx.computeOnClient(mc -> mc.getResourcePackRepository().getAvailableIds().stream()
			.filter(p -> p.contains("stellar_pvp")).findFirst().orElse(null));
		if (id == null) throw new AssertionError("Stellar PvP pack isn't listed in Resource Packs");
		ctx.runOnClient(mc -> {
			mc.getResourcePackRepository().addPack(id);
			mc.options.updateResourcePacks(mc.getResourcePackRepository());
		});
		ctx.waitTicks(100);
		for (String tex : new String[] {"textures/block/fire_1.png", "textures/block/soul_fire_0.png",
			"textures/gui/sprites/hud/hotbar_attack_indicator_progress.png"}) {
			String from = ctx.computeOnClient(mc -> mc.getResourceManager().getResource(net.minecraft.resources.Identifier.withDefaultNamespace(tex))
				.map(net.minecraft.server.packs.resources.Resource::sourcePackId).orElse("missing"));
			if (!from.contains("stellar_pvp")) throw new AssertionError(tex + " comes from " + from + ", not the Stellar PvP pack");
		}
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("fill -6 99 -12 6 99 2 minecraft:netherrack");
		world.getServer().runCommand("fill -6 100 -12 6 104 2 minecraft:air");
		world.getServer().runCommand("tp @a 0 100 0 180 10");
		world.getServer().runCommand("fill -3 100 -6 -1 100 -4 minecraft:fire");
		world.getServer().runCommand("fill 1 99 -6 3 99 -4 minecraft:soul_soil");
		world.getServer().runCommand("fill 1 100 -6 3 100 -4 minecraft:soul_fire");
		world.getServer().runCommand("effect give @a minecraft:fire_resistance 60 0 true");
		ctx.runOnClient(mc -> {
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(() -> sp.setRemainingFireTicks(400));
		});
		ctx.waitTicks(10);
		if (!ctx.computeOnClient(mc -> mc.player.isOnFire())) throw new AssertionError("Player isn't on fire for the fire screenshot");
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.setEnabled(true));
		float offset = ctx.computeOnClient(mc -> Modules.PVP_OPTIMIZER.fireOffset());
		if (offset != 0) throw new AssertionError("PvP Optimizer still lowers the fire overlay with the Stellar PvP pack on: " + offset);
		ctx.takeScreenshot("pack-1-low-fire");
		double lower = ctx.computeOnClient(mc -> Modules.PVP_OPTIMIZER.fireLower.get());
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.fireLower.set(0.0));
		for (int frame = 0; frame < 3; frame++) {
			ctx.waitTicks(5);
			ctx.takeScreenshot("pack-1b-low-fire-pack-only-" + frame);
		}
		ctx.runOnClient(mc -> {
			Modules.PVP_OPTIMIZER.fireLower.set(lower);
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(sp::clearFire);
		});
		world.getServer().runCommand("fill -6 100 -12 6 104 2 minecraft:air");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:iron_sword");
		world.getServer().runCommand("summon minecraft:mannequin 0 100 -2.5 {Tags:[\"stellar_pack\"],Rotation:[0f,0f]}");
		ctx.runOnClient(mc -> {
			mc.options.attackIndicator().set(net.minecraft.client.AttackIndicatorStatus.CROSSHAIR);
			mc.player.setXRot(10);
		});
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> mc.player.resetAttackStrengthTicker());
		ctx.waitTicks(5);
		ctx.takeScreenshot("pack-2-charging");
		ctx.waitTicks(30);
		ctx.takeScreenshot("pack-3-full");
		ctx.runOnClient(mc -> {
			mc.options.attackIndicator().set(net.minecraft.client.AttackIndicatorStatus.HOTBAR);
			mc.player.resetAttackStrengthTicker();
		});
		ctx.waitTicks(6);
		ctx.takeScreenshot("pack-4-hotbar");
		world.getServer().runCommand("kill @e[tag=stellar_pack]");
	}

	/**
	 * Crosshair Indicators' reach square and coloured attack icon, the Hitboxes module, small flames on burning
	 * arrows and the watermark at the bottom of container screens.
	 */
	/** Screenshots lava-1-haze, lava-2-no-fog, lava-3-vanilla; checks old configs and the arrow flame migration. */
	private static void clearLava(ClientGameTestContext ctx, TestSingleplayerContext world) {
		if (!ctx.computeOnClient(mc -> Modules.CLEAR_LAVA.enabled)) throw new AssertionError("Clear Lava should be on by default");
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("fill -12 99 -30 12 106 6 minecraft:lava");
		world.getServer().runCommand("fill -12 98 -30 12 98 6 minecraft:netherrack");
		world.getServer().runCommand("fill -1 99 -6 1 103 -6 minecraft:gold_block");
		world.getServer().runCommand("fill 4 99 -12 5 104 -12 minecraft:diamond_block");
		world.getServer().runCommand("fill -6 99 -20 -5 105 -20 minecraft:emerald_block");
		world.getServer().runCommand("fill -2 99 -28 2 105 -28 minecraft:obsidian");
		world.getServer().runCommand("effect give @a minecraft:fire_resistance infinite 0 true");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(40);
		//? if >=26.4 {
		/*if (!ctx.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFogType() == net.minecraft.world.level.material.FogType.LAVA))
		*///?} else
		if (!ctx.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.LAVA))
			throw new AssertionError("The camera isn't in lava");
		ctx.takeScreenshot("lava-1-haze");
		ctx.runOnClient(mc -> Modules.CLEAR_LAVA.view.set("No fog"));
		ctx.waitTicks(5);
		ctx.takeScreenshot("lava-2-no-fog");
		ctx.runOnClient(mc -> Modules.CLEAR_LAVA.setEnabled(false));
		ctx.waitTicks(5);
		ctx.takeScreenshot("lava-3-vanilla");
		ctx.runOnClient(mc -> Modules.CLEAR_LAVA.resetToDefaults());
		// Old configs: removed modules are skipped; a saved old-default flame (25) becomes 50, another size stays.
		String cfg = ctx.computeOnClient(mc -> {
			com.stellarclient.config.StellarConfig.applyModules(com.google.gson.JsonParser.parseString(
				"{\"auto_gg\":{\"enabled\":true,\"settings\":{\"delay\":1}},\"custom_music\":{\"enabled\":true},\"now_playing\":{\"enabled\":true,\"x\":4},"
					+ "\"pvp_optimizer\":{\"settings\":{\"arrow_flame\":25}}}").getAsJsonObject());
			double a = Modules.PVP_OPTIMIZER.arrowFlame.get();
			com.stellarclient.config.StellarConfig.applyModules(com.google.gson.JsonParser.parseString(
				"{\"pvp_optimizer\":{\"settings\":{\"arrow_flame\":40}}}").getAsJsonObject());
			double b = Modules.PVP_OPTIMIZER.arrowFlame.get();
			Modules.PVP_OPTIMIZER.resetToDefaults();
			return a + " " + b + " " + Modules.PVP_OPTIMIZER.arrowFlame.get();
		});
		if (!cfg.equals("50.0 40.0 50.0")) throw new AssertionError("Old config flame sizes: " + cfg);
		world.getServer().runCommand("fill -12 99 -30 12 106 6 minecraft:air");
	}

	private static void newPvp(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("fill -6 100 -12 6 104 2 minecraft:air");
		world.getServer().runCommand("tp @a 0 100 0 180 5");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:iron_sword");
		//? if >=1.21.9 {
		world.getServer().runCommand("summon minecraft:mannequin 0 100 -2.2 {Tags:[\"stellar_new\"],Rotation:[0f,0f]}");
		//?} else {
		/*// No mannequins before 1.21.9: a zombie that stands still does the same job.
		world.getServer().runCommand("summon minecraft:zombie 0 100 -2.2 {Tags:[\"stellar_new\"],Rotation:[0f,0f],NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		*///?}
		ctx.runOnClient(mc -> {
			mc.options.attackIndicator().set(net.minecraft.client.AttackIndicatorStatus.CROSSHAIR);
			Modules.CROSSHAIR_INDICATORS.setEnabled(true);
			Modules.CROSSHAIR_INDICATORS.squareTargets.set("Players and mobs");
		});
		ctx.waitTicks(20);
		if (!ctx.computeOnClient(mc -> Modules.CROSSHAIR_INDICATORS.squareActive(mc))) throw new AssertionError("No square crosshair with a target 2 blocks away");
		ctx.takeScreenshot("new-1-square-in-reach");
		for (String shape : new String[] {"Classic", "Brackets", "Tight corners", "Diamond", "X", "Dots", "Bold diamond", "Square"}) {
			ctx.runOnClient(mc -> Modules.CROSSHAIR_INDICATORS.reachStyle.set(shape));
			ctx.waitTicks(2);
			ctx.takeScreenshot("shape-" + shape.toLowerCase().replace(' ', '-'));
			boolean hides = ctx.computeOnClient(mc -> Modules.CROSSHAIR_INDICATORS.hidesCrosshair(mc));
			if (hides != shape.equals("Square")) throw new AssertionError(shape + ": crosshair hidden = " + hides);
		}
		ctx.runOnClient(mc -> Modules.CROSSHAIR_INDICATORS.squareTargets.set("Players"));
		if (ctx.computeOnClient(mc -> Modules.CROSSHAIR_INDICATORS.squareActive(mc))) throw new AssertionError("Square crosshair on a non-player with Players only");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR_INDICATORS.squareTargets.set("Players and mobs");
			Modules.CROSSHAIR_INDICATORS.reachDistance.set(1.0);
		});
		if (ctx.computeOnClient(mc -> Modules.CROSSHAIR_INDICATORS.squareActive(mc))) throw new AssertionError("Square crosshair past the chosen distance");
		ctx.waitTicks(2);
		ctx.takeScreenshot("new-2-out-of-reach");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR_INDICATORS.reachDistance.set(3.0);
			mc.player.resetAttackStrengthTicker();
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("new-3-icon-fresh");
		ctx.waitTicks(6);
		ctx.takeScreenshot("new-4-icon-almost");
		ctx.waitTicks(20);
		ctx.takeScreenshot("new-5-icon-ready");
		int[] cols = {com.stellarclient.pvp.CrosshairIndicatorsModule.chargeColor(0.2f), com.stellarclient.pvp.CrosshairIndicatorsModule.chargeColor(0.7f),
			com.stellarclient.pvp.CrosshairIndicatorsModule.chargeColor(1f)};
		if (cols[0] != 0xFFFF4A4A || cols[1] != 0xFFFF9A2E || cols[2] != 0xFF5BE37A) throw new AssertionError("Attack icon colours are off");
		// Totem pops a server fakes with only the sound still count, once per pop
		ctx.runOnClient(mc -> com.stellarclient.pvp.CombatTracker.clearTotemPops());
		world.getServer().runCommand("playsound minecraft:item.totem.use player @a 0 100 -2.2");
		ctx.waitTicks(5);
		world.getServer().runCommand("playsound minecraft:item.totem.use player @a 0 100 -2.2");
		ctx.waitTicks(20);
		world.getServer().runCommand("playsound minecraft:item.totem.use player @a 0 100 -2.2");
		ctx.waitTicks(5);
		int soundPops = ctx.computeOnClient(mc -> {
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				if (GameTestCompat.isMannequin(e)) return com.stellarclient.pvp.CombatTracker.totemPops(e);
			}
			return -1;
		});
		if (soundPops != 2) throw new AssertionError("Totem sounds near the mannequin counted " + soundPops + " pops, expected 2");
		// Hitboxes, without F3+B
		world.getServer().runCommand("summon minecraft:zombie 2 100 -4 {NoAI:1b,Tags:[\"stellar_new\"]}");
		world.getServer().runCommand("summon minecraft:arrow -1.5 101.2 -2.5 {NoGravity:1b,Fire:2000s,Tags:[\"stellar_new\"]}");
		ctx.runOnClient(mc -> {
			com.stellarclient.pvp.HitboxesModule.persistForTest = 400;
			Modules.HITBOXES.setEnabled(true);
		});
		ctx.waitTicks(15);
		ctx.takeScreenshot("new-6-hitboxes");
		ctx.runOnClient(mc -> {
			Modules.HITBOXES.fill.set(true);
			Modules.HITBOXES.eyeLine.set(true);
			Modules.HITBOXES.lookDirection.set(true);
			Modules.HITBOXES.mobs.set(false);
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("new-7-hitboxes-fill-no-mobs");
		ctx.runOnClient(mc -> {
			Modules.HITBOXES.resetToDefaults();
			com.stellarclient.pvp.HitboxesModule.persistForTest = 0;
		});
		ctx.waitTicks(12);
		// Burning arrow: half-size flame, then vanilla size
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.setEnabled(true));
		if (Math.abs(ctx.computeOnClient(mc -> Modules.PVP_OPTIMIZER.arrowFlameScale()) - 0.5f) > 0.001f) throw new AssertionError("Arrow flame isn't half size by default");
		ctx.waitTicks(3);
		ctx.takeScreenshot("new-8-arrow-flame-half");
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.arrowFlame.set(100.0));
		ctx.waitTicks(3);
		ctx.takeScreenshot("new-9-arrow-flame-vanilla");
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.arrowFlame.set(50.0));
		world.getServer().runCommand("kill @e[tag=stellar_new]");
		// Watermark at the bottom of the screen
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(ctx.computeOnClient(mc -> mc.player)));
		ctx.waitTicks(5);
		ctx.takeScreenshot("new-10-inventory-watermark");
		ctx.setScreen(() -> null);
		world.getServer().runCommand("setblock 0 100 -2 minecraft:crafting_table");
		ctx.runOnClient(mc -> mc.player.setXRot(40));
		ctx.waitTicks(5);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(10);
		ctx.takeScreenshot("new-11-crafting-watermark");
		ctx.setScreen(() -> null);
	}

	/**
	 * Someone else's shield: green while it works, red once the server plays the shield-disabled sound where
	 * they stand (what an axe hit on their shield sends everyone).
	 */
	private static void othersShield(ClientGameTestContext ctx, TestSingleplayerContext world) {
		if (!GameTestCompat.MANNEQUINS) {
			System.out.println("[indicators] SKIP another player's shield: no mannequins before 1.21.9");
			return;
		}
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		world.getServer().runCommand("summon minecraft:mannequin 0 100 -2.2 {Tags:[\"stellar_shield\"],Rotation:[0f,0f],equipment:{offhand:{id:\"minecraft:shield\",count:1}}}");
		ctx.runOnClient(mc -> mc.player.setXRot(20));
		ctx.waitTicks(20);
		int id = ctx.computeOnClient(mc -> {
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				if (GameTestCompat.isMannequin(e)) return e.getId();
			}
			return -1;
		});
		if (id < 0) throw new AssertionError("No mannequin to hold the shield");
		ctx.takeScreenshot("shield-1-ready");
		world.getServer().runCommand("playsound minecraft:item.shield.break player @a 0 100 -2.2");
		ctx.waitTicks(3);
		boolean down = ctx.computeOnClient(mc -> mc.level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e && "down".equals(Modules.SHIELD_COLORS.downState(e)));
		ctx.takeScreenshot("shield-2-disabled");
		if (!down) throw new AssertionError("Didn't notice the mannequin's shield being disabled");
		world.getServer().runCommand("kill @e[tag=stellar_shield]");
	}

	/**
	 * Combat visuals: hitboxes per entity kind (and hidden for invisible mobs), the custom block outline with its
	 * fill, TNT and TNT minecart countdowns (Hitboxes is tested in the "pack" mode), the hurt camera at 0% and 100%, and each Jump Reset result.
	 * Screenshots: cv-*.
	 */
	private static void combatVisuals(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("difficulty easy");
		server.runCommand("fill -8 99 -14 8 99 6 minecraft:grass_block");
		server.runCommand("fill -8 100 -14 8 108 6 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 100 0.5 180 0");
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setXRot(18);
		});

		// Block outline: a stone block in front of you, filled, then a thick red one on stairs.
		server.runCommand("kill @e[type=!player]");
		server.runCommand("setblock 0 100 -3 minecraft:stone");
		server.runCommand("setblock 1 100 -3 minecraft:oak_stairs");
		ctx.waitTicks(25); // let the killed mobs finish dying
		server.runCommand("kill @e[type=minecraft:item]");
		ctx.runOnClient(mc -> {
			Modules.BLOCK_OUTLINE.setEnabled(true);
			Modules.BLOCK_OUTLINE.fill.set(true);
			mc.player.setYRot(180);
			mc.player.setXRot(20.5f);
		});
		ctx.waitTicks(5);
		String outlined = ctx.computeOnClient(mc -> String.valueOf(Modules.BLOCK_OUTLINE.lastDrawn));
		if (!outlined.equals(String.valueOf(new net.minecraft.core.BlockPos(0, 100, -3)))) throw new AssertionError("Block outline drew " + outlined);
		ctx.takeScreenshot("cv-3-block-outline-fill");
		ctx.runOnClient(mc -> {
			Modules.BLOCK_OUTLINE.fill.set(false);
			Modules.BLOCK_OUTLINE.color.set(0xFFF87171);
			Modules.BLOCK_OUTLINE.thickness.set(5.0);
			mc.player.setYRot(198);
			mc.player.setXRot(19.5f);
		});
		ctx.waitTicks(5);
		String stairs = ctx.computeOnClient(mc -> String.valueOf(Modules.BLOCK_OUTLINE.lastDrawn));
		if (!stairs.equals(String.valueOf(new net.minecraft.core.BlockPos(1, 100, -3)))) throw new AssertionError("Block outline on the stairs drew " + stairs);
		ctx.takeScreenshot("cv-4-block-outline-thick");
		ctx.runOnClient(mc -> Modules.BLOCK_OUTLINE.resetToDefaults());
		ctx.waitTicks(2);
		if (ctx.computeOnClient(mc -> Modules.BLOCK_OUTLINE.lastDrawn) != null) throw new AssertionError("Block outline still drawn after switching off");
		server.runCommand("setblock 0 100 -3 minecraft:air");
		server.runCommand("setblock 1 100 -3 minecraft:air");

		// TNT Timer: lit TNT and a primed TNT minecart, green at first and red near the end.
		server.runCommand("summon minecraft:tnt 2.5 100 -6.5 {fuse:80}");
		server.runCommand("summon minecraft:tnt_minecart -1.5 100 -6.5");
		server.runOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.TNT_MINECART, e -> true)
			.forEach(cart -> cart.primeFuse(null)));
		ctx.runOnClient(mc -> {
			Modules.TNT_TIMER.setEnabled(true);
			mc.player.setYRot(180);
			mc.player.setXRot(12);
		});
		ctx.waitTicks(20);
		String early = ctx.computeOnClient(mc -> {
			StringBuilder out = new StringBuilder();
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				float left = Modules.TNT_TIMER.fuseLeft(e, 0);
				if (left >= 0) out.append(Modules.TNT_TIMER.label(left)).append(' ');
			}
			return Modules.TNT_TIMER.shown + ": " + out.toString().trim();
		});
		if (!early.startsWith("2: ")) throw new AssertionError("TNT Timer: " + early + " (want 2 timers)");
		for (String t : early.substring(3).split(" ")) {
			double secs = Double.parseDouble(t.replace("s", ""));
			if (secs < 2.0 || secs > 3.8) throw new AssertionError("TNT Timer after one second shows " + t);
		}
		int green = com.stellarclient.visual.TntTimerModule.color(70), red = com.stellarclient.visual.TntTimerModule.color(5);
		if (((green >> 8) & 0xFF) <= ((green >> 16) & 0xFF) || ((red >> 16) & 0xFF) <= ((red >> 8) & 0xFF)) {
			throw new AssertionError("TNT Timer colours: " + Integer.toHexString(green) + " / " + Integer.toHexString(red));
		}
		ctx.takeScreenshot("cv-5-tnt-timer");
		ctx.waitTicks(38);
		ctx.takeScreenshot("cv-6-tnt-timer-red");
		server.runCommand("kill @e[type=minecraft:tnt]");
		server.runCommand("kill @e[type=minecraft:tnt_minecart]");
		ctx.runOnClient(mc -> Modules.TNT_TIMER.resetToDefaults());

		// Hurt Camera: a real hit at 0% (the view stays level) and at 100% (vanilla's tilt).
		server.runCommand("summon minecraft:husk 0.5 100 -2.5 {NoAI:1b,Rotation:[0f,0f],PersistenceRequired:1b}");
		double vanillaTilt = ctx.computeOnClient(mc -> mc.options.damageTiltStrength().get());
		ctx.runOnClient(mc -> {
			Modules.HURT_CAMERA.setEnabled(true);
			Modules.HURT_CAMERA.strength.set(0.0);
			com.stellarclient.pvp.JumpResetModule.get().setEnabled(true);
			com.stellarclient.pvp.JumpResetModule.get().testReset();
			mc.player.setYRot(180);
			mc.player.setXRot(5);
		});
		ctx.waitTicks(10);
		server.runCommand("damage @p 1 minecraft:mob_attack by @e[type=minecraft:husk,limit=1]");
		ctx.waitFor(mc -> mc.player.hurtTime > 0 && mc.player.hurtTime <= 8);
		ctx.takeScreenshot("cv-7-hurt-camera-0");
		if (ctx.computeOnClient(mc -> Modules.HURT_CAMERA.tilt(vanillaTilt)) != 0) throw new AssertionError("Hurt Camera 0% still tilts");
		if (ctx.computeOnClient(mc -> mc.options.damageTiltStrength().get()) != vanillaTilt) throw new AssertionError("Hurt Camera changed vanilla's Damage Tilt");

		// Jump Reset: that real hit with no jump is "No jump", and doesn't count against you.
		ctx.waitTicks(16);
		String noJump = ctx.computeOnClient(mc -> com.stellarclient.pvp.JumpResetModule.get().lastResult() + " " + com.stellarclient.pvp.JumpResetModule.get().attempts());
		if (!noJump.equals("NO_JUMP 0")) throw new AssertionError("Jump Reset after a hit with no jump: " + noJump);

		ctx.runOnClient(mc -> Modules.HURT_CAMERA.strength.set(100.0));
		ctx.waitTicks(10);
		server.runCommand("damage @p 1 minecraft:mob_attack by @e[type=minecraft:husk,limit=1]");
		ctx.waitFor(mc -> mc.player.hurtTime > 0 && mc.player.hurtTime <= 8);
		ctx.takeScreenshot("cv-8-hurt-camera-100");
		ctx.runOnClient(mc -> Modules.HURT_CAMERA.resetToDefaults());
		ctx.waitTicks(30);

		// A jump on the tick the knockback arrives: a jump reset.
		ctx.runOnClient(mc -> {
			com.stellarclient.pvp.JumpResetModule.get().testReset();
			com.stellarclient.pvp.JumpResetModule.get().testHit();
			mc.player.jumpFromGround();
		});
		ctx.waitTicks(2);
		String perfect = ctx.computeOnClient(mc -> com.stellarclient.pvp.JumpResetModule.get().lastResult() + " " + com.stellarclient.pvp.JumpResetModule.get().successes() + "/" + com.stellarclient.pvp.JumpResetModule.get().attempts());
		if (!perfect.equals("PERFECT 1/1")) throw new AssertionError("Jump Reset on time: " + perfect);
		ctx.takeScreenshot("cv-9-jump-reset-perfect");
		ctx.waitTicks(25);

		// Pressing jump three ticks after the hit: late.
		ctx.runOnClient(mc -> com.stellarclient.pvp.JumpResetModule.get().testHit());
		ctx.waitTicks(3);
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		ctx.waitTicks(2);
		String late = ctx.computeOnClient(mc -> com.stellarclient.pvp.JumpResetModule.get().lastResult() + " " + com.stellarclient.pvp.JumpResetModule.get().lastTicks());
		if (!late.startsWith("LATE ") || Integer.parseInt(late.substring(5)) < 2 || Integer.parseInt(late.substring(5)) > 6) {
			throw new AssertionError("Jump Reset pressed late: " + late);
		}
		ctx.takeScreenshot("cv-10-jump-reset-late");
		ctx.waitTicks(25);

		// Jumping just before a real hit: early (you're already in the air when it lands).
		ctx.runOnClient(mc -> mc.player.jumpFromGround());
		ctx.waitTicks(2);
		server.runCommand("damage @p 1 minecraft:mob_attack by @e[type=minecraft:husk,limit=1]");
		ctx.waitFor(mc -> com.stellarclient.pvp.JumpResetModule.get().lastResult() == com.stellarclient.pvp.JumpResetModule.Result.EARLY, 20);
		String rate = ctx.computeOnClient(mc -> com.stellarclient.pvp.JumpResetModule.get().successes() + "/" + com.stellarclient.pvp.JumpResetModule.get().attempts() + " early by "
			+ com.stellarclient.pvp.JumpResetModule.get().lastTicks());
		if (!rate.startsWith("1/3 ")) throw new AssertionError("Jump Reset rate after one of three: " + rate);
		ctx.takeScreenshot("cv-11-jump-reset-early");

		ctx.runOnClient(mc -> {
			com.stellarclient.pvp.JumpResetModule.get().resetToDefaults();
			com.stellarclient.pvp.JumpResetModule.get().testReset();
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		ctx.waitTicks(2);
	}

	/**
	 * Cosmetics close-ups for STELLAR_GAMETEST_ONLY=cosmetics: each outfit (STELLAR_OUTFITS=a,b picks some) from
	 * behind, the side, the front and three-quarters, then running past the camera and just after stopping.
	 */
	private static void cosmeticsLab(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		world.getServer().runCommand("fill -12 100 -40 12 110 12 minecraft:air");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			mc.options.fov().set(55);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		ctx.waitTicks(40);
		if (System.getenv("STELLAR_CLOSEUPS") != null) CosmeticsCloseups.run(ctx, world, System.getenv("STELLAR_CLOSEUPS"));
		java.util.LinkedHashMap<String, Cosmetic[]> outfits = new java.util.LinkedHashMap<>();
		outfits.put("cape", new Cosmetic[] {Cosmetic.EMBER_MOON});
		outfits.put("cape-wings", new Cosmetic[] {Cosmetic.HOLIDAY_KITTEN, Cosmetic.ANGEL_WINGS});
		outfits.put("demon", new Cosmetic[] {Cosmetic.RED_TIDE, Cosmetic.DEMON_WINGS, Cosmetic.VIKING_HELM});
		outfits.put("frost", new Cosmetic[] {Cosmetic.WINTER_AURORA, Cosmetic.FROST_WINGS, Cosmetic.FROST_CROWN, Cosmetic.HOLIDAY_PENGUIN});
		outfits.put("dragon", new Cosmetic[] {Cosmetic.NEBULA, Cosmetic.DRAGON_WINGS, Cosmetic.WIZARD_HAT, Cosmetic.MINI_DRAGON});
		outfits.put("phoenix", new Cosmetic[] {Cosmetic.EMBER_MOON, Cosmetic.PHOENIX_WINGS, Cosmetic.ROYAL_CROWN, Cosmetic.FOX_KIT});
		outfits.put("butterfly", new Cosmetic[] {Cosmetic.GOLDEN_HOUR, Cosmetic.BUTTERFLY_WINGS, Cosmetic.CAT_EARS, Cosmetic.BUMBLEBEE});
		outfits.put("hats1", new Cosmetic[] {Cosmetic.SANTA_HAT, Cosmetic.SNOWMAN});
		outfits.put("hats2", new Cosmetic[] {Cosmetic.REINDEER_ANTLERS, Cosmetic.GINGERBREAD});
		outfits.put("hats3", new Cosmetic[] {Cosmetic.SERAPH_HALO, Cosmetic.GHOSTY});
		outfits.put("hats4", new Cosmetic[] {Cosmetic.TOP_HAT, Cosmetic.OWL});
		outfits.put("hats5", new Cosmetic[] {Cosmetic.STELLAR_HEADSET, Cosmetic.STAR_SPRITE, Cosmetic.JETPACK});
		outfits.put("misc", new Cosmetic[] {Cosmetic.GIFT_PACK, Cosmetic.SLIME});
		outfits.put("misc2", new Cosmetic[] {Cosmetic.KOI, Cosmetic.CANDY_CANES});
		outfits.put("misc3", new Cosmetic[] {Cosmetic.KATANA});
		outfits.put("parrot", new Cosmetic[] {Cosmetic.GOLDEN_HOUR, Cosmetic.PARROT, Cosmetic.LIZARD});
		outfits.put("capybara", new Cosmetic[] {Cosmetic.RED_TIDE, Cosmetic.SLEEPY_CAPYBARA, Cosmetic.ANGEL_WINGS});
		for (Cosmetic c : Cosmetic.values()) if (c.slot == Cosmetic.Slot.AURA) outfits.put("aura-" + c.name().toLowerCase(), new Cosmetic[] {c});
		String only = System.getenv("STELLAR_OUTFITS");
		java.util.Set<String> pick = only == null ? null : java.util.Set.of(only.split(","));
		boolean motion = !"0".equals(System.getenv("STELLAR_MOTION"));
		for (var e : outfits.entrySet()) {
			if (pick != null && !pick.contains(e.getKey())) continue;
			String name = e.getKey();
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				for (Cosmetic c : e.getValue()) Wardrobe.toggle(c);
			});
			world.getServer().runCommand("tp @a 0 100 0 180 0");
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> {
				mc.player.setYRot(180);
				mc.player.setYHeadRot(180);
				mc.player.setYBodyRot(180);
				mc.player.yBodyRotO = 180;
			});
			String[] views = {"back", "side", "front", "three-quarter", "top"};
			float[][] angles = {{180, 22}, {270, 16}, {0, 16}, {225, 24}, {180, 60}};
			for (int i = 0; i < views.length; i++) {
				if (name.startsWith("aura") && i != 0 && i != 3) continue;
				float[] a = angles[i];
				ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, a[0], a[1]));
				ctx.waitTicks(8);
				ctx.takeScreenshot("cos-" + name + "-" + views[i]);
			}
			if (!motion || !(name.startsWith("cape") || name.equals("demon") || name.equals("frost") || name.equals("aura-stardust_trail"))) continue;
			// Running away from the camera's side, then stopping.
			ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, 250, 10));
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(14);
			ctx.takeScreenshot("cos-" + name + "-run");
			ctx.waitTicks(3);
			ctx.takeScreenshot("cos-" + name + "-run2");
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			ctx.waitTicks(3);
			ctx.takeScreenshot("cos-" + name + "-stop");
			ctx.waitTicks(25);
			ctx.takeScreenshot("cos-" + name + "-settle");
		}
		// Shop pictures and 3D models for the launcher.
		int exported = ctx.computeOnClient(mc -> {
			try {
				return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
			} catch (Exception ex) {
				throw new RuntimeException(ex);
			}
		});
		if (exported != Cosmetic.values().length) throw new AssertionError("Exported " + exported + " shop pictures");
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/** STELLAR_BOTS_PORT lets parallel test runs on one machine use different ports. */
	private static final int BOTS_PORT = System.getenv("STELLAR_BOTS_PORT") != null ? Integer.parseInt(System.getenv("STELLAR_BOTS_PORT")) : 8790;

	/** Starts server/dev/bots.js, or returns null (and skips the Social steps) if Node.js isn't available. */
	private static Process startBots() {
		Path dir = Path.of("").toAbsolutePath();
		while (dir != null && !Files.exists(dir.resolve("server/dev/bots.js"))) dir = dir.getParent();
		if (dir == null || !Files.exists(dir.resolve("server/node_modules"))) return null;
		try {
			Process p = new ProcessBuilder("node", "server/dev/bots.js", String.valueOf(BOTS_PORT)).directory(dir.toFile()).redirectErrorStream(true).start();
			BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream()));
			String line = out.readLine();
			if (line == null || !line.startsWith("READY")) {
				p.destroyForcibly();
				return null;
			}
			Thread drain = new Thread(() -> out.lines().forEach(l -> { }));
			drain.setDaemon(true);
			drain.start();
			return p;
		} catch (IOException e) {
			return null;
		}
	}

	private static void waitFor(ClientGameTestContext ctx, BooleanSupplier condition, String what) {
		waitFor(ctx, condition, what, 100);
	}

	private static void waitFor(ClientGameTestContext ctx, BooleanSupplier condition, String what, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return;
			ctx.waitTicks(2);
		}
		throw new AssertionError("Timed out waiting for " + what);
	}
}
//?}
