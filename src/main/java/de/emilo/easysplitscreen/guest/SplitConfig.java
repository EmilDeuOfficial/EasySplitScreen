package de.emilo.easysplitscreen.guest;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * The mod's own settings, stored in {@code config/easysplitscreen.properties}.
 *
 * @param guestName the name used last
 * @param guestMemoryMb memory of the second client, 0 picks it from the free memory
 * @param fpsLimit frame rate limit of both clients while the screen is split
 * @param prepare when to start the second client in the background so that joining is quick
 * @param profiles names offered when joining
 * @param playerOne what player 1 plays with; decides who a controller belongs to
 */
public record SplitConfig(SplitLayout layout, String guestName, int guestMemoryMb, int fpsLimit, Prepare prepare,
		List<String> profiles, PlayerOne playerOne) {
	public enum PlayerOne {
		KEYBOARD, CONTROLLER
	}

	public enum Prepare {
		/** When a controller is free for a second player. */
		AUTO, ALWAYS, OFF
	}

	public static final SplitConfig DEFAULT = new SplitConfig(SplitLayout.STACKED, "Player2", 0, 60, Prepare.AUTO,
			List.of("Player2"), PlayerOne.KEYBOARD);

	/** Minecraft treats this limit as unlimited. */
	public static final int UNLIMITED_FPS = 260;

	private static final int MAX_PROFILES = 8;

	public SplitConfig withLayout(SplitLayout value) {
		return new SplitConfig(value, guestName, guestMemoryMb, fpsLimit, prepare, profiles, playerOne);
	}

	public SplitConfig withMemory(int value) {
		return new SplitConfig(layout, guestName, value, fpsLimit, prepare, profiles, playerOne);
	}

	public SplitConfig withFpsLimit(int value) {
		return new SplitConfig(layout, guestName, guestMemoryMb, value, prepare, profiles, playerOne);
	}

	public SplitConfig withPrepare(Prepare value) {
		return new SplitConfig(layout, guestName, guestMemoryMb, fpsLimit, value, profiles, playerOne);
	}

	public SplitConfig withPlayerOne(PlayerOne value) {
		return new SplitConfig(layout, guestName, guestMemoryMb, fpsLimit, prepare, profiles, value);
	}

	/** Remembers the name and moves it to the front of the list. */
	public SplitConfig withGuest(String name) {
		List<String> names = new ArrayList<>(profiles);
		names.removeIf(name::equalsIgnoreCase);
		names.addFirst(name);
		return new SplitConfig(layout, name, guestMemoryMb, fpsLimit, prepare,
				List.copyOf(names.subList(0, Math.min(names.size(), MAX_PROFILES))), playerOne);
	}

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
		List<String> names = Arrays.stream(properties.getProperty("profiles", "").split(","))
				.filter(PlayerNames::isValid).limit(MAX_PROFILES).toList();

		SplitConfig config = new SplitConfig(option(SplitLayout.values(), properties.getProperty("layout"), DEFAULT.layout),
				PlayerNames.isValid(name) ? name : DEFAULT.guestName,
				memory == 0 || (memory >= 1024 && memory <= 16384) ? memory : DEFAULT.guestMemoryMb,
				fps >= 30 && fps <= UNLIMITED_FPS ? fps : DEFAULT.fpsLimit,
				option(Prepare.values(), properties.getProperty("prepare"), DEFAULT.prepare),
				names, option(PlayerOne.values(), properties.getProperty("playerOne"), DEFAULT.playerOne));

		return names.isEmpty() ? config.withGuest(config.guestName) : config;
	}

	public void save(Path file) throws IOException {
		Properties properties = new Properties();
		properties.setProperty("layout", layout.name());
		properties.setProperty("guestName", guestName);
		properties.setProperty("guestMemoryMb", Integer.toString(guestMemoryMb));
		properties.setProperty("fpsLimit", Integer.toString(fpsLimit));
		properties.setProperty("prepare", prepare.name());
		properties.setProperty("profiles", String.join(",", profiles));
		properties.setProperty("playerOne", playerOne.name());
		Files.createDirectories(file.toAbsolutePath().getParent());

		try (Writer writer = Files.newBufferedWriter(file)) {
			properties.store(writer, "EasySplitScreen");
		}
	}

	private static <E extends Enum<E>> E option(E[] values, String value, E fallback) {
		for (E candidate : values) {
			if (candidate.name().equalsIgnoreCase(value)) {
				return candidate;
			}
		}

		return fallback;
	}

	private static int number(Properties properties, String key, int fallback) {
		try {
			return Integer.parseInt(properties.getProperty(key, "").trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
