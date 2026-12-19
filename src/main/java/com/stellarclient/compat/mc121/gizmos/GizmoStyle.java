package com.stellarclient.compat.mc121.gizmos;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 gizmo style: line colour and width, and an optional fill colour (0 = none).
public record GizmoStyle(int stroke, float width, int fill) {
	public static GizmoStyle stroke(int argb, float width) {
		return new GizmoStyle(argb, width, 0);
	}

	public static GizmoStyle strokeAndFill(int argb, float width, int fillArgb) {
		return new GizmoStyle(argb, width, fillArgb);
	}
}
*///?}
