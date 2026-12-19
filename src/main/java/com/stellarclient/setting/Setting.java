package com.stellarclient.setting;

import com.google.gson.JsonElement;

/** One adjustable option on a module (a toggle, a slider, a color...). */
public abstract class Setting<T> {
	private final String id;
	private final String name;
	private final T defaultValue;
	protected T value;
	private String group;
	private String section;
	private String hint;
	private java.util.function.BooleanSupplier usable;
	private Runnable onChange;

	protected Setting(String id, String name, T defaultValue) {
		this.id = id;
		this.name = name;
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	/** Puts this setting in a section of its own on the module's settings page (with the others of the same group). */
	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S group(String title) {
		this.group = title;
		return (S) this;
	}

	/** The settings-page section this setting belongs in, or null for the module's main section. */
	public String group() {
		return group;
	}

	public T get() {
		return value;
	}

	public void set(T value) {
		boolean changed = !java.util.Objects.equals(this.value, value);
		this.value = value;
		if (changed) changed();
	}

	/** Runs whenever the value really changes (by the player, a reset or a loaded config). */
	public void onChange(Runnable onChange) {
		this.onChange = onChange;
	}

	protected void changed() {
		if (onChange != null) onChange.run();
	}

	public void reset() {
		set(defaultValue);
	}

	/** The value a reset puts back. */
	public T defaultValue() {
		return defaultValue;
	}

	/** Heading this setting sits under on the settings page, or null for the page's usual section. */
	public String section() {
		return section;
	}

	public void setSection(String section) {
		this.section = section;
	}

	/** A sentence about the option, shown as the row's tooltip; null for none. */
	public String hint() {
		return hint;
	}

	public void setHint(String hint) {
		this.hint = hint;
	}

	/** False while another option makes this one do nothing: its row is greyed out. */
	public boolean usable() {
		return usable == null || usable.getAsBoolean();
	}

	public void setUsable(java.util.function.BooleanSupplier usable) {
		this.usable = usable;
	}

	public abstract JsonElement toJson();

	public abstract void fromJson(JsonElement json);
}
