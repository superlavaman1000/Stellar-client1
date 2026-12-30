package com.stellarclient.qol;

import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Look At: names the block or mob under your crosshair. For blocks the tool that breaks it and whether the one you
 * hold will do, how far crops have grown and how strong a redstone signal is; for mobs their health, and a horse's
 * speed and jump. Players only get their name, and nothing hidden is given away (an infested block reads as the
 * stone it looks like, invisible mobs don't show).
 */
public class LookAtModule extends HudModule {
	public final BooleanSetting blocks = add(new BooleanSetting("blocks", "Blocks", true));
	public final BooleanSetting tool = add(new BooleanSetting("tool", "The right tool", true));
	public final BooleanSetting details = add(new BooleanSetting("details", "Crop growth and redstone power", true));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Mobs and players", true));
	public final BooleanSetting health = add(new BooleanSetting("health", "Mob health", true));
	public final BooleanSetting horses = add(new BooleanSetting("horses", "Horse speed and jump", true));

	private static final int TOP = 28;

	private record Line(String text, int color) {
	}

	/** What is shown: an icon (may be empty), a name, and lines under it. */
	private record Info(ItemStack icon, String title, List<Line> lines) {
	}

	/** The answer of the drawing going on. */
	private Info kept;
	private boolean asked;

	public LookAtModule() {
		super("look_at", "Look At", "Names the block or mob you look at: the right tool, crop growth, mob health, horse speed and jump.",
			Category.HUD, false, 0, TOP, false, false);
	}

	@Override
	protected void forget() {
		kept = null;
		asked = false;
	}

	private Info info(Minecraft mc) {
		if (!holding()) return find(mc);
		if (!asked) {
			kept = find(mc);
			asked = true;
		}
		return kept;
	}

	/** The lines shown now, the name first; empty when there's nothing to show. (For tests.) */
	public List<String> textForTest(Minecraft mc) {
		Info i = find(mc);
		List<String> out = new ArrayList<>();
		if (i == null) return out;
		out.add(i.title);
		for (Line l : i.lines) out.add(l.text);
		return out;
	}

	private Info find(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.hitResult == null) return null;
		if (mc.hitResult instanceof EntityHitResult e) return mobs.get() ? entity(mc, e.getEntity()) : null;
		if (mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && blocks.get()) return block(mc, b);
		return null;
	}

	private Info block(Minecraft mc, BlockHitResult hit) {
		BlockState state = mc.level.getBlockState(hit.getBlockPos());
		if (state.isAir()) return null;
		// An infested block looks like plain stone in the world, so it says so here too.
		Block block = state.getBlock() instanceof InfestedBlock infested ? infested.getHostBlock() : state.getBlock();
		List<Line> lines = new ArrayList<>();
		if (tool.get()) {
			String name = toolFor(state);
			boolean needed = block.defaultBlockState().requiresCorrectToolForDrops();
			boolean right = mc.player.getMainHandItem().isCorrectToolForDrops(block.defaultBlockState());
			if (state.getDestroySpeed(mc.level, hit.getBlockPos()) < 0) lines.add(new Line("Can't be broken", Theme.TEXT_DIM));
			else if (name != null) {
				if (!needed) lines.add(new Line(name, Theme.TEXT_DIM));
				else lines.add(new Line((right ? "✔ " : "✘ ") + name, right ? Theme.GOOD : Theme.BAD));
			}
		}
		if (details.get()) {
			for (Property<?> p : state.getProperties()) {
				if (!(p instanceof IntegerProperty number)) continue;
				int value = state.getValue(number);
				if (p.getName().equals("age") && grows(block)) {
					int max = 0;
					for (int v : number.getPossibleValues()) max = Math.max(max, v);
					lines.add(value >= max ? new Line("Fully grown", Theme.GOOD) : new Line("Grown " + Math.round(value * 100f / max) + "%", Theme.WARN));
				} else if (p.getName().equals("power")) lines.add(new Line("Power " + value, value > 0 ? Theme.BAD : Theme.TEXT_DIM));
				else if (p.getName().equals("honey_level")) lines.add(new Line("Honey " + value + "/5", value >= 5 ? Theme.GOOD : Theme.WARN));
				else if (p.getName().equals("delay")) lines.add(new Line("Delay " + value + (value == 1 ? " tick" : " ticks"), Theme.TEXT_DIM));
			}
		}
		return new Info(new ItemStack(block), block.getName().getString(), lines);
	}

	private static boolean grows(Block b) {
		return b instanceof CropBlock || b instanceof NetherWartBlock || b instanceof CocoaBlock || b instanceof SweetBerryBushBlock;
	}

	/** "Pickaxe, iron or better", or null for blocks no tool is made for. */
	private static String toolFor(BlockState state) {
		String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "Pickaxe" : state.is(BlockTags.MINEABLE_WITH_AXE) ? "Axe"
			: state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "Shovel" : state.is(BlockTags.MINEABLE_WITH_HOE) ? "Hoe" : null;
		if (tool == null) return null;
		if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) return tool + ", diamond or better";
		if (state.is(BlockTags.NEEDS_IRON_TOOL)) return tool + ", iron or better";
		if (state.is(BlockTags.NEEDS_STONE_TOOL)) return tool + ", stone or better";
		return tool;
	}

	private Info entity(Minecraft mc, Entity e) {
		if (e.isInvisibleTo(mc.player) || e.isInvisible()) return null;
		String name = e.getDisplayName().getString();
		if (Modules.STREAMER.rewrites()) name = Modules.STREAMER.clean(name);
		List<Line> lines = new ArrayList<>();
		if (e instanceof LivingEntity living && !(e instanceof Player)) {
			// a mob with a name still says what it is
			if (e.hasCustomName()) lines.add(new Line(e.getType().getDescription().getString(), Theme.TEXT_DIM));
			if (living.isBaby()) lines.add(new Line("Baby", Theme.TEXT_DIM));
			if (health.get() && ServerRules.allows("damage_indicators")) {
				float now = living.getHealth(), max = living.getMaxHealth();
				lines.add(new Line(number(now / 2) + " / " + number(max / 2) + " ♥", Theme.ratioColor(max <= 0 ? 0 : now / max)));
			}
			if (horses.get() && horse(living)) {
				double speed = living.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
				double j = living.getAttributeValue(Attributes.JUMP_STRENGTH);
				double jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
				lines.add(new Line("Speed " + number(speed) + " blocks/s", Theme.TEXT_DIM));
				lines.add(new Line("Jump " + number(Math.max(0, jump)) + " blocks", Theme.TEXT_DIM));
			}
		}
		return new Info(ItemStack.EMPTY, name, lines);
	}

	private static boolean horse(LivingEntity e) {
		//? if >=1.21.11 {
		return e instanceof net.minecraft.world.entity.animal.equine.AbstractHorse;
		//?} else
		/*return e instanceof net.minecraft.world.entity.animal.horse.AbstractHorse;*/
	}

	private static String number(double v) {
		String s = String.format(Locale.ROOT, "%.1f", v);
		return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return info(mc) != null;
	}

	@Override
	public int width(Minecraft mc) {
		Info i = info(mc);
		if (i == null) return 60;
		int w = HudText.width(mc.font, i.title);
		for (Line l : i.lines) w = Math.max(w, HudText.width(mc.font, l.text));
		return w + 12 + (i.icon.isEmpty() ? 0 : 20);
	}

	@Override
	public int height(Minecraft mc) {
		Info i = info(mc);
		if (i == null) return 15;
		int text = 10 * (1 + i.lines.size()) + 5;
		return i.icon.isEmpty() ? text : Math.max(22, text);
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		Info i = info(mc);
		if (i == null) return;
		int h = height(mc), x = left + 6;
		accentPanel(g, left, top, width(mc), h);
		if (!i.icon.isEmpty()) {
			g.item(i.icon, left + 4, top + (h - 16) / 2);
			x += 18;
		}
		int y = top + (h - 10 * (1 + i.lines.size()) + 2) / 2;
		HudText.draw(g, mc.font, i.title, x, y, text(), true);
		for (Line l : i.lines) HudText.draw(g, mc.font, l.text, x, y += 10, l.color, true);
	}

	/** Centred at the top, under the boss bar, unless moved. */
	@Override
	public int screenLeft(Minecraft mc, int screenW) {
		return x == 0 && y == TOP && !anchorBottom && !anchorRight ? (screenW - screenWidth(mc)) / 2 : super.screenLeft(mc, screenW);
	}
}
