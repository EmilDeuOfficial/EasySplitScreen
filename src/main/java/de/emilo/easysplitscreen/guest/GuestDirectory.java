package de.emilo.easysplitscreen.guest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Creates the guest's own game directory below the host's game directory. */
public final class GuestDirectory {
	/** Only these are copied. A game directory can also hold launcher account files. */
	private static final List<String> SHARED_ON_FIRST_START = List.of("options.txt", "config", "resourcepacks", "shaderpacks");

	private GuestDirectory() {
	}

	public static Path prepare(Path hostGameDir, String name) throws IOException {
		if (!PlayerNames.isValid(name)) {
			throw new IllegalArgumentException("Invalid player name");
		}

		Path dir = hostGameDir.resolve("easysplitscreen").resolve("guests").resolve(name);

		if (Files.exists(dir)) {
			showCreaturesOnMinimap(dir);
			return dir;
		}

		Files.createDirectories(dir);

		for (String entry : SHARED_ON_FIRST_START) {
			Path source = hostGameDir.resolve(entry);

			if (Files.exists(source)) {
				copy(source, dir.resolve(entry));
			}
		}

		applyDefaults(dir);
		showCreaturesOnMinimap(dir);
		return dir;
	}

	/**
	 * DeuCore hides creatures on its minimap on servers. The guest counts as being on one, but is in
	 * the player's own world.
	 */
	private static void showCreaturesOnMinimap(Path dir) throws IOException {
		Path config = dir.resolve("config").resolve("deucore.json");

		if (Files.exists(config)) {
			String json = Files.readString(config);
			Files.writeString(config, json.replaceAll("(\"radarServers\"\\s*:\\s*)false", "$1true"));
		}
	}

	/** Skips first start screens, keeps the guest quieter than the host and starts without shaders. */
	private static void applyDefaults(Path dir) throws IOException {
		setValues(dir.resolve("options.txt"), ':', Map.of(
				"onboardAccessibility", "false",
				"skipMultiplayerWarning", "true",
				"joinedFirstServer", "true",
				"tutorialStep", "none",
				"pauseOnLostFocus", "false",
				"fullscreen", "false",
				"soundCategory_master", "0.5",
				"soundCategory_music", "0.0"));
		setShaders(dir, null);
	}

	/** Turns the guest's shaders off, or on with the given pack. */
	public static void setShaders(Path guestDir, String pack) throws IOException {
		Path config = guestDir.resolve("config").resolve("iris.properties");
		Files.createDirectories(config.getParent());
		setValues(config, '=', pack == null
				? Map.of("enableShaders", "false")
				: Map.of("enableShaders", "true", "shaderPack", pack));
	}

	/** Replaces or appends {@code key<separator>value} lines and keeps all others. */
	private static void setValues(Path file, char separator, Map<String, String> values) throws IOException {
		List<String> lines = new ArrayList<>(Files.exists(file) ? Files.readAllLines(file) : List.of());
		Map<String, String> missing = new TreeMap<>(values);

		lines.replaceAll(line -> {
			int split = line.indexOf(separator);
			String value = split < 0 ? null : missing.remove(line.substring(0, split));
			return value == null ? line : line.substring(0, split + 1) + value;
		});
		missing.forEach((key, value) -> lines.add(key + separator + value));
		Files.write(file, lines);
	}

	private static void copy(Path source, Path target) throws IOException {
		try (Stream<Path> paths = Files.walk(source)) {
			for (Path path : (Iterable<Path>) paths::iterator) {
				Path destination = target.resolve(source.relativize(path).toString());

				if (Files.isDirectory(path)) {
					Files.createDirectories(destination);
				} else {
					Files.copy(path, destination);
				}
			}
		}
	}
}
