package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.client.commands.SplitCommand;
import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.SplitConfig;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

public class EasySplitScreenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		boolean development = FabricLoader.getInstance().isDevelopmentEnvironment();

		// Host and guest both send and receive these.
		DeuCoreWings.init();

		if (GuestAccess.isGuest()) {
			GuestClient.init();

			if (development) {
				DevTest.initGuest();
			}

			return;
		}

		Lobby.init();
		DeuCoreRelay.init();

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (!(screen instanceof PauseScreen pause) || !pause.showsPauseMenu() || minecraft.getSingleplayerServer() == null) {
				return;
			}

			String key = HostSession.isActive() ? "easysplitscreen.button.stop" : "easysplitscreen.button.start";
			widgets(screen).add(Button.builder(Component.translatable(key), button -> {
				if (HostSession.isActive()) {
					ScreenAccess.set(minecraft, null);
					HostSession.stop(minecraft);
				} else {
					ScreenAccess.set(minecraft, new JoinScreen(null));
				}
			}).bounds(8, 8, 120, 20).build());
		});

		// Leaving the world or closing the game ends the session; the guest then quits by itself.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> minecraft.execute(() -> HostSession.stop(minecraft)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(HostSession::stop);

		registerCommand();

		String devTest = System.getProperty("easysplitscreen.devTest");

		if (development && devTest != null) {
			DevTest.initHost(devTest);
		}
	}

	private static void registerCommand() {
		SplitCommand.register(
				() -> {
					Minecraft minecraft = Minecraft.getInstance();

					if (minecraft.getSingleplayerServer() == null || HostSession.isActive()) {
						return false;
					}

					// The chat closes after the command; open the picker once it has.
					ScreenAccess.later(minecraft, () -> ScreenAccess.set(minecraft, new JoinScreen(null)));
					return true;
				},
				() -> {
					if (!HostSession.isActive()) {
						return false;
					}

					HostSession.stop(Minecraft.getInstance());
					return true;
				},
				() -> {
					SplitConfig config = Settings.get();
					String layout = "easysplitscreen.settings.layout." + config.layout().name().toLowerCase(Locale.ROOT);
					return List.of(
							Component.translatable(HostSession.isActive()
									? "easysplitscreen.command.status.running" : "easysplitscreen.command.status.stopped"),
							Component.translatable("easysplitscreen.command.status.settings",
									config.guestName(), Component.translatable(layout), config.fpsLimit()));
				},
				Settings::reload);
	}

	private static java.util.List<net.minecraft.client.gui.components.AbstractWidget> widgets(net.minecraft.client.gui.screens.Screen screen) {
		//? if >=26.1 {
		return Screens.getWidgets(screen);
		//?} else {
		/*return Screens.getButtons(screen);
		*///?}
	}
}
