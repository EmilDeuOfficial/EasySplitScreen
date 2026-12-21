package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.SplitConfig;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//? if >=26.3 {
import org.lwjgl.sdl.SDLGamepad;
//?}
import org.slf4j.LoggerFactory;

/**
 * Scripted test run of the development client ({@code -Deasysplitscreen.devTest=<run name>}): open a
 * fixed world, let a second virtual controller join through the lobby, measure both, then quit.
 * {@code -Deasysplitscreen.devPrepare=OFF|ALWAYS} picks a cold or a prepared start.
 */
final class DevTest {
	private static final String WORLD = "easysplitscreen-test";
	private static final String BENCH_ENV = "EASYSPLIT_BENCH";
	private static final int SETTLE_TICKS = 20 * 30;
	private static final int SECONDS = 20;
	/** Use the real controllers of this computer and join as the pause menu does, without virtual ones. */
	private static final boolean REAL_PADS = Boolean.getBoolean("easysplitscreen.devRealPads");

	/** How often player 2 leaves and comes back during one run. */
	private static final int ROUNDS = Integer.getInteger("easysplitscreen.devRounds", 1);

	private static int ticks;
	private static int step;
	private static int rounds;
//? if >=26.3 {
	private static DevPad host;
	private static DevPad guest;
//?}

	private DevTest() {
	}

	static void initHost(String run) {
		FrameBench.register();
		Settings.override(Settings.get().withPrepare(SplitConfig.Prepare.valueOf(
				System.getProperty("easysplitscreen.devPrepare", "OFF").toUpperCase(Locale.ROOT))));
		ClientTickEvents.END_CLIENT_TICK.register(DevTest::tickHost);
		results = FabricLoader.getInstance().getGameDir().resolve("bench").resolve(run).toAbsolutePath();
	}

	private static Path results;

	static void initGuest() {
		String file = System.getenv(BENCH_ENV);

		if (file != null) {
			FrameBench.register();
		}

		int[] joined = {0};
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level == null) {
				return;
			}

			if (++joined[0] == 20 * 15 || joined[0] == 20 * 45) {
				logCosmetics(minecraft);
			}

			if (joined[0] == 20 * 45) {
				screenshot(minecraft);
				log("Guest screenshot of player 1");
			}

			if (file != null && joined[0] == SETTLE_TICKS) {
				FrameBench.measure(Path.of(file), SECONDS);
			} else if (file != null && joined[0] == SETTLE_TICKS + 20 * (SECONDS + 3)) {
				screenshot(minecraft);
			}
		});
	}

	private static void tickHost(Minecraft minecraft) {
		ticks++;

//? if >=26.3 {
		if (host != null) {
			host.tick();
		}

		if (guest != null) {
			guest.tick();
		}
//?}

		switch (step) {
			case 0 -> {
				if (minecraft.isGameLoadFinished() && ScreenAccess.overlay(minecraft) == null && minecraft.level == null
						&& ScreenAccess.current(minecraft) != null && ++ticks > 40) {
					openWorld(minecraft);
					next();
				}
			}
			case 1 -> {
				if (minecraft.level != null && minecraft.player != null && ticks > 100) {
					prepareScene(minecraft);
//? if >=26.3 {
					if (!REAL_PADS) {
						host = new DevPad(1);
					}
//?}
					next();
				}
			}
//? if >=26.3 {
			case 2 -> {
				if (REAL_PADS) {
					// Like the pause menu: join with whichever controller is free now.
					if (ticks == 20 * 40) {
						log("Joining without telling a controller, free one would be " + Lobby.freePad() + " of " + Pads.connected());
						HostSession.join(minecraft, "Player2", null, Map.of(), null);
						step = 3;
						next();
					}
				} else if (ticks == 20) {
					// Player 1 uses the first controller.
					host.press(SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH);
				} else if (ticks == 40) {
					// Without controller support in the game, the one controller there is joins as player 2.
					guest = FabricLoader.getInstance().isModLoaded("controlify") ? new DevPad(2) : host;
				} else if (ticks > 20 * 60) {
					guest.press(SDLGamepad.SDL_GAMEPAD_BUTTON_START);
					next();
				}
			}
			case 3 -> {
				if (ticks == 20) {
					screenshot(minecraft);
				} else if (ticks == 40) {
					log("Second player confirms the name");
					guest.press(SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH);
					// The guest gets its environment at start, which may have happened already.
					next();
				}
			}
//?} else {
/*			case 2 -> {
				// Before 26.3 there are no virtual controllers: join directly, without the lobby screens.
				if (ticks > 20 * 5) {
					HostSession.join(minecraft, "Player2", null, Map.of(), null);
					step = 3;
					next();
				}
			}
*///?}
			case 4 -> {
				IntegratedServer server = minecraft.getSingleplayerServer();

				if (server.getPlayerCount() == 2) {
					faceEachOther(minecraft, false);
					next();
				} else if (ticks > 20 * 180) {
					log("Second player never arrived");
					quit(minecraft);
				}
			}
			case 5 -> {
				if (ticks == 20 * 20) {
					screenshot(minecraft);
					log("Host screenshot of player 2");
				} else if (ticks == 20 * 25) {
					// Now player 2 stands behind and sees player 1.
					faceEachOther(minecraft, true);
				}

				if (ticks > SETTLE_TICKS) {
					logCosmetics(minecraft);
					changeWingSize();
					FrameBench.measure(results.resolve("host.json"), SECONDS);
					next();
				}
			}
			case 6 -> {
				if (!FrameBench.isRunning() && ticks > 20 * (SECONDS + 3)) {
					screenshot(minecraft);
					next();
				}
			}
			case 7 -> {
				if (ticks > 20 * 8) {
					logWindow(minecraft, "While split");
					IntegratedServer server = minecraft.getSingleplayerServer();
					server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kick " + Settings.get().guestName()));
					next();
				}
			}
			case 8 -> {
				if (ticks == 60) {
					logWindow(minecraft, "3 s after player 2 left");
				} else if (ticks > 20 * 20) {
					log("Joining again with the free controller " + Lobby.freePad() + " of " + Pads.connected());
					HostSession.join(minecraft, Settings.get().guestName(), REAL_PADS ? Lobby.freePad() : null, Map.of(), null);
					next();
				}
			}
			case 9 -> {
				if (minecraft.getSingleplayerServer().getPlayerCount() == 2) {
					next();
				} else if (ticks > 20 * 180) {
					log("Second player never came back");
					quit(minecraft);
				}
			}
			case 10 -> {
				if (ticks == 100) {
					logWindow(minecraft, "Split again");

					if (++rounds < ROUNDS) {
						// Another time: leave and come back, to see whether the second window gets its layer every time.
						IntegratedServer server = minecraft.getSingleplayerServer();
						server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kick " + Settings.get().guestName()));
						step = 7;
						next();
						return;
					}

					HostSession.stop(minecraft);
				} else if (ticks == 160) {
					logWindow(minecraft, "3 s after stopping split screen");
				} else if (ticks > 20 * 20) {
					quit(minecraft);
				}
			}
			default -> {
			}
		}
	}

	/** Like moving the slider in DeuClient's menu while both are playing. */
	private static void changeWingSize() {
		if (!FabricLoader.getInstance().isModLoaded("deucore")) {
			return;
		}

		try {
			Class<?> config = Class.forName("eu.deusmp.deucore.DeuConfig");
			config.getField("wingScale").setFloat(config.getMethod("get").invoke(null), 0.4f);
			log("Player 1 changed the wing size to 0.4");
		} catch (ReflectiveOperationException e) {
			log("Cannot ask DeuCore: " + e);
		}
	}

	private static void logCosmetics(Minecraft minecraft) {
		if (!FabricLoader.getInstance().isModLoaded("deucore")) {
			return;
		}

		try {
			Class<?> cosmetics = Class.forName("eu.deusmp.deucore.cosmetics.Cosmetics");

			for (var player : minecraft.level.players()) {
				if (player != minecraft.player) {
					log("DeuCore sees " + Profiles.name(player.getGameProfile()) + " as "
							+ cosmetics.getMethod("isDeuUser", java.util.UUID.class).invoke(null, player.getUUID()) + " "
							+ cosmetics.getMethod("loadoutFor", java.util.UUID.class).invoke(null, player.getUUID()) + " wing size "
							+ cosmetics.getMethod("wingScale", java.util.UUID.class).invoke(null, player.getUUID()) + " instead of elytra "
							+ cosmetics.getMethod("wingsInsteadOfElytra", java.util.UUID.class).invoke(null, player.getUUID()));
				}
			}
		} catch (ReflectiveOperationException e) {
			log("Cannot ask DeuCore: " + e);
		}
	}

	/** Both on a platform looking the same way, so that the one behind sees the other's back. */
	private static void faceEachOther(Minecraft minecraft, boolean hostInFront) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		String host = Profiles.name(minecraft.player.getGameProfile());
		server.execute(() -> {
			for (String command : new String[] {"fill -6 149 -6 6 149 10 smooth_stone", "gamemode creative @a",
					"tp " + host + " 0.5 150 " + (hostInFront ? "3.5" : "0.5") + " 0 8",
					"tp Player2 0.5 150 " + (hostInFront ? "0.5" : "3.5") + " 0 8"}) {
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
			}
		});
	}

	private static void logWindow(Minecraft minecraft, String moment) {
		var window = minecraft.getWindow();
		log(moment + ": fullscreen option " + minecraft.options.fullscreen().get() + ", window " + window.getX() + "," + window.getY()
				+ " " + window.getScreenWidth() + "x" + window.getScreenHeight());
	}

	private static void screenshot(Minecraft minecraft) {
		//? if >=26.2 {
		Screenshot.grab(minecraft, false);
		//?} else {
		/*Screenshot.grab(minecraft.gameDirectory, minecraft.getMainRenderTarget(), message -> {
		});
		*///?}
	}

	private static void log(String message) {
		LoggerFactory.getLogger("easysplitscreen").info("Test: {}", message);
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
			//? if >=26.1 {
			LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true,
					WorldDataConfiguration.DEFAULT);
			//?} else if >=1.21.11 {
			/*LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true,
					new net.minecraft.world.level.gamerules.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()),
					WorldDataConfiguration.DEFAULT);
			*///?} else if >=1.21.2 {
			/*LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()),
					WorldDataConfiguration.DEFAULT);
			*///?} else {
			/*LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(), WorldDataConfiguration.DEFAULT);
			*///?}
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
