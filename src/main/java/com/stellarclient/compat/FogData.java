package com.stellarclient.compat;

//? if =1.21.2 {
/*// The fog distances newer versions keep in a mutable FogData; on 1.21.2 FogRendererMixin fills one from the
// game's FogParameters and builds new parameters from it.
public final class FogData {
	public float environmentalStart;
	public float environmentalEnd;
	public float skyEnd;
	public float cloudEnd;

	public FogData(float start, float end) {
		environmentalStart = start;
		environmentalEnd = end;
		skyEnd = end;
		cloudEnd = end;
	}
}
*///?}
