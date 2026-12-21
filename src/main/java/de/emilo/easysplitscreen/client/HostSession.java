package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.GuestDirectory;
import de.emilo.easysplitscreen.guest.PlayerNames;
import de.emilo.easysplitscreen.guest.ScreenArea;
import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.join.JoinOrder;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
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
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The host side: the second client and the split screen session. Used from the render thread only. */
final class HostSession {
	private enum State {
		/** No session. A second client may be waiting in the background. */
		IDLE,
		/** The account is being checked. */
		CHECKING,
		/** The second client has its order and is on the way into the world. */
		JOINING,
		/** Both players are in the world and the screen is split. */
		SPLIT
	}

	private static final Logger LOGGER = LoggerFactory.getLogger("easysplitscreen");
	private static final int JOIN_TIMEOUT_TICKS = 20 * 180;

	private static State state = State.IDLE;
	private static Process guest;
	private static String guestName;
	private static String guestPad;
	private static int ticks;
	private static long joinStarted;

	private HostSession() {
	}

	/** True while a second client runs, also one that only waits in the background. */
	static boolean guestRunning() {
		return guest != null;
	}

	static boolean isActive() {
		return state != State.IDLE;
	}

	static boolean isJoining() {
		return state == State.CHECKING || state == State.JOINING;
	}

	static String guestName() {
		return guestName;
	}

	/** The controller of player 2 while they play, null if they have none. */
	static String guestPad() {
		return guestPad;
	}

	/** Starts the second client hidden in the background, so that joining later is quick. */
	static void prepare(Minecraft minecraft) {
		if (state != State.IDLE || guest != null || minecraft.getSingleplayerServer() == null) {
			return;
		}

		try {
			// The guest window must not take keyboard and mouse away from a player 1 who uses them.
			spawn(minecraft, Settings.get().guestName(),
					Lobby.hostPlaysWithPad() ? Map.of() : Map.of("SDL_WINDOW_ACTIVATE_WHEN_SHOWN", "0"), null);
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Could not prepare the second player", e);
		}
	}

	/**
	 * Lets player 2 into the world.
	 *
	 * @param pad controller for player 2, null if they use none
	 */
	static void join(Minecraft minecraft, String name, String pad, Map<String, String> extraEnv, String shaderPack) {
		IntegratedServer server = minecraft.getSingleplayerServer();

		// Only the player's own world, never a remote server.
		if (server == null || state != State.IDLE) {
			return;
		}

		if (!PlayerNames.isValid(name) || name.equalsIgnoreCase(minecraft.getUser().getName())
				|| PlayerNames.isTaken(name, List.of(server.getPlayerNames()))) {
			message(minecraft, "easysplitscreen.error.name");
			return;
		}

		state = State.CHECKING;
		joinStarted = System.currentTimeMillis();
		verifyAccount(minecraft).whenCompleteAsync((ok, error) -> {
			if (state != State.CHECKING) {
				return;
			}

			if (error != null) {
				state = State.IDLE;
				LOGGER.warn("Account check failed: {}", error.getClass().getSimpleName());
				message(minecraft, "easysplitscreen.error.account");
			} else if (minecraft.getSingleplayerServer() == server) {
				sendOrder(minecraft, server, name, pad, extraEnv, shaderPack);
			} else {
				state = State.IDLE;
			}
		}, minecraft);
	}

	private static void joinServer(Minecraft minecraft, String serverId) throws Exception {
		//? if >=1.21.9 {
		minecraft.services().sessionService().joinServer(minecraft.getUser().getProfileId(),
				minecraft.getUser().getAccessToken(), serverId);
		//?} else {
		/*minecraft.getMinecraftSessionService().joinServer(minecraft.getUser().getProfileId(),
				minecraft.getUser().getAccessToken(), serverId);
		*///?}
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
				joinServer(minecraft, HexFormat.of().formatHex(serverId));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static void sendOrder(Minecraft minecraft, IntegratedServer server, String name, String pad,
			Map<String, String> extraEnv, String shaderPack) {
		SplitConfig config = Settings.get().withGuest(name);
		Settings.set(config);
		// With keyboard and mouse for player 1 all controllers are player 2's, even one this client does not see.
		String orderPad = pad != null ? pad : Lobby.hostPlaysWithPad() ? null : JoinOrder.ANY_PAD;
		LOGGER.info("Order for {}: controller {}, connected {}", name, orderPad, ControlifyBridge.connected());

		try {
			// A waiting client belongs to another name; names have their own game folders.
			if (guest != null && !name.equals(guestName)) {
				discard();
			}

			int port = openServer(server);

			if (guest == null) {
				// Keep the host in control of keyboard and mouse when player 2 has a controller.
				Map<String, String> env = new HashMap<>(extraEnv);

				// Only a player 2 without controller next to a player 1 with one needs keyboard and mouse.
				if (orderPad != null || !Lobby.hostPlaysWithPad()) {
					env.put("SDL_WINDOW_ACTIVATE_WHEN_SHOWN", "0");
				}

				spawn(minecraft, name, env, shaderPack);
			}

			ScreenArea screen = SplitWindow.screen(minecraft);
			SplitOptions.apply(minecraft);
			SplitWindow.place(minecraft, config.layout().host(screen));
			GuestAccess.setGuestName(name);
			JoinOrder order = new JoinOrder(port, GuestAccess.TICKETS.issue(name), config.layout().guest(screen),
					config.fpsLimit(), orderPad,
					JoinOrder.worldLabel(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString()));
			tell(order.line());
			guestPad = orderPad;
			state = State.JOINING;
			ticks = 0;
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Could not start the guest", e);
			discard();
			end(minecraft);
			message(minecraft, "easysplitscreen.error.start");
		}
	}

	private static void tell(String line) throws IOException {
		OutputStream input = guest.getOutputStream();
		input.write((line + "\n").getBytes(StandardCharsets.UTF_8));
		input.flush();
	}

	/** A controller may be switched on after player 2 joined, or be recognised late. */
	private static void handOverController() {
		String free = Lobby.freePad();

		if (guestPad != null || free == null || guest == null) {
			return;
		}

		try {
			tell(JoinOrder.padLine(free));
			guestPad = free;
			LOGGER.info("Controller {} goes to {}", free, guestName);
		} catch (IOException e) {
			LOGGER.warn("Could not hand the controller over", e);
		}
	}

	private static void spawn(Minecraft minecraft, String name, Map<String, String> extraEnv, String shaderPack)
			throws IOException {
		Path guestDir = GuestDirectory.prepare(FabricLoader.getInstance().getGameDir(), name);

		if (shaderPack != null) {
			GuestDirectory.setShaders(guestDir, shaderPack);
		}

		int configured = Settings.get().guestMemoryMb();
		Process process = GuestLauncher.start(minecraft, name, guestDir,
				configured == 0 ? GuestLauncher.memoryMb() : configured, extraEnv);
		guest = process;
		guestName = name;
		process.onExit().thenAcceptAsync(exited -> onGuestExit(minecraft, exited), minecraft);
		LOGGER.info("Started second client for {} (pid {})", name, process.pid());
	}

	static long joiningSeconds() {
		return (System.currentTimeMillis() - joinStarted) / 1000;
	}

	/** Notices when player 2 has arrived. */
	static void tick(Minecraft minecraft) {
		IntegratedServer server = minecraft.getSingleplayerServer();

		if ((state == State.JOINING || state == State.SPLIT) && guest != null) {
			WindowLayer.update(minecraft, guest.pid());
			handOverController();
		}

		if (server == null) {
			return;
		}

		// Player 2 left, for example through their own menu; do not wait for their game to close.
		if (state == State.SPLIT && server.getPlayerList().getPlayerByName(guestName) == null) {
			letGo();
			end(minecraft);
			message(minecraft, "easysplitscreen.guest.left");
		}

		if (state != State.JOINING) {
			return;
		}

		if (server.getPlayerList().getPlayerByName(guestName) != null) {
			state = State.SPLIT;
			LOGGER.info("{} joined after {} ms", guestName, System.currentTimeMillis() - joinStarted);
		} else if (++ticks > JOIN_TIMEOUT_TICKS) {
			discard();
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
			//? if >=26.2 {
			boolean published = server.publishServer(MinecraftServer.MultiplayerScope.LAN, port);
			//?} else {
			/*boolean published = server.publishServer(server.getDefaultGameType(), false, port);
			*///?}

			if (!published) {
				throw new IOException("Could not open the world for the guest");
			}
		} finally {
			GuestAccess.setLoopbackOnly(false);
		}

		return port;
	}

	/** Ends the session and also closes a client that only waits in the background. */
	static void stop(Minecraft minecraft) {
		Process process = guest;
		IntegratedServer server = minecraft.getSingleplayerServer();

		if (process != null && state == State.SPLIT && server != null) {
			// Disconnect the guest, which then quits on its own.
			String name = guestName;
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayerByName(name);

				if (player != null) {
					player.connection.disconnect(Component.translatable("easysplitscreen.guest.left"));
				}
			});
			letGo();
		} else {
			discard();
		}

		if (state != State.IDLE || GuestAccess.guestName() != null) {
			end(minecraft);
		}
	}

	/** Gives the second client time to close on its own and forgets it. */
	private static void letGo() {
		Process process = guest;

		if (process != null) {
			process.onExit().orTimeout(20, TimeUnit.SECONDS).exceptionally(timeout -> {
				process.destroyForcibly();
				return process;
			});
			guest = null;
		}
	}

	private static void discard() {
		if (guest != null) {
			guest.destroy();
			guest = null;
		}
	}

	/** Forgets the session and gives the host the whole screen back. */
	private static void end(Minecraft minecraft) {
		if (guestName != null) {
			GuestAccess.TICKETS.revoke(guestName);
		}

		state = State.IDLE;
		guestPad = null;
		GuestAccess.setGuestName(null);
		SplitOptions.restore();
		SplitWindow.restore(minecraft);
	}

	private static void onGuestExit(Minecraft minecraft, Process exited) {
		if (exited != guest) {
			return;
		}

		LOGGER.info("Second client ended with exit code {}", exited.exitValue());
		guest = null;

		if (state != State.IDLE) {
			end(minecraft);
			message(minecraft, exited.exitValue() == 0 ? "easysplitscreen.guest.left" : "easysplitscreen.guest.crashed");
		}
	}

	static void message(Minecraft minecraft, String key) {
		SystemToast.addOrUpdate(ScreenAccess.toasts(minecraft), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
				Component.literal("EasySplitScreen"), Component.translatable(key));
	}
}
