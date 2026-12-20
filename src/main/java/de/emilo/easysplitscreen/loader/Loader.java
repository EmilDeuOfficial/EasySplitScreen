package de.emilo.easysplitscreen.loader;

import net.fabricmc.api.ClientModInitializer;

/** Entrypoint of the merged jar: starts the code generation that matches the running game. */
public final class Loader implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		String generation = Generations.active();
		try {
			Class<?> type = Class.forName(Generations.className(generation, "client.EasySplitScreenClient"));
			((ClientModInitializer) type.getDeclaredConstructor().newInstance()).onInitializeClient();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Cannot start EasySplitScreen generation " + generation, e);
		}
	}
}
