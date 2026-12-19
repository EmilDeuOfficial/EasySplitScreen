package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.GuestDirectory;
import de.emilo.easysplitscreen.guest.PlayerNames;
import de.emilo.easysplitscreen.guest.ScreenArea;
import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.guest.SplitLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.HttpUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The host side of one split screen session. Used from the render thread only. */
final class HostSession {
	private static final Logger LOGGER = LoggerFactory.getLogger("easysplitscreen");

	private static boolean starting;
	private static Process guest;
	private static String guestName;

	private HostSession() {
	}

	static boolean isActive() {
		return starting || guest != null;
	}

	static void start(Minecraft minecraft, Map<String, String> extraEnv, String shaderPack) {
		IntegratedServer server = minecraft.getSingleplayerServer();

		// Only the player's own world, never a remote server.
		if (server == null || isActive()) {
			return;
		}

		SplitConfig config = Settings.get();
		String name = config.guestName();

		if (!PlayerNames.isValid(name) || name.equalsIgnoreCase(minecraft.getUser().getName())
				|| PlayerNames.isTaken(name, java.util.List.of(server.getPlayerNames()))) {
			message(minecraft, "easysplitscreen.error.name");
			return;
		}

		starting = true;
		verifyAccount(minecraft).whenCompleteAsync((ok, error) -> {
			starting = false;

			if (error != null) {
				LOGGER.warn("Account check failed: {}", error.getClass().getSimpleName());
				message(minecraft, "easysplitscreen.error.account");
			} else if (minecraft.getSingleplayerServer() == server) {
				launch(minecraft, server, config, extraEnv, shaderPack);
			}
		}, minecraft);
	}

	/** Guests are only allowed when the host is signed in with a valid account. */
	private static CompletableFuture<Void> verifyAccount(Minecraft minecraft) {
		if (FabricLoader.getInstance().isDevelopmentEnvironment() && Boolean.getBoolean("easysplitscreen.devSkipAccountCheck")) {
			return CompletableFuture.completedFuture(null);
		}

		byte[] serverId = new byte[20];
		new SecureRandom().nextBytes(serverId);

		return CompletableFuture.runAsync(() -> {
			try {
				minecraft.services().sessionService().joinServer(minecraft.getUser().getProfileId(),
						minecraft.getUser().getAccessToken(), HexFormat.of().formatHex(serverId));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static void launch(Minecraft minecraft, IntegratedServer server, SplitConfig config,
			Map<String, String> extraEnv, String shaderPack) {
		String name = config.guestName();
		SplitLayout layout = config.layout();

		try {
			int port = openServer(server);
			Path guestDir = GuestDirectory.prepare(FabricLoader.getInstance().getGameDir(), name);

			if (shaderPack != null) {
				GuestDirectory.setShaders(guestDir, shaderPack);
			}

			ScreenArea screen = SplitWindow.screen(minecraft);
			SplitOptions.apply(minecraft);
			SplitWindow.place(minecraft, layout.host(screen));

			GuestAccess.setGuestName(name);
			String ticket = GuestAccess.TICKETS.issue(name);
			int memory = config.guestMemoryMb() == 0 ? GuestLauncher.memoryMb() : config.guestMemoryMb();
			Map<String, String> env = new HashMap<>(extraEnv);
			env.put(GuestLauncher.FPS_ENV, Integer.toString(config.fpsLimit()));
			Process process = GuestLauncher.start(minecraft, name, guestDir, ticket, port, memory, layout.guest(screen), env);
			guest = process;
			guestName = name;
			process.onExit().thenAccept(exited -> minecraft.execute(() -> onGuestExit(minecraft, exited)));
			LOGGER.info("Started guest {} (pid {}) on port {}", name, process.pid(), port);
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Could not start the guest", e);
			end(minecraft);
			message(minecraft, "easysplitscreen.error.start");
		}
	}

	private static int openServer(IntegratedServer server) throws IOException {
		if (server.isPublished()) {
			return server.getPort();
		}

		int port = HttpUtil.getAvailablePort();
		GuestAccess.setLoopbackOnly(true);

		try {
			if (!server.publishServer(MinecraftServer.MultiplayerScope.LAN, port)) {
				throw new IOException("Could not open the world for the guest");
			}
		} finally {
			GuestAccess.setLoopbackOnly(false);
		}

		return port;
	}

	/** Disconnects the guest, which then quits on its own. */
	static void stop(Minecraft minecraft) {
		Process process = guest;
		IntegratedServer server = minecraft.getSingleplayerServer();

		if (process == null) {
			return;
		}

		if (server != null) {
			String name = guestName;
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayerByName(name);

				if (player != null) {
					player.connection.disconnect(Component.translatable("easysplitscreen.guest.left"));
				}
			});
		}

		process.onExit().orTimeout(20, TimeUnit.SECONDS).exceptionally(timeout -> {
			process.destroyForcibly();
			return process;
		});
		end(minecraft);
	}

	/** Forgets the session and gives the host the whole window back. */
	private static void end(Minecraft minecraft) {
		if (guestName != null) {
			GuestAccess.TICKETS.revoke(guestName);
		}

		guest = null;
		guestName = null;
		GuestAccess.setGuestName(null);
		SplitOptions.restore();
		SplitWindow.restore(minecraft);
	}

	private static void onGuestExit(Minecraft minecraft, Process exited) {
		if (exited != guest) {
			return;
		}

		LOGGER.info("Guest ended with exit code {}", exited.exitValue());
		end(minecraft);
		message(minecraft, exited.exitValue() == 0 ? "easysplitscreen.guest.left" : "easysplitscreen.guest.crashed");
	}

	private static void message(Minecraft minecraft, String key) {
		SystemToast.addOrUpdate(minecraft.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
				Component.literal("EasySplitScreen"), Component.translatable(key));
	}
}
