package de.emilo.easysplitscreen.guest;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Builds the Java argument file for the guest client from the host's launch data.
 * The join ticket is not part of it; it is passed through the environment.
 *
 * @param jvmArgs host JVM options, without classpath and main class
 * @param gameArgs host game options
 * @param secrets values that must never reach the guest, such as the host access token
 */
public record GuestCommand(List<String> jvmArgs, String classPath, List<String> gameArgs, String name, Path gameDir,
		int memoryMb, Collection<String> secrets) {
	public static final String MAIN_CLASS = "net.fabricmc.loader.impl.launch.knot.KnotClient";

	/** Host options that describe the host's identity, window or start target. */
	private static final Set<String> REPLACED = Set.of("--username", "--uuid", "--accessToken", "--gameDir", "--width",
			"--height", "--fullscreen", "--quickPlayPath", "--quickPlaySingleplayer", "--quickPlayMultiplayer",
			"--quickPlayRealms", "--demo", "--xuid", "--clientId", "--userType", "--userProperties",
			"--profileProperties", "--server", "--port", "--offlineDeveloperMode");

	/** Lines for {@code java @file}. */
	public List<String> argFileLines() {
		List<String> args = new ArrayList<>();

		for (String arg : jvmArgs) {
			if (arg.startsWith("-Xmx") || arg.startsWith("-Xms") || arg.startsWith("-agentlib:jdwp")
					|| arg.startsWith("-Xrunjdwp") || containsSecret(arg)) {
				continue;
			}

			args.add(arg);
		}

		args.add("-Xmx" + memoryMb + "M");
		args.add("-cp");
		args.add(classPath);
		args.add(MAIN_CLASS);
		addGameArgs(args);

		return args.stream().map(GuestCommand::quote).toList();
	}

	private void addGameArgs(List<String> args) {
		for (int i = 0; i < gameArgs.size(); i++) {
			String key = gameArgs.get(i);
			boolean hasValue = i + 1 < gameArgs.size() && !gameArgs.get(i + 1).startsWith("--");
			String value = hasValue ? gameArgs.get(++i) : null;

			if (REPLACED.contains(key) || containsSecret(key) || (value != null && containsSecret(value))) {
				continue;
			}

			args.add(key);

			if (value != null) {
				args.add(value);
			}
		}

		args.addAll(List.of(
				"--username", name,
				"--uuid", PlayerNames.offlineId(name).toString(),
				"--accessToken", "0",
				"--gameDir", gameDir.toString()));
	}

	private boolean containsSecret(String arg) {
		return secrets.stream().anyMatch(secret -> secret.length() > 8 && arg.contains(secret));
	}

	static String quote(String arg) {
		return '"' + arg.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
	}
}
