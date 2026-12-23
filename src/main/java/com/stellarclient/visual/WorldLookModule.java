package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import java.time.LocalTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * The time of day and the weather you see. Only drawing is changed: the WorldLook mixins ask here where the sky, the
 * light, the fog and the rain are drawn, while the world keeps the server's own time and weather. So clocks, beds,
 * daylight sensors, mobs and the Day Counter are untouched.
 */
public class WorldLookModule extends Module {
	private static final long DAY = 24000;

	public final ModeSetting time = add("Time", new ModeSetting("time", "Time of day", "Server time", "Server time", "Fixed time", "Real clock"),
		"Only what you see: clocks, beds and mobs follow the server's time. Real clock uses your computer's.");
	public final NumberSetting hour = add("Time", new NumberSetting("hour", "Fixed time", 12, 0, 24, 0.25, "") {
		@Override
		public String format() {
			int minutes = (int) Math.round(get() * 60) % (24 * 60);
			return String.format(java.util.Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60);
		}
	}, "6:00 is sunrise, 12:00 noon, 18:00 sunset and 0:00 midnight.");
	public final ModeSetting weather = add("Weather", new ModeSetting("weather", "Weather", "Server weather", "Server weather", "Clear", "Rain", "Thunder", "Snow"),
		"Only what you see and hear of it. Rain falls as snow in cold places and not at all in deserts, as always; Snow falls everywhere. Real lightning still strikes.");

	public WorldLookModule() {
		super("world_look", "Time and Weather",
			"Pick the time of day and the weather you see. The game itself keeps the server's time and weather.", Category.VISUALS, false);
		hour.setUsable(() -> time.is("Fixed time"));
	}

	/** The world being drawn, when its sky follows this module: on, and a place with day, night and weather of its own. */
	private ClientLevel world() {
		if (!enabled) return null;
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling() && level.dimension() != Level.END ? level : null;
	}

	/** The clock to draw with. The day number stays, so the moon keeps its phase. */
	private long shownTicks(long real) {
		double hours = time.is("Fixed time") ? hour.get() : LocalTime.now().toSecondOfDay() / 3600.0;
		return Math.floorDiv(real, DAY) * DAY + Math.floorMod(Math.round(hours * 1000) + 18000, DAY); // Minecraft's day starts at 6:00
	}

	private boolean changesTime() {
		return !time.is("Server time");
	}

	// ---------------------------------------------------------------- what the mixins ask while drawing

	/** How hard it rains or snows on screen, 0 to 1. */
	public float rain(float real) {
		if (!enabled || weather.is("Server weather") || world() == null) return real;
		return weather.is("Clear") ? 0 : 1;
	}

	/** How much of a thunderstorm it is on screen, 0 to 1. */
	public float thunder(float real) {
		if (!enabled || weather.is("Server weather") || world() == null) return real;
		return weather.is("Thunder") ? 1 : 0;
	}

	/** What falls at a place: the biome's own, or snow everywhere. Asked for loaded chunks only. */
	public Biome.Precipitation precipitation(Biome.Precipitation real) {
		return enabled && weather.is("Snow") && world() != null ? Biome.Precipitation.SNOW : real;
	}

	//? if <1.21.11 {
	/*// Where the sun stands, as a share of the day.
	public float timeOfDay(float real) {
		if (!enabled || !changesTime()) return real;
		ClientLevel level = world();
		return level == null ? real : level.dimensionType().timeOfDay(shownTicks(level.getDayTime()));
	}

	// The same as an angle.
	public float sunAngle(float real) {
		if (!enabled || !changesTime()) return real;
		return world() == null ? real : timeOfDay(0) * (float) (Math.PI * 2);
	}
	*///?} else {
	// The sky's, light's and fog's values come from a table of layers (biome, time, weather) there, shared with the game's
	// own logic and cached every tick. So drawing gets a second one, built the same way but with this module's clock and weather.

	private net.minecraft.world.attribute.EnvironmentAttributeSystem look;
	private ClientLevel lookOf;
	/** A tick passed: the values worked out in the last one are old. */
	private boolean stale;

	/** The table the camera reads this value from. Sounds, spawning and the like keep the world's own. */
	public net.minecraft.world.attribute.EnvironmentAttributeSystem attributes(Level level, net.minecraft.world.attribute.EnvironmentAttribute<?> attribute,
		net.minecraft.world.attribute.EnvironmentAttributeSystem real) {
		if (!enabled || (!changesTime() && weather.is("Server weather"))) return real;
		ClientLevel world = world();
		if (world == null || world != level) return real;
		var id = net.minecraft.core.registries.BuiltInRegistries.ENVIRONMENT_ATTRIBUTE.getKey(attribute);
		if (id == null || !id.getPath().startsWith("visual/")) return real;
		if (look == null || lookOf != world) {
			look = build(world);
			lookOf = world;
		} else if (stale) {
			look.invalidateTickCache();
		}
		stale = false;
		return look;
	}

	@Override
	public void tick(Minecraft mc) {
		stale = true;
		// Don't keep a world alive after leaving it, nor the table while it isn't used.
		if (look != null && (!enabled || mc.level != lookOf)) {
			look = null;
			lookOf = null;
		}
	}

	/** The same layers ClientLevel gives its own table. */
	private net.minecraft.world.attribute.EnvironmentAttributeSystem build(ClientLevel level) {
		var builder = net.minecraft.world.attribute.EnvironmentAttributeSystem.builder();
		//? if >=26.3 {
		builder.addStaticLayers(level);
		//?} else {
		/*builder.addConstantLayer(level.dimensionType().attributes());
		com.stellarclient.mixin.WorldLookLayersInvoker.stellar$addBiomeLayer(builder,
			level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME), level.getBiomeManager());
		*///?}
		//? if >=26.1 {
		net.minecraft.world.clock.ClockManager clocks = shownClocks(level);
		//?} else
		/*java.util.function.LongSupplier clocks = () -> changesTime() ? shownTicks(level.getDayTime()) : level.getDayTime();*/
		level.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clocks));
		net.minecraft.world.attribute.WeatherAttributes.addBuiltinLayers(builder, new net.minecraft.world.attribute.WeatherAttributes.WeatherAccess() {
			@Override
			public float rainLevel() {
				return rain(level.getRainLevel(1));
			}

			@Override
			public float thunderLevel() {
				return thunder(level.getThunderLevel(1));
			}
		});
		// Lightning lights up the sky (unless flashes are hidden in the accessibility options).
		SkyFlash flash = (SkyFlash) level;
		//? if >=26.3 {
		org.joml.Vector3fc white = new org.joml.Vector3f(0.8F, 0.8F, 1);
		//?} else
		/*int white = net.minecraft.util.ARGB.color(204, 204, 255);*/
		builder.addTimeBasedLayer(net.minecraft.world.attribute.EnvironmentAttributes.SKY_COLOR,
			(color, tick) -> flash.stellar$skyFlash() > 0 ? net.minecraft.util.ARGB.srgbLerp(0.22F, color, white) : color);
		builder.addTimeBasedLayer(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR,
			(factor, tick) -> flash.stellar$skyFlash() > 0 ? 1F : factor);
		return builder.build();
	}

	//? if >=26.1 {
	/** The world's clocks, with the one that makes day and night showing this module's time. */
	private net.minecraft.world.clock.ClockManager shownClocks(ClientLevel level) {
		net.minecraft.world.clock.ClockManager real = level.clockManager();
		var day = level.dimensionType().defaultClock();
		//? if >=26.3 {
		return clock -> {
			net.minecraft.world.clock.ClockInstance now = real.getInstance(clock);
			return day.isPresent() && day.get().equals(clock) ? new ShownClock(now) : now;
		};
		//?} else
		/*return clock -> day.isPresent() && day.get().equals(clock) && changesTime() ? shownTicks(real.getTotalTicks(clock)) : real.getTotalTicks(clock);*/
	}
	//?}

	//? if >=26.3 {
	private final class ShownClock implements net.minecraft.world.clock.ClockInstance {
		private final net.minecraft.world.clock.ClockInstance real;

		ShownClock(net.minecraft.world.clock.ClockInstance real) {
			this.real = real;
		}

		@Override
		public long totalTicks() {
			return changesTime() ? shownTicks(real.totalTicks()) : real.totalTicks();
		}

		@Override
		public float partialTick() {
			return changesTime() ? 0 : real.partialTick();
		}

		@Override
		public float rate() {
			return real.rate();
		}

		@Override
		public boolean isPaused() {
			return real.isPaused();
		}
	}
	//?}

	/** The world's lightning flash, answered by ClientLevel (WorldLookLevelMixin). */
	public interface SkyFlash {
		int stellar$skyFlash();
	}
	//?}
}
