package com.stellarclient.pvp;

import com.stellarclient.cosmetics.shield.ShieldSkins;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.phys.AABB;

/**
 * Shield Colors: every shield shows its state as a colour. Ready, raising (held up but not blocking yet),
 * blocking and disabled each have their own colour; the disabled colour can fade back to the ready colour
 * as the cooldown runs out, and the shield can be drawn in grey so the colours come out clean.
 *
 * Inspired by ShieldStatus by Walksy (MIT); this is Stellar's own code.
 *
 * Your own shield's cooldown comes from the server. Nobody tells you about anyone else's, so it is worked out
 * here: the moment your hit with an axe (or any weapon that disables shields) lands on a raised shield it turns
 * red, the server's shield-break sound or "shield disabled" event confirms it (or marks it for hits by others),
 * and a red the server never confirms goes back after your ping. A disabled shield stays down for the weapon's
 * seconds times the shield's own scale (5 seconds for an axe on a plain shield).
 *
 * Client side only: it changes how shields look, nothing else.
 */
public class ShieldColorsModule extends Module {
	/** The real ShieldStatus mod: when it's installed it does this job and this module stays out of the way. */
	public static final boolean EXTERNAL = FabricLoader.getInstance().isModLoaded("shieldstatus");

	/** Multiplying by white leaves a colour as it is: "no tint" (the same number as -1). */
	public static final int WHITE = 0xFFFFFFFF;
	/** How long a disable that only we saw (our own hit) waits for the server to confirm it, past your ping. */
	private static final int CONFIRM_SLACK = 6;
	/** Entity event older servers send when a shield is disabled. */
	private static final byte EVENT_DISABLED = 30;

	public enum State { READY, RAISING, BLOCKING, DISABLED }

	public final BooleanSetting own = add("Shields", new BooleanSetting("own", "Colour your shield", true),
		"Your own shield, in your hand, on your character and in your hotbar.");
	public final BooleanSetting others = add("Shields", new BooleanSetting("others", "Colour other players' shields", false),
		"Other players' shields, worked out from axe hits and the server's shield-break sounds.");
	public final BooleanSetting slots = add("Shields", new BooleanSetting("slots", "Colour shields in your hotbar and inventory", true),
		"Shields in item slots show your shield's state too.");
	public final BooleanSetting patterns = add("Shields", new BooleanSetting("patterns", "Colour banner patterns too", true),
		"Shields with a banner on them are coloured all over, not just the wood.");

	public final BooleanSetting readyOn = add("Colours", new BooleanSetting("ready_on", "Ready colour", true),
		"The colour of a shield that is down and ready to use.");
	public final ColorSetting ready = add("Colours", new ColorSetting("ready", "Ready", 0xFF00FF00));
	public final BooleanSetting raisingOn = add("Colours", new BooleanSetting("raising_on", "Raising colour", false),
		"The colour of a shield held up that doesn't block yet: the first quarter second after raising it.");
	public final ColorSetting raising = add("Colours", new ColorSetting("raising", "Raising", 0xFFFFFF00));
	public final BooleanSetting blockingOn = add("Colours", new BooleanSetting("blocking_on", "Blocking colour", false),
		"The colour of a shield held up and blocking.");
	public final ColorSetting blocking = add("Colours", new ColorSetting("blocking", "Blocking", 0xFF3FA9FF));
	public final BooleanSetting disabledOn = add("Colours", new BooleanSetting("disabled_on", "Disabled colour", true),
		"The colour of a shield an axe has disabled.");
	public final ColorSetting disabled = add("Colours", new ColorSetting("disabled", "Disabled", 0xFFFF0000));
	public final BooleanSetting fade = add("Colours", new BooleanSetting("fade", "Fade back as the cooldown ends", false),
		"A disabled shield turns from the disabled colour back to the ready colour as its cooldown runs out.");
	public final BooleanSetting grey = add("Colours", new BooleanSetting("grey", "Grey shield texture", false),
		"Draws coloured shields in grey first, so the colours come out clean and bright instead of brown.");

	private static ShieldColorsModule instance;

	/** The shield being drawn in first person right now (always yours). */
	private static ItemStack inHand = ItemStack.EMPTY;
	/** A shield held by an entity being drawn in third person, and that entity's id. */
	private static ItemStack held = ItemStack.EMPTY;
	private static int heldBy = -1;
	/** A banner pattern layer is being drawn for a shield: the colour to multiply it by, or -1. */
	private static int patternTint = -1;
	private static ItemStack plainShield;

	/** Ticks each other player (by entity id) has been holding a shield up. */
	private final Map<Integer, Integer> raisedTicks = new HashMap<>();
	/** Other players whose shield is disabled, by entity id. */
	private final Map<Integer, Down> down = new HashMap<>();
	private ClientLevel lastLevel;

	/**
	 * A disabled shield: the game time it works again and how long it is down for. "confirmed" is false while
	 * only our own hit says so; such a guess is dropped at "expectBy" unless the server confirms it first.
	 */
	private record Down(long until, int total, boolean confirmed, long expectBy) {
	}

	public ShieldColorsModule() {
		super("shield_colors", "Shield Colors", "Shields change colour with their state: green when ready, red while an axe has "
			+ "them disabled (yours and other players'), and your own colours for raising and blocking. Can fade back as the "
			+ "cooldown ends, draw shields in grey for clean colours, and colour your hotbar and banner shields.", Category.PVP, true);
		instance = this;
		for (var s : List.of(own, others, slots, patterns, readyOn, ready, raisingOn, raising, blockingOn, blocking, disabledOn, disabled, fade, grey)) {
			s.setUsable(() -> !EXTERNAL);
		}
		ready.setUsable(() -> !EXTERNAL && readyOn.get());
		raising.setUsable(() -> !EXTERNAL && raisingOn.get());
		blocking.setUsable(() -> !EXTERNAL && blockingOn.get());
		disabled.setUsable(() -> !EXTERNAL && disabledOn.get());
	}

	public static ShieldColorsModule get() {
		return instance;
	}

	@Override
	public String description() {
		return EXTERNAL ? "ShieldStatus mod is installed — using it instead. " + super.description() : super.description();
	}

	/** On, and not standing aside for the ShieldStatus mod. */
	public boolean active() {
		return enabled && !EXTERNAL;
	}

	@Override
	protected void onDisable() {
		raisedTicks.clear();
		down.clear();
	}

	// ---------- whose shield is being drawn ----------

	public static void beginHand(ItemStack stack) {
		inHand = stack.is(Items.SHIELD) ? stack : ItemStack.EMPTY;
	}

	public static void endHand() {
		inHand = ItemStack.EMPTY;
	}

	/** A held item is about to be drawn in third person by the entity with this id (-1 if not a player). */
	public static void beginHeld(int entityId, ItemStack stack) {
		held = entityId >= 0 && stack.is(Items.SHIELD) ? stack : ItemStack.EMPTY;
		heldBy = entityId;
	}

	public static void endHeld() {
		held = ItemStack.EMPTY;
		heldBy = -1;
	}

	/** The colour to multiply the shield being drawn right now by, or -1 for none. */
	public int tint() {
		if (!active()) return -1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return -1;
		if (!inHand.isEmpty()) return tintFor(mc, mc.player, inHand);
		if (!held.isEmpty()) {
			return mc.level.getEntity(heldBy) instanceof LivingEntity e ? tintFor(mc, e, held) : -1;
		}
		if (ShieldSkins.displayContext() == ItemDisplayContext.GUI) return slotTint();
		return -1; // on the ground, in item frames, on armour stands: as it is
	}

	/** The colour of shields in item slots (your shield's state), or -1. */
	public int slotTint() {
		Minecraft mc = Minecraft.getInstance();
		if (!active() || !slots.get() || mc.player == null) return -1;
		return tintFor(mc, mc.player, ownShield(mc));
	}

	/** True while the slot colour changes every frame (fading, or a Chroma colour), so slots must be redrawn. */
	public boolean slotsMoving() {
		Minecraft mc = Minecraft.getInstance();
		if (slotTint() == -1) return false;
		State s = state(mc, mc.player, ownShield(mc));
		if (s == State.DISABLED && fade.get()) return true;
		ColorSetting c = setting(s);
		return c != null && c.chroma();
	}

	private int tintFor(Minecraft mc, LivingEntity p, ItemStack shield) {
		boolean mine = p == mc.player;
		if (mine ? !own.get() : !others.get()) return -1;
		State s = state(mc, p, shield);
		int ready = readyOn.get() ? opaque(this.ready.get()) : WHITE;
		return switch (s) {
			case RAISING -> raisingOn.get() ? opaque(raising.get()) : ready;
			case BLOCKING -> blockingOn.get() ? opaque(blocking.get()) : ready;
			case DISABLED -> {
				int off = disabledOn.get() ? opaque(disabled.get()) : WHITE;
				yield fade.get() ? lerp(ready, off, cooldownLeft(mc, p, shield)) : off;
			}
			case READY -> ready;
		};
	}

	/** The colour setting a state shows, or null when it shows another state's colour (or none). */
	private ColorSetting setting(State s) {
		return switch (s) {
			case RAISING -> raisingOn.get() ? raising : readyOn.get() ? ready : null;
			case BLOCKING -> blockingOn.get() ? blocking : readyOn.get() ? ready : null;
			case DISABLED -> disabledOn.get() ? disabled : null;
			case READY -> readyOn.get() ? ready : null;
		};
	}

	/** Whether to draw the shield being drawn right now in grey (only shields this colours). */
	public boolean greyNow() {
		return active() && grey.get() && tint() != -1;
	}

	// ---------- banner patterns ----------

	/** The shield renderer is starting (or done with, -1) a shield: patterns drawn meanwhile get this colour. */
	public static void patternTint(int tint) {
		ShieldColorsModule m = instance;
		patternTint = m != null && m.patterns.get() ? tint : -1;
	}

	/** The colour for one banner pattern layer being drawn. */
	public static int patternColor(int color) {
		return patternTint == -1 ? color : multiply(color, patternTint);
	}

	// ---------- states ----------

	/** What this player's shield is doing now. */
	public State state(Minecraft mc, LivingEntity p, ItemStack shield) {
		if (p == mc.player) {
			if (mc.player.getCooldowns().isOnCooldown(shield)) return State.DISABLED;
			if (blockerInUse(p) == null) return State.READY;
			return p.isBlocking() ? State.BLOCKING : State.RAISING;
		}
		Down d = down.get(p.getId());
		if (d != null && mc.level.getGameTime() < d.until) return State.DISABLED;
		ItemStack up = blockerInUse(p);
		if (up == null) return State.READY;
		return raisedTicks.getOrDefault(p.getId(), 0) >= raiseDelay(up) ? State.BLOCKING : State.RAISING;
	}

	/** How much of a disabled shield's cooldown is left: 1 just disabled, 0 working again. */
	private float cooldownLeft(Minecraft mc, LivingEntity p, ItemStack shield) {
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		if (p == mc.player) return mc.player.getCooldowns().getCooldownPercent(shield, partial);
		Down d = down.get(p.getId());
		if (d == null || d.total <= 0) return 0;
		return Mth.clamp((d.until - mc.level.getGameTime() - partial) / d.total, 0f, 1f);
	}

	/** The shield in your hands, or a plain shield (the cooldown is shared by every shield). */
	private static ItemStack ownShield(Minecraft mc) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack s = mc.player.getItemInHand(hand);
			if (s.is(Items.SHIELD)) return s;
		}
		if (plainShield == null) plainShield = new ItemStack(Items.SHIELD);
		return plainShield;
	}

	/** The blocking item this player is holding up, from the server's flag, or null. */
	private static ItemStack blockerInUse(LivingEntity p) {
		if (!p.isUsingItem()) return null;
		ItemStack up = p.getItemInHand(p.getUsedItemHand());
		return !up.isEmpty() && up.has(DataComponents.BLOCKS_ATTACKS) ? up : null;
	}

	private static int raiseDelay(ItemStack shield) {
		BlocksAttacks blocks = shield.get(DataComponents.BLOCKS_ATTACKS);
		return blocks == null ? 0 : blocks.blockDelayTicks();
	}

	@Override
	public void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != lastLevel) {
			lastLevel = level;
			raisedTicks.clear();
			down.clear();
		}
		if (!active() || level == null) return;
		long now = level.getGameTime();
		down.values().removeIf(d -> now >= d.until || (!d.confirmed && now > d.expectBy));
		// Players, and mannequins (practice bots) holding shields.
		for (Entity e : level.entitiesForRendering()) {
			if (e == mc.player || !(e instanceof LivingEntity living)) continue;
			if (blockerInUse(living) != null) raisedTicks.merge(e.getId(), 1, Integer::sum);
			else raisedTicks.remove(e.getId());
		}
		if (!raisedTicks.isEmpty()) raisedTicks.keySet().removeIf(id -> !(level.getEntity(id) instanceof LivingEntity));
		if (!down.isEmpty()) down.keySet().removeIf(id -> level.getEntity(id) == null);
	}

	// ---------- other players' disabled shields ----------

	/** You're hitting this entity (before the attack goes to the server). */
	public static void onAttack(Player attacker, Entity target) {
		ShieldColorsModule m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.active() || mc.level == null || attacker != mc.player || !(target instanceof LivingEntity p) || p == mc.player) return;
		if (p instanceof Player player && (player.isCreative() || player.isSpectator())) return;
		ItemStack up = blockerInUse(p);
		if (up == null || m.raisedTicks.getOrDefault(p.getId(), 0) < raiseDelay(up)) return;
		Weapon weapon = attacker.getMainHandItem().get(DataComponents.WEAPON);
		int ticks = disableTicks(weapon == null ? 0 : weapon.disableBlockingForSeconds(), up);
		if (ticks <= 0) return;
		// Only if it faces us: the server ignores the shield when the hit comes from behind it.
		double dx = attacker.getX() - p.getX(), dz = attacker.getZ() - p.getZ();
		float yaw = p.getYHeadRot() * Mth.DEG_TO_RAD;
		if (-Mth.sin(yaw) * dx + Mth.cos(yaw) * dz <= 0) return;
		long now = mc.level.getGameTime();
		Down old = m.down.get(p.getId());
		if (old != null && old.confirmed && now < old.until) return;
		m.down.put(p.getId(), new Down(now + ticks, ticks, false, now + m.confirmWindow()));
	}

	/** An entity event from the server: older servers say "shield disabled" this way. */
	public static void onEntityEvent(Entity entity, byte event) {
		ShieldColorsModule m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.active() || event != EVENT_DISABLED || !(entity instanceof LivingEntity p) || p == mc.player || mc.level == null) return;
		ItemStack shield = shieldOf(p);
		m.confirm(mc, p, shield == null ? 100 : disableTicks(Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS, shield));
	}

	/**
	 * A sound from the server: when it's the sound a shield makes as it is disabled, played where someone holding
	 * that shield stands, their shield is down.
	 */
	public static void onSound(double x, double y, double z, Holder<SoundEvent> sound) {
		ShieldColorsModule m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.active() || mc.level == null || mc.player == null) return;
		Identifier played = sound.value().location();
		LivingEntity best = null;
		double bestDistance = 2.25;
		int ticks = 0;
		for (LivingEntity p : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(x - 2, y - 2, z - 2, x + 2, y + 3, z + 2))) {
			if (p == mc.player) continue;
			double d = p.distanceToSqr(x, y, z);
			if (d >= bestDistance) continue;
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack s = p.getItemInHand(hand);
				BlocksAttacks blocks = s.get(DataComponents.BLOCKS_ATTACKS);
				if (blocks == null || !blocks.disableSound().map(h -> h.value().location().equals(played)).orElse(false)) continue;
				best = p;
				bestDistance = d;
				ticks = disableTicks(Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS, s);
			}
		}
		if (best != null) m.confirm(mc, best, ticks);
	}

	/** The server says this player's shield was just disabled (for this long, unless our own hit knew better). */
	private void confirm(Minecraft mc, LivingEntity p, int ticks) {
		long now = mc.level.getGameTime();
		Down guess = down.get(p.getId());
		if (guess != null && !guess.confirmed && now < guess.until) {
			down.put(p.getId(), new Down(guess.until, guess.total, true, guess.until)); // our hit, confirmed
		} else if (ticks > 0) {
			down.put(p.getId(), new Down(now + ticks, ticks, true, now + ticks));
		}
	}

	/** How long a hit that disables blocking for this many seconds keeps this shield down, in ticks. */
	private static int disableTicks(float seconds, ItemStack shield) {
		BlocksAttacks blocks = shield.get(DataComponents.BLOCKS_ATTACKS);
		if (blocks == null) return 0;
		return Math.round(seconds * blocks.disableCooldownScale() * 20);
	}

	private static ItemStack shieldOf(LivingEntity p) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack s = p.getItemInHand(hand);
			if (s.has(DataComponents.BLOCKS_ATTACKS)) return s;
		}
		return null;
	}

	/** How long the server's confirmation of our own hit may take: your ping plus a little. */
	private int confirmWindow() {
		Minecraft mc = Minecraft.getInstance();
		int ping = 0;
		if (mc.getConnection() != null && mc.player != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			if (info != null) ping = info.getLatency();
		}
		return Mth.clamp(Mth.ceil(ping / 50.0) * 2 + CONFIRM_SLACK, CONFIRM_SLACK, 40);
	}

	// ---------- colours ----------

	private static int opaque(int argb) {
		return argb | 0xFF000000;
	}

	/** From a (t = 0) to b (t = 1). */
	private static int lerp(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF));
		int g = Math.round(Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF));
		int bl = Math.round(Mth.lerp(t, a & 0xFF, b & 0xFF));
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}

	private static int multiply(int a, int b) {
		int al = ((a >>> 24) * (b >>> 24)) / 255;
		int r = (((a >> 16) & 0xFF) * ((b >> 16) & 0xFF)) / 255;
		int g = (((a >> 8) & 0xFF) * ((b >> 8) & 0xFF)) / 255;
		int bl = ((a & 0xFF) * (b & 0xFF)) / 255;
		return al << 24 | r << 16 | g << 8 | bl;
	}

	// ---------- read by tests ----------

	/** Whether this module currently has this other player's shield down (and if the server confirmed it). */
	public String downState(LivingEntity p) {
		Down d = down.get(p.getId());
		return d == null ? "up" : d.confirmed ? "down" : "guessed";
	}
}
