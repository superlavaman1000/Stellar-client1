package com.stellarclient.practice;

/** How the practice bot moves and fights. */
public enum BotDifficulty {
	STATIONARY("Stationary", "Stands still and never hits back. A target dummy.", 0f, 0, 1f, false, 0),
	EASY("Easy", "Walks at you, swings slowly and misses a lot.", 0.085f, 20, 0.35f, false, 10),
	NORMAL("Normal", "Sprints in, strafes and hits on cooldown.", 0.1f, 13, 0.15f, true, 6),
	HARD("Hard", "Fast, accurate, strafes and jumps for critical hits.", 0.112f, 11, 0.05f, true, 3);

	public final String displayName;
	public final String description;
	final float speed;
	final int attackTicks;
	final float missChance;
	final boolean strafes;
	final int reactionTicks;

	BotDifficulty(String displayName, String description, float speed, int attackTicks, float missChance, boolean strafes, int reactionTicks) {
		this.displayName = displayName;
		this.description = description;
		this.speed = speed;
		this.attackTicks = attackTicks;
		this.missChance = missChance;
		this.strafes = strafes;
		this.reactionTicks = reactionTicks;
	}

	public static BotDifficulty byName(String name) {
		for (BotDifficulty d : values()) if (d.displayName.equals(name)) return d;
		return NORMAL;
	}
}
