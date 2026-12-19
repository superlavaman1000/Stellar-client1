package com.stellarclient.pvp;

import com.stellarclient.mixin.LivingEntityUseItemAccessor;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
//? if !=1.21.6
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shield Fixes: other players' raised shields always look raised, and shield sounds play the moment you hit.
 *
 * Inspired by ShieldFixes by Walksy (MIT); this is Stellar's own code.
 *
 * Why the animation breaks: the game only shows a player's shield raised while its copy of "the item they are
 * using" matches the shield in their hand. For other players that copy is set from the server's "using an item"
 * flag once, when the flag changes, and a hand-item update that arrives a moment later (or any swap) leaves it
 * empty while the flag stays on, so the shield sits lowered although they are blocking. Every tick this puts the
 * shield back as their used item, and the arm pose and the shield model ask the same question directly.
 *
 * Sounds: the server plays the block sound when your hit lands on a shield, so you hear it a ping later. This
 * plays it as you hit when the target's shield is up, faces you and has passed its raise delay (the server
 * only blocks after that), then drops the server's copy when it arrives, so you hear it once.
 *
 * Client side only, sounds and visuals: hits, blocking and cooldowns are untouched.
 */
public class ShieldFixesModule extends Module {
	/** The real ShieldFixes mod: when it's installed it does this job and this module stays out of the way. */
	public static final boolean EXTERNAL = FabricLoader.getInstance().isModLoaded("shieldfixes");

	/** After a blocked hit the server ignores further hits (and plays no sound) for this many ticks. */
	private static final int HURT_COOLDOWN = 10;
	/** How far the server's sound may be from where we played ours and still be the same sound. */
	private static final double MATCH_RADIUS = 4.0;
	/** Entity events older servers send for a blocked hit and a disabled shield (26.3 sends sounds instead). */
	private static final byte EVENT_BLOCKED = 29, EVENT_DISABLED = 30;

	public final BooleanSetting animationFix = add("Animation", new BooleanSetting("animation_fix", "Blocking animation fix", true),
		"Other players' shields always show raised while they block, instead of sometimes staying lowered.");
	public final BooleanSetting raiseDelay = add("Animation", new BooleanSetting("raise_delay", "Count raise delay", false),
		"Only show a shield as raised once it really blocks, after the game's quarter-second raise delay.");
	public final BooleanSetting instantBlock = add("Sounds", new BooleanSetting("instant_block", "Instant block sounds", true),
		"Plays the shield block sound the moment you hit a raised shield, instead of a ping later.");
	public final BooleanSetting breakSound = add("Sounds", new BooleanSetting("break_sound", "Shield break sound", true),
		"Plays the shield break sound right away when your axe disables someone's shield.");
	public final BooleanSetting explosionBlock = add("Sounds", new BooleanSetting("explosion_block", "Explosion block sounds", true),
		"Plays the block sound for players whose raised shield faces an explosion, if the server doesn't.");

	private static ShieldFixesModule instance;

	/** Ticks each other player (by entity id) has been holding a blocking item up, as seen here. */
	private final Map<Integer, Integer> raisedTicks = new HashMap<>();
	/** Shield sounds played lately: ours (waiting for the server's copy) and the server's. */
	private final List<Heard> recent = new ArrayList<>();
	private ClientLevel lastLevel;
	private int tick;

	private record Heard(Identifier sound, int entityId, Vec3 pos, int tick, boolean ours) {
	}

	public ShieldFixesModule() {
		super("shield_fixes", "Shield Fixes", "Shows other players' raised shields correctly and plays shield block and break "
			+ "sounds the moment you hit, without doubling them. Visuals and sounds only.", Category.PVP, true);
		instance = this;
		for (BooleanSetting s : List.of(animationFix, raiseDelay, instantBlock, breakSound, explosionBlock)) s.setUsable(() -> !EXTERNAL);
		raiseDelay.setUsable(() -> !EXTERNAL && animationFix.get());
	}

	public static ShieldFixesModule get() {
		return instance;
	}

	@Override
	public String description() {
		return EXTERNAL ? "ShieldFixes mod is installed — using it instead. " + super.description() : super.description();
	}

	/** On, and not standing aside for the ShieldFixes mod. */
	public boolean active() {
		return enabled && !EXTERNAL;
	}

	@Override
	protected void onDisable() {
		raisedTicks.clear();
		recent.clear();
	}

	// ---------- the blocking animation ----------

	@Override
	public void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != lastLevel) {
			lastLevel = level;
			raisedTicks.clear();
			recent.clear();
		}
		if (!active() || level == null) return;
		tick++;
		recent.removeIf(h -> tick - h.tick > 60);
		for (AbstractClientPlayer p : level.players()) {
			if (p == mc.player) continue;
			ItemStack held = blockerInUse(p);
			if (held == null) {
				raisedTicks.remove(p.getId());
				continue;
			}
			int ticks = raisedTicks.merge(p.getId(), 1, Integer::sum);
			if (!animationFix.get()) continue;
			// Their "used item" fell out of step with the server's flag: put the shield back, as far into its use as we've seen.
			if (p.getUseItem() != held || p.getUseItemRemainingTicks() <= 0) {
				LivingEntityUseItemAccessor access = (LivingEntityUseItemAccessor) p;
				access.stellar$setUseItem(held);
				access.stellar$setUseItemRemaining(Math.max(1, held.getUseDuration(p) - ticks));
			}
		}
		if (raisedTicks.size() > level.players().size()) raisedTicks.keySet().removeIf(id -> level.getEntity(id) == null);
	}

	/** The blocking item (a shield) this player is holding up, from the server's flag, or null. */
	private static ItemStack blockerInUse(Player p) {
		if (!p.isUsingItem()) return null;
		ItemStack held = p.getItemInHand(p.getUsedItemHand());
		return !held.isEmpty() && held.has(DataComponents.BLOCKS_ATTACKS) ? held : null;
	}

	/** True once the raised shield really blocks: past the item's raise delay. */
	private boolean pastDelay(Player p, ItemStack shield) {
		if (p == Minecraft.getInstance().player) return p.isBlocking();
		BlocksAttacks blocks = shield.get(DataComponents.BLOCKS_ATTACKS);
		int delay = blocks == null ? 0 : blocks.blockDelayTicks();
		return raisedTicks.getOrDefault(p.getId(), 0) >= delay;
	}

	/** Whether to draw this player's shield raised (null: leave it to the game). */
	private Boolean showRaised(Player p) {
		ItemStack shield = blockerInUse(p);
		if (shield == null || shield.getUseAnimation() != ItemUseAnimation.BLOCK) return null;
		return !raiseDelay.get() || pastDelay(p, shield);
	}

	/** The arm pose for one hand (from the player renderer), given the game's own choice. */
	//? if !=1.21.6
	public static HumanoidModel.ArmPose armPose(Avatar avatar, ItemStack stack, InteractionHand hand, HumanoidModel.ArmPose pose) {
	//? else
	//public static HumanoidModel.ArmPose armPose(LivingEntity avatar, ItemStack stack, InteractionHand hand, HumanoidModel.ArmPose pose) {
		ShieldFixesModule m = instance;
		if (m == null || !m.active() || !m.animationFix.get() || !(avatar instanceof Player p) || stack.isEmpty()) return pose;
		Boolean raised = m.showRaised(p);
		if (raised == null) return pose;
		if (hand == p.getUsedItemHand()) {
			if (raised) return HumanoidModel.ArmPose.BLOCK;
			return pose == HumanoidModel.ArmPose.BLOCK ? HumanoidModel.ArmPose.ITEM : pose;
		}
		// A charged crossbow in the other hand takes both arms and would hide the raised shield.
		if (raised && pose == HumanoidModel.ArmPose.CROSSBOW_HOLD) return HumanoidModel.ArmPose.ITEM;
		return pose;
	}

	/** The shield model's "blocking" look (the item model's using-item check), given the game's answer. */
	public static boolean usingItem(ItemStack stack, LivingEntity owner, ItemDisplayContext context, boolean using) {
		ShieldFixesModule m = instance;
		if (m == null || !m.active() || !m.animationFix.get() || !(owner instanceof Player p) || stack.isEmpty()) return using;
		// Your own first-person shield moves with the game's hand animation; leave it alone.
		if (p == Minecraft.getInstance().player && context.firstPerson()) return using;
		if (!p.isUsingItem() || p.getItemInHand(p.getUsedItemHand()) != stack) return using;
		Boolean raised = m.showRaised(p);
		return raised == null ? using : raised;
	}

	// ---------- sounds ----------

	/** You're hitting this entity (before the attack goes to the server). */
	public static void onAttack(Player attacker, Entity target) {
		ShieldFixesModule m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.active() || mc.level == null || attacker != mc.player || !(target instanceof Player p)) return;
		if (!m.instantBlock.get() && !m.breakSound.get()) return;
		BlocksAttacks blocks = m.blockingNow(p);
		if (blocks == null) return;
		DamageSource source = mc.level.damageSources().playerAttack(attacker);
		if (!blocksFrom(p, blocks, source, attacker.position())) return;
		Weapon weapon = attacker.getMainHandItem().get(DataComponents.WEAPON);
		boolean disables = weapon != null && weapon.disableBlockingForSeconds() * blocks.disableCooldownScale() > 0;
		// An axe disables the shield (its break sound), and the hit is still blocked (the block sound too), as on the server.
		if (disables && m.breakSound.get()) m.predict(p, sound(blocks.disableSound(), SoundEvents.SHIELD_BREAK), 0.8f);
		if (m.instantBlock.get() && !m.recentlyHurt(p)) m.predict(p, sound(blocks.blockSound(), SoundEvents.SHIELD_BLOCK), 1.0f);
	}

	/** An explosion happened here (from the server's explosion packet). */
	public static void onExplosion(Vec3 center, float radius) {
		ShieldFixesModule m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.active() || !m.explosionBlock.get() || mc.level == null || radius <= 0) return;
		double reach = radius * 2.0;
		DamageSource source = mc.level.damageSources().explosion(null, null);
		AABB box = new AABB(center, center).inflate(reach + 1);
		for (Player p : mc.level.getEntitiesOfClass(Player.class, box, Entity::isAlive)) {
			if (p.distanceToSqr(center) > reach * reach) continue;
			BlocksAttacks blocks = m.blockingNow(p);
			if (blocks == null || m.recentlyHurt(p) || !blocksFrom(p, blocks, source, center)) continue;
			m.predict(p, sound(blocks.blockSound(), SoundEvents.SHIELD_BLOCK), 1.0f);
		}
	}

	/** An entity event arrived: older servers say "blocked" and "shield disabled" this way instead of with sounds. */
	public static void onEntityEvent(Entity entity, byte event) {
		ShieldFixesModule m = instance;
		if (m == null || !m.active() || !(entity instanceof LivingEntity living)) return;
		if (event == EVENT_DISABLED && m.breakSound.get()) m.predict(living, SoundEvents.SHIELD_BREAK.value(), 0.8f);
		else if (event == EVENT_BLOCKED && m.instantBlock.get()) m.predict(living, SoundEvents.SHIELD_BLOCK.value(), 1.0f);
	}

	/**
	 * A sound from the server. Returns false when it's a shield sound we already played for that player, so it
	 * isn't heard twice.
	 */
	public static boolean shouldPlayServerSound(double x, double y, double z, Holder<SoundEvent> sound) {
		ShieldFixesModule m = instance;
		if (m == null || !m.active() || !isShieldSound(sound.value())) return true;
		Identifier id = sound.value().location();
		Vec3 at = new Vec3(x, y, z);
		int window = m.window();
		for (int i = 0; i < m.recent.size(); i++) {
			Heard h = m.recent.get(i);
			if (h.ours && h.sound.equals(id) && m.tick - h.tick <= window && h.pos.distanceToSqr(at) <= MATCH_RADIUS * MATCH_RADIUS) {
				m.recent.remove(i); // one of ours answers one of theirs
				return false;
			}
		}
		m.recent.add(new Heard(id, -1, at, m.tick, false));
		return true;
	}

	private static boolean isShieldSound(SoundEvent sound) {
		Identifier id = sound.location();
		return id.equals(SoundEvents.SHIELD_BLOCK.value().location()) || id.equals(SoundEvents.SHIELD_BREAK.value().location());
	}

	/** The blocking component of the shield this player has up and blocking right now, or null. */
	private BlocksAttacks blockingNow(Player p) {
		if (p.isCreative() || p.isSpectator()) return null; // can't be hurt, so the server plays nothing
		ItemStack shield = blockerInUse(p);
		if (shield == null || !pastDelay(p, shield)) return null;
		return shield.get(DataComponents.BLOCKS_ATTACKS);
	}

	/** The server's own test: does this shield, facing where the player looks, stop damage coming from there? */
	private static boolean blocksFrom(Player p, BlocksAttacks blocks, DamageSource source, Vec3 from) {
		//? if !=1.21.4 {
		//? if >=26.1 || <=1.21.2 {
		if (blocks.bypassedBy().map(set -> set.contains(source.typeHolder())).orElse(false)) return false;
		//?} else
		/*if (blocks.bypassedBy().map(source::is).orElse(false)) return false;*/
		//?} else {
		/*if (blocks.bypassedBy().map(set -> set.contains(source.typeHolder())).orElse(false)) return false;
		*///?}
		Vec3 to = from.subtract(p.position());
		to = new Vec3(to.x, 0, to.z).normalize();
		float yaw = p.getYHeadRot() * Mth.DEG_TO_RAD;
		Vec3 view = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		double angle = Math.acos(Mth.clamp(to.dot(view), -1.0, 1.0));
		//? if >=26.4 {
		/*return blocks.resolveBlockedDamage(source, 5.0f, angle).isPresent();
		*///?} else
		return blocks.resolveBlockedDamage(source, 5.0f, angle) > 0;
	}

	/** Hit (or blocked) within the last half second: the server ignores the next hit and plays no sound. */
	private boolean recentlyHurt(LivingEntity e) {
		if (e.hurtTime > 0) return true;
		Identifier block = SoundEvents.SHIELD_BLOCK.value().location();
		for (Heard h : recent) {
			if (h.sound.equals(block) && tick - h.tick < HURT_COOLDOWN
				&& (h.entityId == e.getId() || h.pos.distanceToSqr(e.position()) < 1.0)) return true;
		}
		return false;
	}

	/** Plays a shield sound at this entity now, unless it (ours or the server's) was just heard there. */
	private void predict(LivingEntity e, SoundEvent sound, float volume) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Identifier id = sound.location();
		for (Heard h : recent) {
			if (h.sound.equals(id) && tick - h.tick < HURT_COOLDOWN
				&& (h.entityId == e.getId() || h.pos.distanceToSqr(e.position()) < MATCH_RADIUS * MATCH_RADIUS)) return;
		}
		recent.add(new Heard(id, e.getId(), e.position(), tick, true));
		mc.level.playLocalSound(e, sound, e.getSoundSource(), volume, 0.8f + mc.level.getRandom().nextFloat() * 0.4f);
	}

	/** How long the server's copy of a sound we played may take to arrive: your ping plus a little. */
	private int window() {
		Minecraft mc = Minecraft.getInstance();
		int ping = 0;
		if (mc.getConnection() != null && mc.player != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			if (info != null) ping = info.getLatency();
		}
		return Mth.clamp(Mth.ceil(ping / 50.0) + 6, 6, 40);
	}

	private static SoundEvent sound(Optional<Holder<SoundEvent>> fromItem, Holder<SoundEvent> fallback) {
		return fromItem.map(Holder::value).orElse(fallback.value());
	}

	// ---------- read by tests ----------

	/** Ticks this player has been seen holding a shield up (0 when not). */
	public int raisedTicks(Player p) {
		return raisedTicks.getOrDefault(p.getId(), 0);
	}

	/** Shield sounds played or heard lately, as "id ours" strings, oldest first. */
	public List<String> recentSounds() {
		List<String> out = new ArrayList<>();
		for (Heard h : recent) out.add(h.sound.getPath() + (h.ours ? " ours" : " server"));
		return out;
	}
}
