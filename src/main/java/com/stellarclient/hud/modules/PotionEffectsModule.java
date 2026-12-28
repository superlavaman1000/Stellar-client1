package com.stellarclient.hud.modules;

import com.google.gson.JsonElement;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if !=26.1 && !=1.21.6 {
import net.minecraft.client.gui.Hud;
//?} else
/*import net.minecraft.client.gui.Gui;*/
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

/**
 * Active potion effects with level and time left. The Advancement style draws each effect as an advancement
 * pop-up: the game's toast box, the effect's icon where the item sits, its name as the title and the time left
 * underneath, with a thin bar along the bottom that runs down as it wears off. The List style is a compact panel.
 * Effects in their last 10 seconds turn red, and their icon fades in and out like vanilla's.
 */
public class PotionEffectsModule extends HudModule {
	private static final Identifier TOAST = Identifier.withDefaultNamespace("toast/advancement");
	private static final int TOAST_W = 160, TOAST_H = 32, TOAST_GAP = 2;
	/** Vanilla's title colours on advancement toasts (yellow), and red for harmful effects. */
	private static final int TITLE = 0xFFFFFF00, TITLE_HARMFUL = 0xFFFF5555, ENDING = 0xFFFF5555;
	/** Effects with less than this many ticks left count as running out. */
	private static final int ENDING_TICKS = 200;

	/** Advancement replaced the earlier "Cards" style, so a saved "Cards" loads as Advancement. */
	public final ModeSetting style = add(new ModeSetting("style", "Style", "Advancement", "Advancement", "List") {
		@Override
		public void fromJson(JsonElement json) {
			if (json.isJsonPrimitive() && json.getAsString().equals("Cards")) set("Advancement");
			else super.fromJson(json);
		}
	});
	/** Hides vanilla's effect icons in the top-right corner while this module shows the effects. */
	public final BooleanSetting hideVanilla = add(new BooleanSetting("hide_vanilla", "Hide vanilla effect icons", true));
	/** The longest duration seen for each effect, so the toast's bar can show how much is left. */
	private final Map<Object, Integer> longest = new HashMap<>();

	private static final String[] NUMERALS = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
	private static final int PAD_X = 5;
	private static final int PAD_Y = 3;

	public PotionEffectsModule() {
		super("potion_effects", "Potion Effects", "Active effects with level and time left.", 4, 140, false, false);
	}

	/** One effect with its texts: the name with the level, that name cut to fit a toast, and the time left. */
	private record Row(MobEffectInstance effect, String name, String title, String time) {
	}

	private List<Row> rows = List.of();
	/** What the rows were worked out for: every effect with its time and level, the tick rate, the language and the fonts. */
	private long rowsKey;
	private Object rowsPlayer;
	/** True once the rows were looked at in the drawing going on. */
	private boolean fresh;

	@Override
	protected void forget() {
		fresh = false;
	}

	/**
	 * The effects vanilla shows an icon for, soonest to run out first; endless and beacon effects come last.
	 * Sorted and written out again only when one of them changed (their time does so every tick).
	 */
	private List<Row> rows(Minecraft mc) {
		if (mc.player == null) return List.of();
		if (fresh && holding()) return rows;
		long key = HudText.generation() * 31L + (mc.level != null ? Float.floatToIntBits(mc.level.tickRateManager().tickrate()) : 0);
		for (MobEffectInstance e : mc.player.getActiveEffects()) {
			key = mixKey(key, System.identityHashCode(e));
			key = mixKey(key, e.getDuration());
			key = mixKey(key, e.getAmplifier() * 4L + (e.showIcon() ? 2 : 0) + (e.isAmbient() ? 1 : 0));
		}
		if (key != rowsKey || rowsPlayer != mc.player) {
			rowsKey = key;
			rowsPlayer = mc.player;
			rows = build(mc);
		}
		fresh = holding();
		return rows;
	}

	private static long mixKey(long key, long value) {
		return Long.rotateLeft((key ^ value) * 0x9E3779B97F4A7C15L, 29);
	}

	private List<Row> build(Minecraft mc) {
		List<MobEffectInstance> effects = new ArrayList<>();
		for (MobEffectInstance e : mc.player.getActiveEffects()) if (e.showIcon()) effects.add(e);
		effects.sort(null);
		List<Row> out = new ArrayList<>(effects.size());
		for (MobEffectInstance e : effects) {
			String name = name(e);
			out.add(new Row(e, name, Ui.ellipsize(mc.font, name, TOAST_W - 30 - 6), time(mc, e)));
		}
		longest.keySet().removeIf(k -> {
			for (MobEffectInstance e : effects) if (e.getEffect().equals(k)) return false;
			return true;
		});
		return out;
	}

	private static String name(MobEffectInstance effect) {
		int amp = effect.getAmplifier();
		String level = amp >= 0 && amp < NUMERALS.length ? NUMERALS[amp] : " " + (amp + 1);
		return effect.getEffect().value().getDisplayName().getString() + level;
	}

	private static String time(Minecraft mc, MobEffectInstance effect) {
		float tickRate = mc.level != null ? mc.level.tickRateManager().tickrate() : 20f;
		return MobEffectUtil.formatDuration(effect, 1f, tickRate).getString();
	}

	/** Running out: a timed effect in its last 10 seconds (beacon effects keep refreshing, so never). */
	private static boolean ending(MobEffectInstance effect) {
		return !effect.isInfiniteDuration() && !effect.isAmbient() && effect.endsWithin(ENDING_TICKS);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return !rows(mc).isEmpty();
	}

	/** True when vanilla's effect icons should be skipped: this module is on, shown, and set to replace them. */
	public boolean hidesVanillaIcons() {
		return enabled && hideVanilla.get() && !com.stellarclient.hud.StellarHud.hidden;
	}

	private boolean toasts() {
		return style.is("Advancement");
	}

	/**
	 * How many toasts fit on screen at this module's scale. With more effects the last one sums up the rest, which
	 * are the longest-lasting ones, so effects about to run out always get a full toast.
	 */
	private int toastRows(Minecraft mc, int count) {
		float screenH = mc.getWindow().getGuiScaledHeight() / Math.max(0.01f, scaleFactor());
		int fit = Math.max(1, (int) ((screenH + TOAST_GAP) / (TOAST_H + TOAST_GAP)));
		return Math.min(count, fit);
	}

	@Override
	public int width(Minecraft mc) {
		if (toasts()) return TOAST_W;
		int w = 0;
		for (Row row : rows(mc)) {
			w = Math.max(w, HudText.width(mc.font, row.name() + "  " + row.time()));
		}
		return w + PAD_X * 2;
	}

	@Override
	public int height(Minecraft mc) {
		if (toasts()) return Math.max(1, toastRows(mc, rows(mc).size())) * (TOAST_H + TOAST_GAP) - TOAST_GAP;
		return rows(mc).size() * (mc.font.lineHeight + 2) + PAD_Y * 2 - 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		if (toasts()) {
			renderToasts(g, mc, left, top);
			return;
		}
		int w = unscaledWidth(mc);
		accentPanel(g, left, top, w, unscaledHeight(mc));
		int y = top + PAD_Y;
		for (Row row : rows(mc)) {
			MobEffectInstance effect = row.effect();
			String time = row.time();
			int effectColor = 0xFF000000 | effect.getEffect().value().getColor();
			HudText.draw(g, mc.font, row.name(), left + PAD_X, y, effectColor, true);
			HudText.draw(g, mc.font, time, left + w - PAD_X - HudText.width(mc.font, time), y, ending(effect) ? Theme.BAD : Theme.withAlpha(text(), 0xCC), true);
			y += mc.font.lineHeight + 2;
		}
	}

	private void renderToasts(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		List<Row> list = rows(mc);
		int rows = toastRows(mc, list.size());
		int y = top;
		for (int i = 0; i < rows; i++) {
			if (i == rows - 1 && list.size() > rows) {
				renderMore(g, mc, list.subList(i, list.size()), left, y);
				break;
			}
			renderToast(g, mc, list.get(i), left, y);
			y += TOAST_H + TOAST_GAP;
		}
	}

	/** One effect as an advancement toast, laid out like vanilla's: icon at 8,8, title at 30,7, line at 30,18. */
	private void renderToast(GuiGraphicsExtractor g, Minecraft mc, Row row, int x, int y) {
		MobEffectInstance effect = row.effect();
		g.blitSprite(RenderPipelines.GUI_TEXTURED, TOAST, x, y, TOAST_W, TOAST_H);
		//? if !=26.1 {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), x + 7, y + 7, 18, 18, ARGB.white(iconAlpha(effect)));
		//?} else
		/*g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effect.getEffect()), x + 7, y + 7, 18, 18, ARGB.white(iconAlpha(effect)));*/
		boolean harmful = effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
		HudText.draw(g, mc.font, row.title(), x + 30, y + 7, harmful ? TITLE_HARMFUL : TITLE, false);
		String line = effect.isInfiniteDuration() ? "No time limit" : row.time() + " left";
		HudText.draw(g, mc.font, line, x + 30, y + 18, ending(effect) ? ENDING : 0xFFFFFFFF, false);
		if (effect.isInfiniteDuration() || effect.isAmbient()) return;
		// A thin bar along the inside of the bottom edge: how much is left of the longest time seen.
		int max = Math.max(longest.getOrDefault(effect.getEffect(), 0), effect.getDuration());
		longest.put(effect.getEffect(), max);
		float left01 = max <= 0 ? 0 : effect.getDuration() / (float) max;
		int bx = x + 4, bw = TOAST_W - 8, by = y + TOAST_H - 4;
		int color = ending(effect) ? ENDING : 0xFF000000 | effect.getEffect().value().getColor();
		g.fill(bx, by, bx + bw, by + 1, 0x40000000);
		g.fill(bx, by, bx + Math.round(bw * left01), by + 1, Theme.withAlpha(color, 0xCC));
	}

	/** The last toast when not all fit: the remaining effects' icons in a row, with how many there are. */
	private void renderMore(GuiGraphicsExtractor g, Minecraft mc, List<Row> rest, int x, int y) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, TOAST, x, y, TOAST_W, TOAST_H);
		String count = "+" + rest.size();
		int textX = x + TOAST_W - 7 - HudText.width(mc.font, count);
		int ix = x + 7;
		for (Row row : rest) {
			MobEffectInstance effect = row.effect();
			if (ix + 18 > textX - 4) break;
			//? if !=26.1 {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), ix, y + 7, 18, 18, ARGB.white(iconAlpha(effect)));
			//?} else
			/*g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effect.getEffect()), ix, y + 7, 18, 18, ARGB.white(iconAlpha(effect)));*/
			ix += 20;
		}
		HudText.draw(g, mc.font, count, textX, y + 12, TITLE, false);
	}

	/** Vanilla's fade for an effect icon in its last 10 seconds, pulsing a little faster as time runs out. */
	private static float iconAlpha(MobEffectInstance effect) {
		if (!ending(effect)) return 1f;
		int remaining = effect.getDuration();
		int usedSeconds = 10 - remaining / 20;
		float alpha = Mth.clamp(remaining / 10f / 5f * 0.5f, 0f, 0.5f)
			+ Mth.cos(remaining * (float) Math.PI / 5f) * Mth.clamp(usedSeconds / 10f * 0.25f, 0f, 0.25f);
		return Mth.clamp(alpha, 0f, 1f);
	}
}
