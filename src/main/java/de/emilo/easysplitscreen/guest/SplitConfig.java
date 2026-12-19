package de.emilo.easysplitscreen.guest;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The mod's own settings, stored in {@code config/easysplitscreen.properties}.
 *
 * @param guestMemoryMb memory of the second client, 0 picks it from the free memory
 * @param fpsLimit frame rate limit of both clients while the screen is split
 */
public record SplitConfig(SplitLayout layout, String guestName, int guestMemoryMb, int fpsLimit) {
	public static final SplitConfig DEFAULT = new SplitConfig(SplitLayout.STACKED, "Player2", 0, 60);

	/** Minecraft treats this limit as unlimited. */
	public static final int UNLIMITED_FPS = 260;

	public static SplitConfig load(Path file) throws IOException {
		if (!Files.exists(file)) {
			return DEFAULT;
		}

		Properties properties = new Properties();

		try (Reader reader = Files.newBufferedReader(file)) {
			properties.load(reader);
		}

		String name = properties.getProperty("guestName");
		int memory = number(properties, "guestMemoryMb", DEFAULT.guestMemoryMb);
		int fps = number(properties, "fpsLimit", DEFAULT.fpsLimit);

		return new SplitConfig(layout(properties.getProperty("layout")),
				PlayerNames.isValid(name) ? name : DEFAULT.guestName,
				memory == 0 || (memory >= 1024 && memory <= 16384) ? memory : DEFAULT.guestMemoryMb,
				fps >= 30 && fps <= UNLIMITED_FPS ? fps : DEFAULT.fpsLimit);
	}

	public void save(Path file) throws IOException {
		Properties properties = new Properties();
		properties.setProperty("layout", layout.name());
		properties.setProperty("guestName", guestName);
		properties.setProperty("guestMemoryMb", Integer.toString(guestMemoryMb));
		properties.setProperty("fpsLimit", Integer.toString(fpsLimit));
		Files.createDirectories(file.toAbsolutePath().getParent());

		try (Writer writer = Files.newBufferedWriter(file)) {
			properties.store(writer, "EasySplitScreen");
		}
	}

	private static SplitLayout layout(String value) {
		for (SplitLayout layout : SplitLayout.values()) {
			if (layout.name().equalsIgnoreCase(value)) {
				return layout;
			}
		}

		return DEFAULT.layout;
	}

	private static int number(Properties properties, String key, int fallback) {
		try {
			return Integer.parseInt(properties.getProperty(key, "").trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
