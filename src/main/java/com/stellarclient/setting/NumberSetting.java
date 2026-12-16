package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A number on a slider, kept between min and max and rounded to step. */
public class NumberSetting extends Setting<Double> {
	private final double min;
	private final double max;
	private final double step;
	private final String suffix;

	public NumberSetting(String id, String name, double defaultValue, double min, double max, double step, String suffix) {
		super(id, name, defaultValue);
		this.min = min;
		this.max = max;
		this.step = step;
		this.suffix = suffix;
	}

	public double min() {
		return min;
	}

	public double max() {
		return max;
	}

	public double step() {
		return step;
	}

	/** Position of the value along the slider, 0..1. */
	public double fraction() {
		return (get() - min) / (max - min);
	}

	public void setFraction(double fraction) {
		set(min + Math.max(0, Math.min(1, fraction)) * (max - min));
	}

	@Override
	public void set(Double v) {
		double clamped = Math.max(min, Math.min(max, v));
		super.set(Math.round(clamped / step) * step);
	}

	public String format() {
		double v = get();
		String text = step >= 1 ? Long.toString(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.2f", v);
		return text + suffix;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(get());
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json.isJsonPrimitive()) set(json.getAsDouble());
	}
}
