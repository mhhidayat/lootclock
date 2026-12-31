package dev.lootclock;

/** Pure timer maths, kept free of Minecraft classes so it can be unit tested. */
public final class DespawnTimer {
	public static final int TICKS_PER_SECOND = 20;
	/** Vanilla removes an item entity once its age reaches this many ticks (5 minutes). */
	public static final int LIFETIME = 6000;
	/** Vanilla marks items that never despawn with this age. */
	public static final int INFINITE_AGE = -32768;

	private static final int BLINK_PHASE_TICKS = 5; // 2 blinks per second

	private static final int WHITE = 0xFFFFFF;
	private static final int GOLD = 0xFFAA00;
	private static final int RED = 0xFF5555;

	private DespawnTimer() {
	}

	/** Whether there is a countdown to show: not a permanent item, and not past its expected end. */
	public static boolean isCounting(int age) {
		return age != INFINITE_AGE && age < LIFETIME;
	}

	public static int remainingTicks(int age) {
		return LIFETIME - age;
	}

	/** Formats as m:ss, rounding up so 0:00 never shows on an item that still exists. */
	public static String format(int remainingTicks) {
		int seconds = Math.ceilDiv(remainingTicks, TICKS_PER_SECOND);
		int rest = seconds % 60;
		return seconds / 60 + (rest < 10 ? ":0" : ":") + rest;
	}

	public static int color(int remainingTicks, int warnSeconds, int blinkSeconds) {
		if (remainingTicks <= blinkSeconds * TICKS_PER_SECOND) return RED;
		if (remainingTicks <= warnSeconds * TICKS_PER_SECOND) return GOLD;
		return WHITE;
	}

	/** Whether the item model should be hidden this tick to make it blink. */
	public static boolean isBlinkedOff(int remainingTicks, int blinkSeconds) {
		return remainingTicks <= blinkSeconds * TICKS_PER_SECOND
				&& remainingTicks / BLINK_PHASE_TICKS % 2 == 1;
	}
}
