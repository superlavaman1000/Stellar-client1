package com.stellarclient.compat.mc121.gizmos;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 gizmo handle: on 1.21 gizmos are drawn at once, so there is nothing to keep alive.
public final class GizmoProperties {
	static final GizmoProperties NONE = new GizmoProperties();

	public GizmoProperties persistForMillis(int millis) {
		return this;
	}
}
*///?}
