package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.ScreenArea;
import de.emilo.easysplitscreen.guest.SplitConfig;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Behaviour of a client that was started as a guest: join the host and quit with it. */
final class GuestClient {
	private static boolean connecting;

	private GuestClient() {
	}

	static void init() {
		int port = Integer.parseInt(System.getenv(GuestLauncher.PORT_ENV));
		int[] area = Arrays.stream(System.getenv(GuestLauncher.AREA_ENV).split(",")).mapToInt(Integer::parseInt).toArray();
		long hostPid = Long.parseLong(System.getenv(GuestLauncher.HOST_PID_ENV));
		// The host's current setting wins over the copy in the guest directory.
		SplitConfig config = Settings.get();
		Settings.override(new SplitConfig(config.layout(), config.guestName(), config.guestMemoryMb(),
				Integer.parseInt(System.getenv(GuestLauncher.FPS_ENV))));

		ClientLifecycleEvents.CLIENT_STARTED.register(minecraft -> {
			SplitOptions.apply(minecraft);
			SplitWindow.place(minecraft, new ScreenArea(area[0], area[1], area[2], area[3]));
			ProcessHandle.of(hostPid).ifPresentOrElse(
					host -> host.onExit().thenRun(() -> minecraft.execute(minecraft::stop)),
					minecraft::stop);
		});

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (!connecting && minecraft.isGameLoadFinished() && minecraft.gui.overlay() == null
					&& minecraft.gui.screen() instanceof TitleScreen) {
				connecting = true;
				connect(minecraft, port);
			} else if (connecting && minecraft.gui.screen() instanceof DisconnectedScreen) {
				minecraft.stop();
			}
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> minecraft.execute(minecraft::stop));
	}

	private static void connect(Minecraft minecraft, int port) {
		String address = "127.0.0.1:" + port;
		ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
				new ServerData("EasySplitScreen", address, ServerData.Type.LAN), false, null);
	}
}
