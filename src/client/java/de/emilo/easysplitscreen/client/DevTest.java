package de.emilo.easysplitscreen.client;

import com.terraformersmc.modmenu.ModMenu;
import java.nio.file.Path;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Scripted test run of the development client ({@code -Deasysplitscreen.devTest=<run name>}):
 * open a fixed world, measure the host alone, start a guest, measure both, then quit.
 */
final class DevTest {
	private static final String WORLD = "easysplitscreen-test";
	private static final String BENCH_ENV = "EASYSPLIT_BENCH";
	private static final int SETTLE_TICKS = 20 * 45;
	private static final int SECONDS = 30;

	private static int ticks;
	private static int step;

	private DevTest() {
	}

	static void initHost(String run) {
		FrameBench.register();
		Path results = FabricLoader.getInstance().getGameDir().resolve("bench").resolve(run).toAbsolutePath();
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> tickHost(minecraft, results));
	}

	static void initGuest() {
		String file = System.getenv(BENCH_ENV);

		if (file == null) {
			return;
		}

		FrameBench.register();
		int[] joined = {0};
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level == null) {
				return;
			}

			joined[0]++;

			if (joined[0] == SETTLE_TICKS) {
				minecraft.options.renderDistance().set(12);
				FrameBench.measure(Path.of(file), SECONDS);
			} else if (joined[0] == SETTLE_TICKS + 20 * (SECONDS + 3)) {
				Screenshot.grab(minecraft, false);
			}
		});
	}

	private static void tickHost(Minecraft minecraft, Path results) {
		ticks++;

		switch (step) {
			case 0 -> {
				if (minecraft.isGameLoadFinished() && minecraft.gui.overlay() == null && minecraft.gui.screen() instanceof TitleScreen) {
					openWorld(minecraft);
					next();
				}
			}
			case 1 -> {
				if (minecraft.level != null && minecraft.player != null && ticks > 100) {
					prepareScene(minecraft);
					minecraft.options.renderDistance().set(12);
					// Same window size as later with a guest, so the runs compare.
					SplitOptions.apply(minecraft);
					SplitWindow.place(minecraft, Settings.get().layout().host(SplitWindow.screen(minecraft)));
					next();
				}
			}
			case 2 -> {
				if (ticks > SETTLE_TICKS) {
					FrameBench.measure(results.resolve("host-alone.json"), SECONDS);
					next();
				}
			}
			case 3 -> {
				if (!FrameBench.isRunning()) {
					HostSession.start(minecraft, Map.of(BENCH_ENV, results.resolve("guest.json").toString()),
							System.getProperty("easysplitscreen.devShader"));
					next();
				}
			}
			case 4 -> {
				IntegratedServer server = minecraft.getSingleplayerServer();

				if (server.getPlayerCount() == 2) {
					// The guest may spawn elsewhere; put both on the same spot.
					prepareScene(minecraft);
					next();
				} else if (ticks > 20 * 180) {
					quit(minecraft);
				}
			}
			case 5 -> {
				if (ticks > SETTLE_TICKS) {
					FrameBench.measure(results.resolve("host-with-guest.json"), SECONDS);
					next();
				}
			}
			case 6 -> {
				if (!FrameBench.isRunning() && ticks > 20 * (SECONDS + 3)) {
					Screenshot.grab(minecraft, false);
					next();
				}
			}
			case 7 -> {
				if (ticks > 20 * 5) {
					// Ask Mod Menu for the screen, the same way its mod list does.
					Screen settings = ModMenu.getConfigScreen("easysplitscreen", null);
					LoggerFactory.getLogger("easysplitscreen").info("Mod Menu config screen: {}", settings);
					minecraft.gui.setScreen(settings);
					next();
				}
			}
			case 8 -> {
				if (ticks == 40) {
					Screenshot.grab(minecraft, false);
				} else if (ticks > 80) {
					minecraft.gui.setScreen(new PauseScreen(true));
					next();
				}
			}
			case 9 -> {
				if (ticks == 40) {
					Screenshot.grab(minecraft, false);
				} else if (ticks > 80) {
					minecraft.gui.setScreen(null);
					HostSession.stop(minecraft);
					next();
				}
			}
			case 10 -> {
				if (ticks > 20 * 25) {
					quit(minecraft);
				}
			}
			default -> {
			}
		}
	}

	private static void next() {
		step++;
		ticks = 0;
	}

	private static void quit(Minecraft minecraft) {
		step = -1;
		minecraft.stop();
	}

	private static void openWorld(Minecraft minecraft) {
		if (minecraft.getLevelSource().levelExists(WORLD)) {
			minecraft.createWorldOpenFlows().openWorld(WORLD, () -> {
			});
		} else {
			LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true,
					WorldDataConfiguration.DEFAULT);
			minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(8675309L, true, false),
					WorldPresets::createNormalWorldDimensions, new SelectWorldScreen(new TitleScreen()));
		}
	}

	private static void prepareScene(Minecraft minecraft) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		server.execute(() -> {
			for (String command : new String[] {"time set noon", "gamerule advance_time false", "gamerule advance_weather false",
					"weather clear", "gamemode spectator @a", "tp @a 0.5 130 0.5 -45 25"}) {
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
			}
		});
	}
}
