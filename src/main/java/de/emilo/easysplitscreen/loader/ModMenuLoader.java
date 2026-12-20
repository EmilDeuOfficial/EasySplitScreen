package de.emilo.easysplitscreen.loader;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod Menu entrypoint of the merged jar. Only loaded when Mod Menu is installed. */
public final class ModMenuLoader implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		String generation = Generations.active();
		try {
			Class<?> type = Class.forName(Generations.className(generation, "client.ModMenuEntry"));
			return ((ModMenuApi) type.getDeclaredConstructor().newInstance()).getModConfigScreenFactory();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Cannot open the EasySplitScreen settings of generation " + generation, e);
		}
	}
}
