package com.stellarclient.cosmetics.sky;

import com.stellarclient.cosmetics.Cosmetic;
import java.util.EnumMap;
import java.util.Map;

/** Which sky each Skies cosmetic is. */
public final class Skies {
	private static final Map<Cosmetic, SkyArt> ART = new EnumMap<>(Cosmetic.class);

	static {
		ART.put(Cosmetic.AURORA_VEIL_SKY, new AuroraVeil());
		ART.put(Cosmetic.NEBULA_TIDE_SKY, new NebulaTide());
		ART.put(Cosmetic.STARFALL_SKY, new Starfall());
		ART.put(Cosmetic.THUNDERHEAD_SKY, new Thunderhead());
		ART.put(Cosmetic.GALACTIC_CORE_SKY, new GalacticCore());
		ART.put(Cosmetic.AMBER_HORIZON_SKY, new AmberHorizon());
		ART.put(Cosmetic.PETAL_DUSK_SKY, new PetalDusk());
		ART.put(Cosmetic.RINGED_GIANT_SKY, new RingedGiant());
		ART.put(Cosmetic.PASTEL_CALM_SKY, new PastelCalm());
	}

	private Skies() {
	}

	/** The sky a cosmetic shows, or null if it isn't one. */
	public static SkyArt art(Cosmetic c) {
		return c == null ? null : ART.get(c);
	}

	/** Whether the sky moves (for its card: "Animated" or "Still"). */
	public static boolean animated(Cosmetic c) {
		SkyArt a = art(c);
		return a != null && a.animated();
	}
}
