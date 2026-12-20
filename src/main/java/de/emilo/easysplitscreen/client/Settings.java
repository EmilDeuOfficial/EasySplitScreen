package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.SplitConfig;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

/** The settings of this client, loaded once and saved on every change. */
final class Settings {
	private static SplitConfig current;

	private Settings() {
	}

	static SplitConfig get() {
		if (current == null) {
			try {
				current = SplitConfig.load(file());
			} catch (IOException e) {
				LoggerFactory.getLogger("easysplitscreen").warn("Could not read the settings", e);
				current = SplitConfig.DEFAULT;
			}
		}

		return current;
	}

	/** Reads the file again on the next access. */
	static void reload() {
		current = null;
	}

	/** Uses the given settings in this process without writing them to disk. */
	static void override(SplitConfig config) {
		current = config;
	}

	static void set(SplitConfig config) {
		current = config;

		try {
			config.save(file());
		} catch (IOException e) {
			LoggerFactory.getLogger("easysplitscreen").warn("Could not save the settings", e);
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("easysplitscreen.properties");
	}
}
