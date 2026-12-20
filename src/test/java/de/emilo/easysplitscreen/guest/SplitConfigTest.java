package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitConfigTest {
	@TempDir
	Path dir;

	@Test
	void defaultsAreStackedLikeOnConsoles() throws IOException {
		SplitConfig config = SplitConfig.load(dir.resolve("missing.properties"));

		assertEquals(SplitConfig.DEFAULT, config);
		assertEquals(SplitLayout.STACKED, config.layout());
	}

	@Test
	void savesAndLoads() throws IOException {
		Path file = dir.resolve("config").resolve("easysplitscreen.properties");
		SplitConfig config = SplitConfig.DEFAULT.withLayout(SplitLayout.SIDE_BY_SIDE).withGuest("Alex_2")
				.withMemory(3072).withFpsLimit(120).withPrepare(SplitConfig.Prepare.OFF)
				.withPlayerOne(SplitConfig.PlayerOne.CONTROLLER);

		config.save(file);

		assertEquals(config, SplitConfig.load(file));
	}

	@Test
	void lastUsedNameComesFirstOnce() {
		SplitConfig config = SplitConfig.DEFAULT.withGuest("Anna").withGuest("Ben").withGuest("anna");

		assertEquals("anna", config.guestName());
		assertEquals(List.of("anna", "Ben", "Player2"), config.profiles());
	}

	@Test
	void badValuesFallBackToDefaults() throws IOException {
		Path file = dir.resolve("easysplitscreen.properties");
		Files.writeString(file, "layout=DIAGONAL\nguestName=../x\nguestMemoryMb=12\nfpsLimit=abc\nprofiles=..,a\n");

		assertEquals(SplitConfig.DEFAULT, SplitConfig.load(file));
	}
}
