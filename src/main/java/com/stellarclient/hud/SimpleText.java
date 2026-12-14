package com.stellarclient.hud;

import com.stellarclient.module.Category;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;

/** A one-line text module defined by functions, for the many small info readouts. */
public class SimpleText extends TextModule {
	private final Function<Minecraft, String> value;
	private final Function<Minecraft, String> label;
	private final Predicate<Minecraft> show;

	public SimpleText(String id, String name, String description, Category category, int x, int y, boolean right,
		Function<Minecraft, String> value, Function<Minecraft, String> label, Predicate<Minecraft> show) {
		super(id, name, description, category, x, y, right);
		this.value = value;
		this.label = label;
		this.show = show;
	}

	@Override
	protected String value(Minecraft mc) {
		return value.apply(mc);
	}

	@Override
	protected String label(Minecraft mc) {
		return label.apply(mc);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && show.test(mc);
	}
}
