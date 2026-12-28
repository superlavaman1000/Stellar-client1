package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.authlib.GameProfile;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.ShieldFixesModule;
import com.stellarclient.setting.Setting;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * STELLAR_GAMETEST_ONLY=shieldfix: Shield Fixes with a second player (a server-side bot) blocking with a shield.
 * Checks the module and its settings, that a raised shield gets the BLOCK pose and blocking model, that the
 * pose comes back after the client loses track of the used item (the bug it fixes), the raise-delay option,
 * and that hitting the shield plays the block / break sound at once and the server's copy is not played again.
 * Screenshots: stellar-shieldfix-*.
 */
final class ShieldFixTests {
	private static final UUID BOT_ID = UUID.fromString("5f1e1d00-0000-4000-8000-00000000f1c5");
	/** Faces the player, turned a little so the screenshots show the raised shield from three quarters. */
	private static final float BOT_YAW = 35;

	private ShieldFixTests() {
	}

	/** A local stand-in for another player: on the server, with no socket. */
	static final class Bot extends ServerPlayer {
		Bot(ServerLevel level, Vec3 pos, float yaw) {
			super(level.getServer(), level, new GameProfile(BOT_ID, "ShieldBot"), ClientInformation.createDefault());
			connection = new ServerGamePacketListenerImpl(level.getServer(), new net.minecraft.network.Connection(PacketFlow.SERVERBOUND), this,
				CommonListenerCookie.createInitial(getGameProfile(), false)) {
				@Override
				public void send(Packet<?> packet) {
				}

				@Override
				//? if !=1.21.4 && !=1.21.5 {
				public void send(Packet<?> packet, io.netty.channel.ChannelFutureListener listener) {
				}
				//?} else {
				/*public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
				}
				*///?}

				// 1.21.4 and 1.21.6 to 1.21.10 keep "loaded" on the player instead (setClientLoaded below; 1.21.5: Bot.hasClientLoaded).
				//? if !=1.21.4 && !=1.21.9 && !=1.21.6 && !=1.21.5 {
				@Override
				public boolean hasClientLoaded() {
					return true;
				}
				//?}
			};
			//? if =1.21.4 || =1.21.6 || =1.21.9 {
			/*setClientLoaded(true);
			*///?}
			snapTo(pos, yaw, 0);
			setYHeadRot(yaw);
			setYBodyRot(yaw);
			setGameMode(GameType.SURVIVAL);
		}

		//? if =1.21.5 {
		/*// before 1.21.6 the player, not its connection, says whether the client has loaded
		@Override
		public boolean hasClientLoaded() {
			return true;
		}
		*///?}

		/** A real player's connection runs the player's own tick (item use, regeneration); this one has none. */
		@Override
		public void tick() {
			super.tick();
			if (isAlive()) doTick();
		}
	}

	static Bot bot;

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of("stellar-shieldfix-" + name).withSize(1280, 960));
	}

	static void run(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamemode survival @a");
			server.runCommand("fill -8 99 -12 8 99 8 minecraft:smooth_stone");
			server.runCommand("fill -8 100 -12 8 110 8 minecraft:air");
			server.runCommand("fill -8 100 -9 8 105 -9 minecraft:light_gray_concrete");
			server.runCommand("effect give @a minecraft:resistance infinite 4 true");
			server.runCommand("tp @a 0.5 100 0.5 180 0");
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> {
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				mc.player.setYRot(180);
				mc.player.setXRot(8);
				mc.player.setYHeadRot(180);
			});

			// 1. The module, its settings and its menu entries.
			String setup = ctx.computeOnClient(mc -> {
				StringBuilder wrong = new StringBuilder();
				ShieldFixesModule m = Modules.SHIELD_FIXES;
				if (Modules.byId("shield_fixes") != m) wrong.append("not registered; ");
				if (!m.enabled) wrong.append("not on by default; ");
				if (m.category() != com.stellarclient.module.Category.PVP) wrong.append("not in PvP; ");
				if (ShieldFixesModule.EXTERNAL) wrong.append("thinks ShieldFixes is installed; ");
				if (m.description().contains("installed")) wrong.append("description says installed; ");
				List<String> ids = m.settings().stream().map(Setting::id).toList();
				if (!ids.equals(List.of("animation_fix", "raise_delay", "instant_block", "break_sound", "explosion_block"))) wrong.append("settings ").append(ids).append("; ");
				for (Setting<?> s : m.settings()) if (s.hint() == null || s.hint().isBlank()) wrong.append(s.id()).append(" has no description; ");
				if (m.raiseDelay.get()) wrong.append("raise delay on by default; ");
				if (!ModuleGroups.NEW.contains("shield_fixes") || ModuleGroups.aliases(m).isEmpty()) wrong.append("menu entries; ");
				return wrong.toString();
			});
			if (!setup.isEmpty()) throw new AssertionError("Shield Fixes setup: " + setup);

			// 2. The other player, with a shield up.
			server.runOnServer(s -> spawnBot(s, new Vec3(0.5, 100, -2.0)));
			ctx.waitTicks(20);
			server.runOnServer(s -> {
				bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				bot.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			});
			ctx.waitTicks(5);
			server.runOnServer(s -> bot.startUsingItem(InteractionHand.OFF_HAND));
			ctx.waitTicks(20);

			String raised = ctx.computeOnClient(mc -> {
				Player p = remote(mc);
				if (p == null) return "no remote player";
				if (!p.isUsingItem()) return "remote not using its shield";
				return pose(mc, p) + " " + model(mc, p) + " " + (Modules.SHIELD_FIXES.raisedTicks(p) >= 5);
			});
			if (!raised.equals("BLOCK true true")) throw new AssertionError("Raised shield: " + raised);
			snap(ctx, "blocking");

			// 3. The bug: the client loses the used item while the server's flag stays on.
			String off = desync(ctx, false);
			snap(ctx, "desync-module-off");
			ctx.runOnClient(mc -> Modules.SHIELD_FIXES.setEnabled(true));
			ctx.waitTicks(2);
			String fixed = ctx.computeOnClient(mc -> {
				Player p = remote(mc);
				return pose(mc, p) + " " + model(mc, p) + " " + (p.getUseItem() == p.getOffhandItem());
			});
			snap(ctx, "desync-fixed");
			if (!fixed.equals("BLOCK true true")) throw new AssertionError("After a lost used item, with Shield Fixes on: " + fixed + " (module off showed " + off + ")");
			System.out.println("[shieldfix] lost used item: module off -> " + off + ", on -> " + fixed);
			// A second time with the fix on all along: it never shows lowered for more than the one tick.
			String stillOn = desync(ctx, true);
			if (!stillOn.startsWith("BLOCK")) throw new AssertionError("Shield Fixes on, after losing the used item: " + stillOn);

			// 4. Count raise delay: lowered for the first few ticks, raised once it blocks.
			ctx.runOnClient(mc -> Modules.SHIELD_FIXES.raiseDelay.set(true));
			server.runOnServer(s -> bot.stopUsingItem());
			ctx.waitTicks(6);
			server.runOnServer(s -> bot.startUsingItem(InteractionHand.OFF_HAND));
			StringBuilder poses = new StringBuilder();
			for (int i = 0; i < 12; i++) {
				ctx.waitTicks(1);
				poses.append(ctx.<String, RuntimeException>computeOnClient(mc -> {
					Player p = remote(mc);
					return p.isUsingItem() ? (pose(mc, p) == HumanoidModel.ArmPose.BLOCK ? "B" : "i") : "-";
				}));
			}
			ctx.runOnClient(mc -> Modules.SHIELD_FIXES.raiseDelay.set(false));
			String seq = poses.toString();
			System.out.println("[shieldfix] raise delay poses: " + seq);
			if (!seq.matches("-*i+B+")) throw new AssertionError("Count raise delay: expected lowered then raised, got " + seq);
			ctx.waitTicks(10);

			// 5. Hitting the raised shield with a sword: the block sound plays at once, the server's copy doesn't.
			server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
			ctx.waitTicks(30);
			String hit = attack(ctx);
			if (!hit.contains("shield.block ours")) throw new AssertionError("Sword on a raised shield, no instant block sound: " + hit);
			ctx.waitTicks(20);
			String afterHit = ctx.computeOnClient(mc -> String.join(",", Modules.SHIELD_FIXES.recentSounds()));
			float botHealth = server.computeOnServer(s -> bot.getHealth());
			System.out.println("[shieldfix] sword: at hit [" + hit + "], after [" + afterHit + "], bot health " + botHealth);
			if (afterHit.contains("shield.block")) throw new AssertionError("The block sound was heard twice (or the server didn't block): " + afterHit);
			if (botHealth < 20) throw new AssertionError("The bot was hurt, so the shield didn't block: " + botHealth);

			// 6. An axe: break sound (and block) at once; the shield goes down on the server.
			server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_axe");
			ctx.waitTicks(30);
			String axe = attack(ctx);
			if (!axe.contains("shield.break ours")) throw new AssertionError("Axe on a raised shield, no instant break sound: " + axe);
			ctx.waitTicks(20);
			String afterAxe = ctx.computeOnClient(mc -> String.join(",", Modules.SHIELD_FIXES.recentSounds()));
			boolean botBlocking = server.computeOnServer(s -> bot.isUsingItem());
			System.out.println("[shieldfix] axe: at hit [" + axe + "], after [" + afterAxe + "], bot still blocking " + botBlocking);
			if (botBlocking) throw new AssertionError("The axe didn't disable the shield on the server");
			if (afterAxe.contains("shield.break")) throw new AssertionError("The break sound was heard twice: " + afterAxe);
			String lowered = ctx.computeOnClient(mc -> remote(mc).isUsingItem() + " " + pose(mc, remote(mc)));
			if (!lowered.equals("false ITEM")) throw new AssertionError("After the axe the shield should be down: " + lowered);

			// 7. Explosions: a raised shield facing the blast plays the block sound, one behind it doesn't.
			ctx.waitTicks(110); // the axe's cooldown
			server.runOnServer(s -> bot.startUsingItem(InteractionHand.OFF_HAND));
			ctx.waitTicks(15);
			String blast = ctx.computeOnClient(mc -> {
				Player p = remote(mc);
				Vec3 front = p.position().add(p.getViewVector(1).multiply(2, 0, 2));
				Vec3 behind = p.position().subtract(p.getViewVector(1).multiply(2, 0, 2));
				ShieldFixesModule.onExplosion(behind, 4);
				String back = String.join(",", Modules.SHIELD_FIXES.recentSounds());
				ShieldFixesModule.onExplosion(front, 4);
				return back + "|" + String.join(",", Modules.SHIELD_FIXES.recentSounds());
			});
			System.out.println("[shieldfix] explosion behind|front: " + blast);
			String[] parts = blast.split("\\|", -1);
			if (parts[0].contains("shield.block ours") || !parts[1].contains("shield.block ours")) throw new AssertionError("Explosion block sounds: " + blast);

			// 8. Turned off it does nothing: no sounds of its own.
			ctx.waitTicks(40);
			ctx.runOnClient(mc -> Modules.SHIELD_FIXES.setEnabled(false));
			String quiet = attack(ctx);
			ctx.runOnClient(mc -> Modules.SHIELD_FIXES.setEnabled(true));
			if (quiet.contains("ours")) throw new AssertionError("Shield Fixes off still played a sound: " + quiet);

			ctx.runOnClient(mc -> {
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			server.runOnServer(ShieldFixTests::removeBot);
			ctx.waitTicks(5);
		}
	}

	/**
	 * Drops the client's copy of the bot's used item (what a late hand-item update does) while the server still
	 * says it is blocking, waits a tick and returns its pose and shield model state.
	 */
	private static String desync(ClientGameTestContext ctx, boolean moduleOn) {
		ctx.runOnClient(mc -> {
			Modules.SHIELD_FIXES.setEnabled(moduleOn);
			remote(mc).stopUsingItem(); // client side: clears the used item, the synced flag stays on
		});
		ctx.waitTicks(1);
		return ctx.computeOnClient(mc -> {
			Player p = remote(mc);
			return pose(mc, p) + " " + model(mc, p) + " flag=" + p.isUsingItem();
		});
	}

	/** Hits the bot as a left click would, and returns the shield sounds Shield Fixes played or heard. */
	private static String attack(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> {
			Player p = remote(mc);
			mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition().add(0, -0.4, 0));
			mc.gameMode.attack(mc.player, p);
			return String.join(",", Modules.SHIELD_FIXES.recentSounds());
		});
	}

	static Player remote(Minecraft mc) {
		return mc.level == null ? null : mc.level.getPlayerByUUID(BOT_ID);
	}

	/** The arm pose of the shield arm (the off hand: the left arm for a right-handed player), as it will be drawn. */
	private static HumanoidModel.ArmPose pose(Minecraft mc, Player p) {
		//? if !=1.21.5 && !=1.21.6 {
		AvatarRenderState state = (AvatarRenderState) mc.getEntityRenderDispatcher().extractEntity(p, 1.0f);
		//?} elif =1.21.6 {
		/*AvatarRenderState state = (AvatarRenderState) GameTestCompat.renderState(mc, p);
		*///?} else
		/*AvatarRenderState state = (AvatarRenderState) mc.getEntityRenderDispatcher().getRenderer(p).createRenderState(p, 1.0f);*/
		return state.leftArmPose;
	}

	/** Whether the shield's item model shows its blocking look. */
	private static boolean model(Minecraft mc, Player p) {
		return new IsUsingItem().get(p.getOffhandItem(), mc.level, p, 0, ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
	}

	static void spawnBot(MinecraftServer server, Vec3 pos) {
		ServerLevel level = server.overworld();
		bot = new Bot(level, pos, BOT_YAW);
		server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(bot)));
		level.addNewPlayer(bot);
	}

	static void removeBot(MinecraftServer server) {
		if (bot == null) return;
		if (!bot.isRemoved()) bot.level().removePlayerImmediately(bot, Entity.RemovalReason.DISCARDED);
		server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(bot.getUUID())));
		bot = null;
	}
}
//?}
