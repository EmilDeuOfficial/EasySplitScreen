package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.bench.FrameStats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import org.slf4j.LoggerFactory;

/** Records frame durations for a short time span. Only used by the development test run. */
final class FrameBench {
	private static final long[] NANOS = new long[200_000];

	private static int count;
	private static long last;
	private static long end;
	private static long startMillis;
	private static Path output;

	private FrameBench() {
	}

	static void register() {
		LevelRenderEvents.END_MAIN.register(context -> frame());
	}

	static void measure(Path file, int seconds) {
		output = file;
		count = 0;
		last = 0;
		startMillis = System.currentTimeMillis();
		end = System.nanoTime() + seconds * 1_000_000_000L;
	}

	static boolean isRunning() {
		return output != null;
	}

	private static void frame() {
		if (output == null) {
			return;
		}

		long now = System.nanoTime();

		if (last != 0 && count < NANOS.length) {
			NANOS[count++] = now - last;
		}

		last = now;

		if (now >= end) {
			write();
		}
	}

	private static void write() {
		FrameStats stats = FrameStats.of(NANOS, count);
		Runtime runtime = Runtime.getRuntime();
		String json = String.format(Locale.ROOT,
				"{\"start\":%d,\"end\":%d,\"pid\":%d,\"frames\":%d,\"avgFps\":%.1f,\"low1Fps\":%.1f,\"heapUsedMb\":%d}",
				startMillis, System.currentTimeMillis(), ProcessHandle.current().pid(), stats.frames(), stats.averageFps(),
				stats.onePercentLowFps(), (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024));

		try {
			Files.createDirectories(output.getParent());
			Files.writeString(output, json);
		} catch (IOException e) {
			LoggerFactory.getLogger("easysplitscreen").error("Could not write benchmark", e);
		}

		output = null;
	}
}
