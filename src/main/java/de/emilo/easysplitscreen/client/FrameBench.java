package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.bench.FrameStats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?} else if >=1.21.11 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
*///?} else if >=1.21.9 {
/*import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
*///?}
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
		//? if >=26.1 {
		LevelRenderEvents.END_MAIN.register(context -> frame());
		//?} else if >=1.21.11 {
		/*WorldRenderEvents.END_MAIN.register(context -> frame());
		*///?} else if >=1.21.9 {
		/*// Fabric API had no world render events between the two rendering rewrites; the HUD is drawn once per frame too.
		HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("easysplitscreen", "bench"),
				(graphics, delta) -> frame());
		*///?} else {
		/*WorldRenderEvents.END.register(context -> frame());
		*///?}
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
