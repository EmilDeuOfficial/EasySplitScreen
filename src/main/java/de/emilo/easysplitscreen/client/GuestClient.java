package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.join.JoinOrder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.slf4j.LoggerFactory;

/**
 * Behaviour of a client that was started as a guest. It loads with a hidden window and waits for the
 * host's order, then shows itself and joins. It quits when the host closes the pipe.
 */
public final class GuestClient {
	private static final int TICKS_BEFORE_CONNECT = 5;

	private static volatile JoinOrder order;
	/** A controller handed over after the order, not yet applied. */
	private static volatile String latePad;
	private static volatile boolean hostGone;

	private static long hostPid;
	private static boolean loaded;
	private static boolean prepared;
	private static boolean inputSeen;
	private static boolean connecting;
	private static boolean shown;
	private static int ticks;

	private GuestClient() {
	}

	/** True while this is a guest that has not shown its window yet. */
	public static boolean hidden() {
		return GuestAccess.isGuest() && !shown;
	}

	static void init() {
		hostPid = Long.parseLong(System.getenv(GuestLauncher.HOST_PID_ENV));

		Thread reader = new Thread(GuestClient::readHost, "EasySplitScreen host pipe");
		reader.setDaemon(true);
		reader.start();

		// VSync would slow down loading behind a hidden window.
		ClientLifecycleEvents.CLIENT_STARTED.register(SplitOptions::apply);
		ClientTickEvents.END_CLIENT_TICK.register(GuestClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> minecraft.execute(minecraft::stop));
	}

	private static void readHost() {
		try (BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
			for (String line = input.readLine(); line != null; line = input.readLine()) {
				JoinOrder received = JoinOrder.parse(line);

				if (received != null) {
					GuestAccess.setOwnTicket(received.ticket());
					order = received;
				} else if (JoinOrder.parsePad(line) != null) {
					latePad = JoinOrder.parsePad(line);
				}
			}
		} catch (IOException e) {
			LoggerFactory.getLogger("easysplitscreen").warn("Lost the pipe to the host", e);
		}

		hostGone = true;
	}

	private static void tick(Minecraft minecraft) {
		if (hostGone) {
			minecraft.stop();
			return;
		}

		// Once ordered to join, show up at once: loading takes a while and player 2 should see it.
		if (order != null && !shown) {
			shown = true;
			SplitWindow.show(minecraft);
			SplitWindow.place(minecraft, order.area());
		}

		if (shown) {
			WindowLayer.update(minecraft, hostPid);
		}

		if (!inputSeen && prepared && ControlifyBridge.playingWithController()) {
			inputSeen = true;
			LoggerFactory.getLogger("easysplitscreen").info("Controller input arrives in the second window");
		}

		if (!minecraft.isGameLoadFinished() || ScreenAccess.overlay(minecraft) != null) {
			return;
		}

		if (!loaded) {
			loaded = true;
			LoggerFactory.getLogger("easysplitscreen").info("Ready to join after {} ms",
					ManagementFactory.getRuntimeMXBean().getUptime());
		}

		JoinOrder join = order;

		if (join == null) {
			return;
		}

		if (!prepared) {
			prepared = true;
			Settings.override(Settings.get().withFpsLimit(join.fpsLimit()));
			SplitOptions.apply(minecraft);
			ControlifyBridge.useInGuest(join.pad());
		} else if (latePad != null) {
			ControlifyBridge.useInGuest(latePad);
			latePad = null;
		} else if (!connecting && minecraft.level == null) {
			// Any screen will do: other mods replace the title screen or put their own in front.
			if (++ticks >= TICKS_BEFORE_CONNECT) {
				connecting = true;
				connect(minecraft, join.port(), join.world());
			}
		} else if (connecting && ScreenAccess.current(minecraft) instanceof DisconnectedScreen) {
			minecraft.stop();
		}
	}

	private static void connect(Minecraft minecraft, int port, String world) {
		String address = "127.0.0.1:" + port;
		ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
				new ServerData("EasySplitScreen", world, ServerData.Type.LAN), false, null);
	}
}
