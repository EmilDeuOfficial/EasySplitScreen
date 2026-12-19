package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuestDefaultsTest {
	@TempDir
	Path game;

	@Test
	void firstStartQuietsSoundSkipsIntroAndDisablesShaders() throws IOException {
		Files.writeString(game.resolve("options.txt"), "version:1\nrenderDistance:12\nsoundCategory_master:1.0\npauseOnLostFocus:true\n");
		Files.createDirectories(game.resolve("config"));
		Files.writeString(game.resolve("config/iris.properties"), "enableShaders=true\nshaderPack=pack.zip\n");

		Path dir = GuestDirectory.prepare(game, "Player2");
		List<String> options = Files.readAllLines(dir.resolve("options.txt"));

		assertEquals("version:1", options.get(0));
		assertTrue(options.containsAll(List.of("renderDistance:12", "soundCategory_master:0.5", "soundCategory_music:0.0",
				"pauseOnLostFocus:false", "onboardAccessibility:false", "skipMultiplayerWarning:true", "fullscreen:false")));
		assertEquals(1, options.stream().filter(line -> line.startsWith("soundCategory_master:")).count());

		List<String> iris = Files.readAllLines(dir.resolve("config/iris.properties"));
		assertTrue(iris.containsAll(List.of("enableShaders=false", "shaderPack=pack.zip")));
	}
}
