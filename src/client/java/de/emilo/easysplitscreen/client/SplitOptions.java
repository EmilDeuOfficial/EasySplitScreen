package de.emilo.easysplitscreen.client;

import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/** Options both clients need while the screen is split: no pause and no throttling without focus. */
final class SplitOptions {
	private static Runnable restore;

	private SplitOptions() {
	}

	static void apply(Minecraft minecraft) {
		Options options = minecraft.options;

		if (restore == null) {
			boolean pause = options.pauseOnLostFocus;
			InactivityFpsLimit inactivity = options.inactivityFpsLimit().get();
			int limit = options.framerateLimit().get();
			boolean vsync = options.enableVsync().get();
			restore = () -> {
				options.pauseOnLostFocus = pause;
				options.inactivityFpsLimit().set(inactivity);
				options.framerateLimit().set(limit);
				options.enableVsync().set(vsync);
			};
		}

		options.pauseOnLostFocus = false;
		options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		options.framerateLimit().set(Settings.get().fpsLimit());
		options.enableVsync().set(false);
	}

	static void restore() {
		if (restore != null) {
			restore.run();
			restore = null;
		}
	}
}
