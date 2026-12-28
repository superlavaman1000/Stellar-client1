package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.emotes.EmoteClips;
import com.stellarclient.emotes.EmoteWheel;
import com.stellarclient.emotes.EmoteWheelScreen;
import com.stellarclient.emotes.Emotes;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Emotes, for STELLAR_GAMETEST_ONLY=emotes: plays every emote on your player and takes a picture at its best
 * moment (em-&lt;emote&gt;), again in armour with a sword, shield, cape and hat, from the side and back, on
 * another player model, and checks that moving and attacking stop an emote. Then the wheel, the Wardrobe and
 * the Store. STELLAR_EMOTES=a,b picks emotes by name (wave, sit...); "frames" adds a strip through each one.
 */
final class EmotesLab {
	private EmotesLab() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		String pickEnv = System.getenv("STELLAR_EMOTES");
		Set<String> pick = pickEnv == null || pickEnv.isBlank() ? Set.of() : Set.of(pickEnv.toLowerCase().split(","));
		boolean frames = pick.contains("frames");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 120 12 minecraft:air");
		server.runCommand("clear @a");
		// Everything owned, so every emote can be played.
		StringBuilder owned = new StringBuilder();
		List<Cosmetic> emotes = new ArrayList<>();
		for (Cosmetic c : Cosmetic.values()) {
			owned.append(owned.isEmpty() ? "" : ",").append('"').append(c.name()).append('"');
			if (c.slot == Cosmetic.Slot.EMOTE) emotes.add(c);
		}
		if (emotes.size() < 12) throw new AssertionError("Only " + emotes.size() + " emotes");
		ctx.runOnClient(mc -> {
			for (Cosmetic c : emotes) if (EmoteClips.of(c) == null) throw new AssertionError(c + " has no animation");
			com.stellarclient.cosmetics.CosmeticModels.await();
			Wardrobe.clear();
			EmoteWheel.reset();
			Stardust.receiveForTest("{\"stardust\":900,\"owned\":[" + owned + "],\"prices\":{},\"earnedToday\":0,\"dailyCap\":240}");
			mc.options.fov().set(58);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.EMOTES.setEnabled(true);
		});
		// A new player's wheel holds the free emotes.
		String wheel = ctx.computeOnClient(mc -> EmoteWheel.count() + " " + EmoteWheel.get(0) + " " + Wardrobe.isEquipped(Cosmetic.EMOTE_WAVE) + " "
			+ Wardrobe.isEquipped(Cosmetic.EMOTE_SIT));
		if (!wheel.equals("4 EMOTE_WAVE true false")) throw new AssertionError("Starting wheel: " + wheel);
		stand(ctx, world);

		// Every emote, plain, from the front-left.
		for (Cosmetic c : emotes) {
			String name = c.name().substring(6).toLowerCase();
			if (!pick.isEmpty() && !pick.contains(name) && !frames) continue;
			if (frames && pick.size() > 1 && !pick.contains(name)) continue;
			view(ctx, 325, 12);
			play(ctx, c, EmoteClips.of(c).still());
			snap(ctx, "em-" + name);
			if (frames) {
				// A strip through the animation, front and side (STELLAR_EMOTE_STEP ticks apart, up to STELLAR_EMOTE_SPAN).
				int step = envInt("STELLAR_EMOTE_STEP", 4), span = envInt("STELLAR_EMOTE_SPAN", 80);
				for (float yaw : new float[] {325, 270}) {
					stopAndStand(ctx, world);
					view(ctx, yaw, 12);
					play(ctx, c, 0);
					int length = (int) Math.min(span, EmoteClips.of(c).length() + (EmoteClips.of(c).loops() ? 20 : 0));
					for (int t = 0; t < length; t += step) {
						snap(ctx, "em-" + name + "-" + (yaw == 325 ? "f" : "s") + (t < 100 ? "0" : "") + (t < 10 ? "0" : "") + t);
						ctx.waitTicks(step);
					}
				}
			}
			stopAndStand(ctx, world);
		}
		String sounds = ctx.computeOnClient(mc -> String.valueOf(Emotes.soundsForTest()));
		if (!sounds.equals("null")) throw new AssertionError("Emote sounds: " + sounds);
		if (pick.isEmpty() || pick.contains("rides")) rides(ctx, world);
		if (pick.isEmpty() || pick.contains("minimal")) minimalParticles(ctx, world);
		if (!pick.isEmpty()) {
			finish(ctx);
			return;
		}

		// In armour with a sword, a shield, a cape, wings and a hat: everything follows the pose.
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.runOnClient(mc -> {
			Modules.COSMETICS.setEnabled(true);
			Modules.COSMETICS.hideHatsUnderHelmets.set(false);
			Wardrobe.toggle(Cosmetic.KOI);
			Wardrobe.toggle(Cosmetic.ROYAL_CROWN);
		});
		ctx.waitTicks(10);
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_WAVE, Cosmetic.EMOTE_SALUTE, Cosmetic.EMOTE_CLAP, Cosmetic.EMOTE_BOW, Cosmetic.EMOTE_SIT,
			Cosmetic.EMOTE_FACEPALM, Cosmetic.EMOTE_VICTORY, Cosmetic.EMOTE_STAR_JUMPS, Cosmetic.EMOTE_SUPERNOVA}) {
			String name = c.name().substring(6).toLowerCase();
			view(ctx, 325, 12);
			play(ctx, c, EmoteClips.of(c).still());
			snap(ctx, "em-gear-" + name);
			stopAndStand(ctx, world);
			view(ctx, 200, 16);
			play(ctx, c, EmoteClips.of(c).still());
			snap(ctx, "em-gear-" + name + "-back");
			stopAndStand(ctx, world);
		}
		view(ctx, 270, 8);
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_SIT, Cosmetic.EMOTE_BOW, Cosmetic.EMOTE_SALUTE, Cosmetic.EMOTE_FACEPALM}) {
			play(ctx, c, EmoteClips.of(c).still());
			snap(ctx, "em-gear-" + c.name().substring(6).toLowerCase() + "-side");
			stopAndStand(ctx, world);
		}
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Modules.COSMETICS.hideHatsUnderHelmets.set(true);
		});

		// Moving stops an emote; so does attacking; a one-off emote ends by itself; a looping one keeps going.
		view(ctx, 325, 12);
		play(ctx, Cosmetic.EMOTE_SIT, 60);
		expect(ctx, "EMOTE_SIT", "sit keeps looping");
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(2);
		expect(ctx, "EMOTE_SIT stopping", "walking stops sit");
		ctx.waitTicks(6);
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		expect(ctx, "none", "sit gone after walking");
		String moving = ctx.computeOnClient(mc -> {
			mc.player.input.keyPresses = new net.minecraft.world.entity.player.Input(true, false, false, false, false, false, false);
			Emotes.clearCooldownForTest();
			String why = Emotes.play(Cosmetic.EMOTE_WAVE);
			mc.player.input.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
			return String.valueOf(why);
		});
		if (!moving.equals("Stand still to emote")) throw new AssertionError("Emote while walking: " + moving);
		stopAndStand(ctx, world);
		play(ctx, Cosmetic.EMOTE_STAR_SHUFFLE, 10);
		//? if >=26.3 {
		ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false));
		//?} else
		/*ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, false));*/
		ctx.waitTicks(2);
		expect(ctx, "EMOTE_STAR_SHUFFLE stopping", "attacking stops a dance");
		stopAndStand(ctx, world);
		play(ctx, Cosmetic.EMOTE_WAVE, 20);
		ctx.runOnClient(mc -> mc.player.hurtTime = 5);
		ctx.waitTicks(1);
		expect(ctx, "EMOTE_WAVE stopping", "being hurt stops an emote");
		stopAndStand(ctx, world);
		play(ctx, Cosmetic.EMOTE_WAVE, 5);
		ctx.waitTicks((int) EmoteClips.of(Cosmetic.EMOTE_WAVE).length());
		expect(ctx, "none", "wave ends by itself");
		// An emote you don't own can't be played, and the module switch turns emotes off.
		String refused = ctx.computeOnClient(mc -> {
			Stardust.receiveForTest("{\"stardust\":0,\"owned\":[],\"prices\":{},\"earnedToday\":0,\"dailyCap\":240}");
			Emotes.clearCooldownForTest();
			String a = Emotes.play(Cosmetic.EMOTE_SIT);
			Stardust.receiveForTest("{\"stardust\":900,\"owned\":[" + owned + "],\"prices\":{},\"earnedToday\":0,\"dailyCap\":240}");
			Modules.EMOTES.setEnabled(false);
			String b = Emotes.play(Cosmetic.EMOTE_WAVE);
			Modules.EMOTES.setEnabled(true);
			return a + " / " + b;
		});
		if (!refused.equals("You don't own Sit / Emotes are turned off")) throw new AssertionError("Refusals: " + refused);

		// "Third person while you emote": first person switches to the front view and back again.
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			Modules.EMOTES.thirdPerson.set(true);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		});
		ctx.waitTicks(4);
		play(ctx, Cosmetic.EMOTE_WAVE, 17);
		String cam = ctx.computeOnClient(mc -> mc.options.getCameraType().name());
		if (!cam.equals("THIRD_PERSON_FRONT")) throw new AssertionError("Camera while emoting: " + cam);
		snap(ctx, "em-third-person-camera");
		ctx.getInput().holdKey(InputConstants.KEY_S);
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(InputConstants.KEY_S);
		cam = ctx.computeOnClient(mc -> mc.options.getCameraType().name());
		if (!cam.equals("FIRST_PERSON")) throw new AssertionError("Camera after the emote: " + cam);
		// Off: the camera stays in first person.
		ctx.runOnClient(mc -> Modules.EMOTES.thirdPerson.set(false));
		stopAndStand(ctx, world);
		play(ctx, Cosmetic.EMOTE_WAVE, 6);
		cam = ctx.computeOnClient(mc -> mc.options.getCameraType().name());
		if (!cam.equals("FIRST_PERSON")) throw new AssertionError("Camera with the option off: " + cam);
		stopAndStand(ctx, world);

		// Another player model emoting beside you (a mannequin stands in for a Stellar player).
		server.runCommand("summon minecraft:mannequin 1.6 100 0.3 {Rotation:[180f,0f]}");
		ctx.waitTicks(10);
		view(ctx, 340, 10);
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_CLAP, Cosmetic.EMOTE_SIT, Cosmetic.EMOTE_ORBIT, Cosmetic.EMOTE_POWER_SURGE, Cosmetic.EMOTE_SHADOW_CLONES}) {
			if (!GameTestCompat.MANNEQUINS) {
				System.out.println("[emotes] SKIP another player emoting: no mannequins before 1.21.9");
				break;
			}
			boolean shown = ctx.computeOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) {
					if (GameTestCompat.isMannequin(e)) return Emotes.showOn((LivingEntity) e, c);
				}
				return false;
			});
			if (!shown) throw new AssertionError("The emote didn't start on the other player");
			ctx.runOnClient(mc -> Emotes.clearCooldownForTest());
			play(ctx, Cosmetic.EMOTE_WAVE, EmoteClips.of(c).still());
			snap(ctx, "em-other-" + c.name().substring(6).toLowerCase());
			stopAndStand(ctx, world);
		}
		// Rock Paper Scissors: the throw comes from the seed sent with the emote, so you and the player watching
		// you see the same one (paper for seed 1, scissors for seed 5).
		for (int seed : new int[] {1, 5}) {
			ctx.runOnClient(mc -> {
				Emotes.clearCooldownForTest();
				Emotes.seedNextForTest(seed);
				Emotes.play(Cosmetic.EMOTE_ROCK_PAPER_SCISSORS);
				for (var e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.decoration.Mannequin m) Emotes.showOn((LivingEntity) m, Cosmetic.EMOTE_ROCK_PAPER_SCISSORS, seed);
				}
			});
			String seeds = ctx.computeOnClient(mc -> {
				int theirs = -1;
				for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.decoration.Mannequin m) theirs = Emotes.seedForTest(m);
				return Emotes.seedForTest(mc.player) + " " + theirs;
			});
			if (!seeds.equals(seed + " " + (GameTestCompat.MANNEQUINS ? seed : -1))) throw new AssertionError("Rock Paper Scissors seeds: " + seeds);
			ctx.waitTicks(52);
			snap(ctx, "em-rps-same-throw-" + seed);
			stopAndStand(ctx, world);
		}
		// With other players' emotes hidden, theirs stops and no new one starts.
		boolean hidden = ctx.computeOnClient(mc -> {
			Modules.EMOTES.showOthers.set(false);
			for (var e : mc.level.entitiesForRendering()) {
				if (GameTestCompat.isMannequin(e)) return Emotes.showOn((LivingEntity) e, Cosmetic.EMOTE_CLAP);
			}
			return true;
		});
		ctx.runOnClient(mc -> Modules.EMOTES.showOthers.set(true));
		if (hidden && GameTestCompat.MANNEQUINS) throw new AssertionError("An emote started with other players' emotes hidden");
		server.runCommand("kill @e[type=minecraft:mannequin]");
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
		ctx.waitTicks(6);

		// The wheel: pointing at Clap, then an empty slot, then playing from it.
		ctx.runOnClient(mc -> {
			EmoteWheel.reset();
			EmoteWheel.set(5, Cosmetic.EMOTE_SUPERNOVA);
			EmoteWheel.set(6, Cosmetic.EMOTE_SIT);
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		ctx.setScreen(EmoteWheelScreen::new);
		ctx.runOnClient(mc -> ((EmoteWheelScreen) mc.gui.screen()).forcedHover = 1);
		ctx.waitTicks(10);
		ctx.takeScreenshot("em-wheel");
		ctx.runOnClient(mc -> ((EmoteWheelScreen) mc.gui.screen()).forcedHover = 4);
		ctx.waitTicks(6);
		ctx.takeScreenshot("em-wheel-empty-slot");
		ctx.runOnClient(mc -> {
			Emotes.clearCooldownForTest();
			((EmoteWheelScreen) mc.gui.screen()).choose(1);
		});
		ctx.waitTicks(9);
		String chosen = ctx.computeOnClient(mc -> (mc.gui.screen() == null) + " " + Emotes.playing());
		if (!chosen.equals("true EMOTE_CLAP")) throw new AssertionError("Wheel choice: " + chosen);
		ctx.takeScreenshot("em-wheel-played");
		stopAndStand(ctx, world);
		// The real key opens it.
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		String keyName = ctx.computeOnClient(mc -> Modules.EMOTES.key.isUnbound() ? "" : Modules.EMOTES.key.saveString());
		if (keyName.equals("key.keyboard.b")) {
			ctx.getInput().holdKey(InputConstants.KEY_B);
			ctx.waitTicks(4);
			boolean open = ctx.computeOnClient(mc -> mc.gui.screen() instanceof EmoteWheelScreen);
			ctx.getInput().releaseKey(InputConstants.KEY_B);
			ctx.waitTicks(4);
			boolean closed = ctx.computeOnClient(mc -> mc.gui.screen() == null);
			if (!open || !closed) throw new AssertionError("Emote key: open " + open + ", closed after letting go " + closed);
		}

		// Wardrobe: the Emotes tab, previewing one, adding it to the wheel, and a full wheel.
		ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(Cosmetic.Slot.EMOTE).spin(20));
		ctx.waitTicks(8);
		ctx.takeScreenshot("em-wardrobe");
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_VICTORY, Cosmetic.EMOTE_STAR_SHUFFLE, Cosmetic.EMOTE_SLEIGH_RIDE, Cosmetic.EMOTE_JACK_IN_THE_BOX, Cosmetic.EMOTE_SHADOW_SUMMON,
			Cosmetic.EMOTE_SPACESHIP_RIDE}) {
			ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
			ctx.waitTicks(4 + (int) EmoteClips.of(c).still());
			ctx.takeScreenshot("em-wardrobe-preview-" + c.name().substring(6).toLowerCase());
		}
		ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).equipForTest(Cosmetic.EMOTE_VICTORY));
		ctx.waitTicks(6);
		ctx.takeScreenshot("em-wardrobe-added");
		String added = ctx.computeOnClient(mc -> {
			var screen = (com.stellarclient.gui.WardrobeScreen) mc.gui.screen();
			screen.equipForTest(Cosmetic.EMOTE_BOW);
			int before = EmoteWheel.count();
			screen.equipForTest(Cosmetic.EMOTE_SHRUG); // the ninth: refused
			return before + " " + EmoteWheel.count() + " " + EmoteWheel.contains(Cosmetic.EMOTE_VICTORY) + " " + EmoteWheel.contains(Cosmetic.EMOTE_SHRUG);
		});
		if (!added.equals("8 8 true false")) throw new AssertionError("Wheel after adding: " + added);
		ctx.waitTicks(6);
		ctx.takeScreenshot("em-wardrobe-full");
		ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).equipForTest(Cosmetic.EMOTE_BOW));
		String removed = ctx.computeOnClient(mc -> EmoteWheel.count() + " " + EmoteWheel.contains(Cosmetic.EMOTE_BOW));
		if (!removed.equals("7 false")) throw new AssertionError("Wheel after taking one off: " + removed);

		// Store: the Emotes tab with one you don't own yet.
		ctx.runOnClient(mc -> Stardust.receiveForTest("{\"stardust\":420,\"owned\":[\"EMOTE_SIT\"],\"prices\":{},\"earnedToday\":64,\"dailyCap\":240}"));
		ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.EMOTE_SUPERNOVA));
		ctx.waitTicks(4 + (int) EmoteClips.of(Cosmetic.EMOTE_SUPERNOVA).still());
		ctx.takeScreenshot("em-store");
		String store = ctx.computeOnClient(mc -> ((com.stellarclient.gui.ShopScreen) mc.gui.screen()).state() + " " + Stardust.owns(Cosmetic.EMOTE_WAVE) + " "
			+ Stardust.owns(Cosmetic.EMOTE_SUPERNOVA) + " " + Stardust.price(Cosmetic.EMOTE_SUPERNOVA) + " " + EmoteWheel.contains(Cosmetic.EMOTE_SUPERNOVA));
		if (!store.equals("EMOTES EMOTE_SUPERNOVA false true false 800 false")) throw new AssertionError("Store: " + store);
		ctx.setScreen(() -> new com.stellarclient.gui.StellarMenuScreen(Modules.EMOTES));
		ctx.waitTicks(8);
		ctx.takeScreenshot("em-settings");
		ctx.setScreen(() -> null);

		// Pictures for the launcher's store (emotes only: the rest come from the full run).
		int exported = ctx.computeOnClient(mc -> {
			try {
				return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		if (exported != Cosmetic.values().length) throw new AssertionError("Exported " + exported + " shop pictures");
		finish(ctx);
	}

	/**
	 * The rides go along with a walking player: walking, turning and stopping keep them going (attacking still
	 * ends one), the camera swings round behind you once you set off, and another player's ride follows them too.
	 */
	private static void rides(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_SLEIGH_RIDE, Cosmetic.EMOTE_DRAGON_RIDE, Cosmetic.EMOTE_SPACESHIP_RIDE}) {
			String name = c.name().substring(6).toLowerCase();
			stopAndStand(ctx, world);
			// (freelook puts back the camera it found when it lets go, a tick later)
			ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> {
				Modules.EMOTES.thirdPerson.set(true);
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});
			ctx.waitTicks(3);
			play(ctx, c, 60);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(12);
			String cam = ctx.computeOnClient(mc -> mc.options.getCameraType().name());
			if (!cam.equals("THIRD_PERSON_BACK")) throw new AssertionError(name + ": camera while riding off: " + cam);
			snap(ctx, "em-ride-" + name + "-behind");
			// a turn to the right while walking: the ride banks into it
			for (int i = 0; i < 8; i++) {
				ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 6));
				ctx.waitTicks(1);
			}
			snap(ctx, "em-ride-" + name + "-turn");
			ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, mc.player.getYRot() + 90, 10));
			ctx.waitTicks(6);
			snap(ctx, "em-ride-" + name + "-side");
			String riding = ctx.computeOnClient(mc -> Emotes.stateForTest(mc.player) + " " + (Emotes.motionForTest(mc.player) > 0.6f));
			if (!riding.equals(c.name() + " true")) throw new AssertionError(name + " while walking: " + riding);
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.waitTicks(20);
			expect(ctx, c.name(), name + " keeps going after stopping");
			snap(ctx, "em-ride-" + name + "-stopped");
			ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
			ctx.waitTicks(2);
			//? if >=26.3 {
			ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false));
			//?} else
			/*ctx.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, false));*/
			ctx.waitTicks(2);
			expect(ctx, c.name() + " stopping", "attacking ends " + name);
			ctx.waitTicks(6);
			String back = ctx.computeOnClient(mc -> mc.options.getCameraType().name());
			if (!back.equals("FIRST_PERSON")) throw new AssertionError(name + ": camera after the ride: " + back);
		}
		// Another player riding past: their ride keeps going as they move, and turns with them.
		stopAndStand(ctx, world);
		server.runCommand("summon minecraft:mannequin 3 100 -2 {Rotation:[90f,0f]}");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, 200, 18));
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_DRAGON_RIDE, Cosmetic.EMOTE_SLEIGH_RIDE}) {
			if (!GameTestCompat.MANNEQUINS) {
				System.out.println("[emotes] SKIP another player's ride: no mannequins before 1.21.9");
				break;
			}
			server.runCommand("tp @e[type=minecraft:mannequin] 3 100 -2 90 0");
			ctx.waitTicks(4);
			boolean shown = ctx.computeOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.decoration.Mannequin m) return Emotes.showOn((LivingEntity) m, c);
				}
				return false;
			});
			if (!shown) throw new AssertionError("The ride didn't start on the other player");
			ctx.waitTicks(50);
			for (int i = 1; i <= 24; i++) {
				// walking west, then curving to the north
				double x = 3 - Math.min(i, 14) * 0.2, z = -2 - Math.max(0, i - 14) * 0.16;
				float yaw = 90 + Math.max(0, i - 14) * 4.5f;
				server.runCommand(String.format(java.util.Locale.ROOT, "tp @e[type=minecraft:mannequin] %.2f 100 %.2f %.1f 0", x, z, yaw));
				ctx.waitTicks(1);
			}
			String theirs = ctx.computeOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.decoration.Mannequin m) return Emotes.stateForTest(m) + " " + (Emotes.motionForTest(m) > 0.4f);
				}
				return "gone";
			});
			if (!theirs.equals(c.name() + " true")) throw new AssertionError("The other player's ride while they move: " + theirs);
			snap(ctx, "em-ride-other-" + c.name().substring(6).toLowerCase());
			ctx.runOnClient(mc -> {
				for (var e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.decoration.Mannequin m) Emotes.showOn((LivingEntity) m, Cosmetic.EMOTE_WAVE);
				}
			});
			ctx.waitTicks(4);
		}
		server.runCommand("kill @e[type=minecraft:mannequin]");
		stopAndStand(ctx, world);
	}

	/** On Minecraft's Minimal particles, an emote's loose sparks and smoke all but go: the dance and its props stay. */
	private static void minimalParticles(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var before = ctx.computeOnClient(mc -> mc.options.particles().get());
		ctx.runOnClient(mc -> mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));
		for (Cosmetic c : new Cosmetic[] {Cosmetic.EMOTE_JACKPOT_DANCE, Cosmetic.EMOTE_POWER_SURGE}) {
			stopAndStand(ctx, world);
			view(ctx, 325, 12);
			play(ctx, c, EmoteClips.of(c).still());
			snap(ctx, "em-" + c.name().substring(6).toLowerCase() + "-minimal");
		}
		ctx.runOnClient(mc -> mc.options.particles().set(before));
		stopAndStand(ctx, world);
	}

	private static int envInt(String name, int fallback) {
		try {
			return Integer.parseInt(System.getenv(name));
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static void finish(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Emotes.stop();
			EmoteWheel.reset();
			Wardrobe.clear();
			Modules.FREELOOK.viewForTest(false, 0, 0);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(4);
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(640, 640));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(3);
	}

	/** Puts the player on the platform facing north, standing still. */
	private static void stand(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setXRot(0);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
		});
		ctx.waitTicks(5);
	}

	private static void stopAndStand(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> Emotes.stop());
		ctx.waitTicks(5);
		stand(ctx, world);
	}

	/** Starts an emote on your player and waits until `ticks` into it. */
	private static void play(ClientGameTestContext ctx, Cosmetic emote, float ticks) {
		String why = ctx.computeOnClient(mc -> {
			Emotes.clearCooldownForTest();
			return String.valueOf(Emotes.play(emote));
		});
		if (!why.equals("null")) throw new AssertionError(emote + " didn't start: " + why);
		if (ticks >= 1) ctx.waitTicks(Math.round(ticks));
	}

	private static void expect(ClientGameTestContext ctx, String state, String what) {
		String got = ctx.computeOnClient(mc -> Emotes.stateForTest(mc.player));
		if (!got.equals(state)) throw new AssertionError(what + ": expected " + state + ", got " + got);
	}
}
//?}
