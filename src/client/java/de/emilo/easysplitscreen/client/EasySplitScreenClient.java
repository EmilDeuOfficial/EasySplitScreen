package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.GuestAccess;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

public class EasySplitScreenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		boolean development = FabricLoader.getInstance().isDevelopmentEnvironment();

		if (GuestAccess.ownTicket() != null) {
			GuestClient.init();

			if (development) {
				DevTest.initGuest();
			}

			return;
		}

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (!(screen instanceof PauseScreen pause) || !pause.showsPauseMenu() || minecraft.getSingleplayerServer() == null) {
				return;
			}

			String key = HostSession.isActive() ? "easysplitscreen.button.stop" : "easysplitscreen.button.start";
			Screens.getWidgets(screen).add(Button.builder(Component.translatable(key), button -> {
				minecraft.gui.setScreen(null);

				if (HostSession.isActive()) {
					HostSession.stop(minecraft);
				} else {
					HostSession.start(minecraft, Map.of(), null);
				}
			}).bounds(8, 8, 120, 20).build());
		});

		// Leaving the world or closing the game ends the session; the guest then quits by itself.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> minecraft.execute(() -> HostSession.stop(minecraft)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(HostSession::stop);

		String devTest = System.getProperty("easysplitscreen.devTest");

		if (development && devTest != null) {
			DevTest.initHost(devTest);
		}
	}
}
