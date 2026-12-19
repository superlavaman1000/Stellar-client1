package com.stellarclient.compat.cursor;

//? if =1.21.5 {
/*// 1.21.5 has no cursor shapes for screens (added in 1.21.9): a stand-in so requestCursor calls compile; they do nothing.
public final class CursorType {
	final String name;

	CursorType(String name) {
		this.name = name;
	}

	@Override
	public String toString() {
		return name;
	}
}
*///?}
