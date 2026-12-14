package com.stellarclient.practice;

import com.stellarclient.StellarClient;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * A practice fight against a bot, run on the singleplayer server thread.
 *
 * The bot is a vanilla mannequin (it looks like a player), steered here every tick: it faces you, sprints in,
 * strafes, jumps for crits on Hard, raises a shield in the Axe kit and hits on its weapon's cooldown.
 */
public final class PracticeMatch {
	/** What the client asked for when starting. */
	public record Options(PracticeKit kit, PracticeArena arena, BotDifficulty difficulty, boolean infiniteTotems, boolean autoRestart) {
	}

	private enum Phase { COUNTDOWN, FIGHT, OVER }

	private static final String BOT_TAG = "stellar_practice_bot";
	private static final int COUNTDOWN_TICKS = 60;
	private static final int OVER_TICKS = 60;

	private static PracticeMatch current;

	private final MinecraftServer server;
	private final UUID playerId;
	private final Options options;
	private Mannequin bot;
	private Phase phase;
	private int ticks;
	private int wins;
	private int losses;
	private int attackCooldown;
	private int strafeDir = 1;
	private int strafeTicks;
	private final RandomSource random = RandomSource.create();

	private PracticeMatch(MinecraftServer server, UUID playerId, Options options) {
		this.server = server;
		this.playerId = playerId;
		this.options = options;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (current != null && current.server == server) current.tick();
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (current != null && current.server == server) current = null;
		});
	}

	public static boolean running() {
		return current != null;
	}

	/** Score as "wins:losses", for the client. */
	public static int[] score() {
		PracticeMatch m = current;
		return m == null ? new int[] {0, 0} : new int[] {m.wins, m.losses};
	}

	/** Starts (or restarts) a match. Call on the server thread. */
	public static void start(MinecraftServer server, UUID playerId, Options options) {
		if (current != null) current.removeBot();
		PracticeMatch m = new PracticeMatch(server, playerId, options);
		current = m;
		m.setupWorld();
		for (String cmd : options.arena().buildCommands()) m.run(cmd);
		m.startRound();
	}

	/** Ends the match and removes the bot. Call on the server thread. */
	public static void stop(MinecraftServer server) {
		if (current == null || current.server != server) return;
		current.removeBot();
		ServerPlayer p = current.player();
		if (p != null) p.sendSystemMessage(Component.literal("Practice ended. " + current.wins + " – " + current.losses).withStyle(ChatFormatting.GRAY));
		current = null;
	}

	private ServerPlayer player() {
		return server.getPlayerList().getPlayer(playerId);
	}

	private void run(String command) {
		CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
		try {
			server.getCommands().performPrefixedCommand(source, command);
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Practice command failed: {}", command, e);
		}
	}

	private void setupWorld() {
		for (String rule : new String[] {"keep_inventory true", "immediate_respawn true", "spawn_mobs false", "spawn_monsters false",
			"advance_time false", "advance_weather false", "show_death_messages false", "send_command_feedback false",
			"show_advancement_messages false", "entity_drops false", "spawn_wandering_traders false", "spawn_phantoms false"}) {
			run("gamerule " + rule);
		}
		run("weather clear");
		run("difficulty normal");
		run("setworldspawn 0 " + (PracticeArena.Y + 1) + " 0");
		run("kill @e[type=!player]");
	}

	private void startRound() {
		ServerPlayer p = player();
		if (p == null) {
			current = null;
			return;
		}
		removeBot();
		for (String cmd : options.arena().resetCommands()) run(cmd);
		int r = PracticeArena.RADIUS - 4, y = PracticeArena.Y + 1;
		String name = p.getGameProfile().name();

		run("gamemode adventure " + name);
		run("clear " + name);
		run("effect clear " + name);
		PracticeKit kit = options.kit();
		String[] armorSlots = {"armor.head", "armor.chest", "armor.legs", "armor.feet"};
		for (int i = 0; i < 4; i++) run("item replace entity " + name + " " + armorSlots[i] + " with " + kit.armor.get(i));
		for (int i = 0; i < kit.items.size(); i++) run("item replace entity " + name + " hotbar." + i + " with " + kit.items.get(i));
		if (!kit.offhand.isEmpty()) run("item replace entity " + name + " weapon.offhand with " + kit.offhand);
		p.getInventory().setSelectedSlot(0);
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.getFoodData().setSaturation(10);
		p.clearFire();
		p.teleportTo(p.level(), 0.5, y, -r + 0.5, java.util.Set.of(), 0, 0, true);

		ServerLevel level = p.level();
		run("summon mannequin 0.5 " + y + " " + (r + 0.5) + " {Tags:[\"" + BOT_TAG + "\"],CustomName:\"Stellar Bot\",CustomNameVisible:1b,"
			+ "hide_description:1b,Rotation:[180f,0f]}");
		for (Entity e : level.getAllEntities()) {
			if (e instanceof Mannequin m && m.entityTags().contains(BOT_TAG)) bot = m;
		}
		if (bot == null) {
			p.sendSystemMessage(Component.literal("Couldn't spawn the practice bot.").withStyle(ChatFormatting.RED));
			current = null;
			return;
		}
		String id = bot.getStringUUID();
		for (int i = 0; i < 4; i++) run("item replace entity " + id + " " + armorSlots[i] + " with " + kit.armor.get(i));
		run("item replace entity " + id + " weapon.mainhand with " + kit.botWeapon);
		String off = options.infiniteTotems() && kit.botOffhand.isEmpty() ? "totem_of_undying" : kit.botOffhand;
		if (!off.isEmpty()) run("item replace entity " + id + " weapon.offhand with " + off);

		phase = Phase.COUNTDOWN;
		ticks = 0;
		attackCooldown = options.difficulty().attackTicks;
	}

	private void removeBot() {
		if (bot != null && !bot.isRemoved()) bot.discard();
		bot = null;
	}

	private void title(ServerPlayer p, String title, int titleColor, String subtitle) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 20, 6));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withColor(titleColor)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle).withStyle(ChatFormatting.GRAY)));
	}

	private void tick() {
		ServerPlayer p = player();
		if (p == null) {
			removeBot();
			current = null;
			return;
		}
		ticks++;
		switch (phase) {
			case COUNTDOWN -> {
				if (ticks == 1 || ticks == 21 || ticks == 41) {
					title(p, Integer.toString(3 - ticks / 20), 0xA78BFA, options.kit().displayName + " · " + options.difficulty().displayName);
				}
				if (bot != null) faceAndHold(p);
				if (ticks >= COUNTDOWN_TICKS) {
					title(p, "Fight!", 0x22D3EE, "");
					phase = Phase.FIGHT;
					ticks = 0;
				}
			}
			case FIGHT -> {
				if (bot == null || bot.isRemoved() || bot.isDeadOrDying()) {
					wins++;
					title(p, "Victory", 0x4ADE80, "You " + wins + " – " + losses + " Bot");
					end();
				} else if (p.isDeadOrDying() || p.getHealth() <= 0) {
					losses++;
					title(p, "Defeat", 0xF87171, "You " + wins + " – " + losses + " Bot");
					end();
				} else {
					botTick(p);
					if (ticks % 10 == 0) {
						p.sendSystemMessage(Component.literal("You " + wins + " – " + losses + " Bot   ·   Bot ")
							.append(Component.literal(String.format(java.util.Locale.ROOT, "%.1f ❤", bot.getHealth() / 2)).withStyle(ChatFormatting.RED)), true);
					}
				}
			}
			case OVER -> {
				if (ticks >= OVER_TICKS) {
					if (options.autoRestart()) startRound();
					else {
						removeBot();
						p.sendSystemMessage(Component.literal("Practice over: " + wins + " – " + losses + ". Open Stellar Practice to go again.")
							.withStyle(ChatFormatting.GRAY));
						current = null;
					}
				}
			}
		}
	}

	private void end() {
		phase = Phase.OVER;
		ticks = 0;
		if (bot != null) {
			bot.xxa = 0;
			bot.zza = 0;
		}
	}

	/** During the countdown the bot only looks at you. */
	private void faceAndHold(ServerPlayer p) {
		face(p);
		bot.xxa = 0;
		bot.zza = 0;
		bot.setJumping(false);
	}

	private void face(ServerPlayer p) {
		Vec3 to = p.getEyePosition().subtract(bot.getEyePosition());
		double flat = Math.sqrt(to.x * to.x + to.z * to.z);
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
		float pitch = (float) -(Mth.atan2(to.y, flat) * Mth.RAD_TO_DEG);
		bot.setYRot(yaw);
		bot.setYHeadRot(yaw);
		bot.yBodyRot = yaw;
		bot.setXRot(pitch);
	}

	private void botTick(ServerPlayer p) {
		BotDifficulty d = options.difficulty();
		face(p);
		if (d == BotDifficulty.STATIONARY) {
			faceAndHold(p);
			return;
		}
		if (ticks < d.reactionTicks) return;

		ServerLevel level = (ServerLevel) bot.level();
		double dist = bot.distanceTo(p);
		double reach = Math.sqrt(p.getBoundingBox().distanceToSqr(bot.getEyePosition()));

		// Movement: close the distance sprinting, hover at sword range, strafe when close.
		float forward;
		if (dist > 2.8) forward = 1f;
		else if (dist < 1.6) forward = -0.6f;
		else forward = 0.25f;
		bot.zza = forward;
		bot.setSprinting(forward > 0.9f);
		bot.setSpeed(d.speed * (bot.isSprinting() ? 1.3f : 1f));
		if (d.strafes && dist < 5) {
			if (--strafeTicks <= 0) {
				strafeDir = random.nextBoolean() ? 1 : -1;
				strafeTicks = 15 + random.nextInt(25);
			}
			bot.xxa = 0.7f * strafeDir;
		} else {
			bot.xxa = 0;
		}
		boolean critJump = d == BotDifficulty.HARD && reach < 3.6 && attackCooldown <= 6 && attackCooldown > 2;
		bot.setJumping(bot.onGround() && (bot.horizontalCollision || critJump));

		// Shield: raise it while waiting for the next swing, drop it to attack.
		boolean shield = options.kit().botUsesShield() && bot.getOffhandItem().is(Items.SHIELD);
		if (shield) {
			if (attackCooldown > 4 && dist < 4.5 && !bot.isUsingItem()) bot.startUsingItem(InteractionHand.OFF_HAND);
			else if (attackCooldown <= 3 && bot.isUsingItem()) bot.stopUsingItem();
		}

		// Totems come back while the option is on.
		if (options.infiniteTotems() && !shield && bot.getOffhandItem().isEmpty()) {
			bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		}

		if (attackCooldown > 0) attackCooldown--;
		if (attackCooldown <= 0 && reach <= 3.0 && bot.hasLineOfSight(p)) {
			attack(level, p);
		}
	}

	private void attack(ServerLevel level, ServerPlayer p) {
		ItemStack weapon = bot.getMainHandItem();
		ItemAttributeModifiers mods = weapon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double speed = mods.compute(Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND);
		attackCooldown = Math.max(options.difficulty().attackTicks, (int) Math.ceil(20 / Math.max(0.5, speed)));
		if (bot.isUsingItem()) bot.stopUsingItem();
		bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		if (random.nextFloat() < options.difficulty().missChance) return;

		DamageSource source = level.damageSources().mobAttack(bot);
		float damage = (float) mods.compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
		boolean crit = bot.fallDistance > 0 && !bot.onGround();
		if (crit) damage *= 1.5f;
		damage = EnchantmentHelper.modifyDamage(level, weapon, p, source, damage);
		boolean sprintHit = bot.isSprinting();
		if (p.hurtServer(level, source, damage)) {
			if (sprintHit) {
				float yaw = bot.getYRot() * Mth.DEG_TO_RAD;
				p.knockback(0.5, Mth.sin(yaw), -Mth.cos(yaw), source, damage);
				p.needsSync = true;
				bot.setSprinting(false); // a w-tap: the next hit has to sprint again
			}
			if (crit) level.getChunkSource().sendToTrackingPlayersAndSelf(bot,
				new net.minecraft.network.protocol.game.ClientboundAnimatePacket(p, net.minecraft.network.protocol.game.ClientboundAnimatePacket.CRITICAL_HIT));
		}
	}
}
