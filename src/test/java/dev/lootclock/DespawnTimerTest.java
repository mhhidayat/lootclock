package dev.lootclock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DespawnTimerTest {
	@Test
	void formatsMinutesAndSecondsRoundingUp() {
		assertEquals("5:00", DespawnTimer.format(6000));
		assertEquals("5:00", DespawnTimer.format(5981));
		assertEquals("4:59", DespawnTimer.format(5980));
		assertEquals("1:05", DespawnTimer.format(1300));
		assertEquals("0:01", DespawnTimer.format(1));
		assertEquals("10:00", DespawnTimer.format(DespawnTimer.remainingTicks(-6000)));
	}

	@Test
	void permanentAndExpiredItemsHaveNoTimer() {
		assertTrue(DespawnTimer.isCounting(0));
		assertTrue(DespawnTimer.isCounting(5999));
		assertFalse(DespawnTimer.isCounting(6000));
		assertFalse(DespawnTimer.isCounting(DespawnTimer.INFINITE_AGE));
	}

	@Test
	void colorFollowsThresholds() {
		assertEquals(0xFFFFFF, DespawnTimer.color(1201, 60, 15));
		assertEquals(0xFFAA00, DespawnTimer.color(1200, 60, 15));
		assertEquals(0xFF5555, DespawnTimer.color(300, 60, 15));
	}

	@Test
	void blinksTwicePerSecondOnlyNearTheEnd() {
		assertFalse(DespawnTimer.isBlinkedOff(306, 15));
		assertFalse(DespawnTimer.isBlinkedOff(100, 0));

		int changes = 0;
		for (int t = 100; t > 80; t--) {
			if (DespawnTimer.isBlinkedOff(t, 15) != DespawnTimer.isBlinkedOff(t - 1, 15)) changes++;
		}
		assertEquals(4, changes);
	}
}
