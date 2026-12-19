package de.emilo.easysplitscreen.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FrameStatsTest {
	@Test
	void averageAndOnePercentLow() {
		long[] frames = new long[200];

		for (int i = 0; i < 198; i++) {
			frames[i] = 10_000_000L;
		}

		frames[198] = 50_000_000L;
		frames[199] = 50_000_000L;

		FrameStats stats = FrameStats.of(frames, frames.length);

		assertEquals(200 / 2.08, stats.averageFps(), 0.001);
		assertEquals(20.0, stats.onePercentLowFps(), 0.001);
		assertEquals(200, stats.frames());
	}
}
