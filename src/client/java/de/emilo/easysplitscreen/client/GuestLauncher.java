package de.emilo.easysplitscreen.client;

import com.sun.management.OperatingSystemMXBean;
import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.GuestCommand;
import de.emilo.easysplitscreen.guest.ScreenArea;
import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Starts a second client from the data of the running one. */
final class GuestLauncher {
	static final String PORT_ENV = "EASYSPLIT_PORT";
	static final String HOST_PID_ENV = "EASYSPLIT_HOST_PID";
	static final String AREA_ENV = "EASYSPLIT_AREA";
	static final String FPS_ENV = "EASYSPLIT_FPS";

	private GuestLauncher() {
	}

	static Process start(Minecraft minecraft, String name, Path guestDir, String ticket, int port, int memoryMb,
			ScreenArea area, Map<String, String> extraEnv) throws IOException {
		List<String> jvmArgs = new ArrayList<>(ManagementFactory.getRuntimeMXBean().getInputArguments());
		addRuntimeProperties(jvmArgs);

		// Same mods as the host, without copying them.
		if (jvmArgs.stream().noneMatch(arg -> arg.startsWith("-Dfabric.modsFolder="))) {
			jvmArgs.add("-Dfabric.modsFolder=" + FabricLoader.getInstance().getGameDir().resolve("mods").toAbsolutePath());
		}

		GuestCommand command = new GuestCommand(jvmArgs, absoluteClassPath(),
				Arrays.asList(FabricLoader.getInstance().getLaunchArguments(true)), name, guestDir.toAbsolutePath(),
				memoryMb, List.of(minecraft.getUser().getAccessToken()));

		Path argFile = guestDir.resolve("easysplitscreen-launch.args");
		Files.write(argFile, command.argFileLines());

		String java = ProcessHandle.current().info().command()
				.orElseThrow(() -> new IOException("Cannot locate the Java executable"));
		ProcessBuilder builder = new ProcessBuilder(java, "@" + argFile.toAbsolutePath())
				.directory(guestDir.toFile())
				.redirectErrorStream(true)
				.redirectOutput(guestDir.resolve("easysplitscreen-guest.log").toFile());

		Map<String, String> env = builder.environment();
		env.put(GuestAccess.TICKET_ENV, ticket);
		env.put(PORT_ENV, Integer.toString(port));
		env.put(HOST_PID_ENV, Long.toString(ProcessHandle.current().pid()));
		env.put(AREA_ENV, area.x() + "," + area.y() + "," + area.width() + "," + area.height());
		env.putAll(extraEnv);

		return builder.start();
	}

	/** Properties that a development launcher sets in code instead of on the command line. */
	private static void addRuntimeProperties(List<String> jvmArgs) {
		System.getProperties().stringPropertyNames().stream()
				.filter(key -> key.startsWith("fabric.") || key.startsWith("log4j"))
				.filter(key -> jvmArgs.stream().noneMatch(arg -> arg.startsWith("-D" + key + "=")))
				.sorted()
				.forEach(key -> jvmArgs.add("-D" + key + "=" + System.getProperty(key)));
	}

	/** The guest runs in another directory, so relative entries have to be resolved. */
	private static String absoluteClassPath() {
		return Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
				.map(entry -> new File(entry).getAbsolutePath())
				.collect(Collectors.joining(File.pathSeparator));
	}

	/** A third of the free memory, between 2 and 4 GiB. */
	static int memoryMb() {
		long free = ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getFreeMemorySize() / (1024 * 1024);
		return (int) Math.clamp(free / 3, 2048, 4096);
	}
}
