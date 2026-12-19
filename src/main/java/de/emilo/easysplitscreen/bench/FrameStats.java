package de.emilo.easysplitscreen.bench;

import java.util.Arrays;

/** Frame rate figures from frame durations. The 1% low is the rate of the slowest 1% of frames. */
public record FrameStats(int frames, double averageFps, double onePercentLowFps) {
	public static FrameStats of(long[] nanos, int count) {
		if (count == 0) {
			return new FrameStats(0, 0, 0);
		}

		long[] sorted = Arrays.copyOf(nanos, count);
		Arrays.sort(sorted);
		int slowest = Math.max(1, count / 100);
		long total = Arrays.stream(sorted).sum();
		long slow = Arrays.stream(sorted, count - slowest, count).sum();

		return new FrameStats(count, count * 1e9 / total, slowest * 1e9 / slow);
	}
}
