package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitConfigTest {
	@TempDir
	Path dir;

	@Test
	void defaultsAreStackedLikeOnConsoles() throws IOException {
		SplitConfig config = SplitConfig.load(dir.resolve("missing.properties"));

		assertEquals(new SplitConfig(SplitLayout.STACKED, "Player2", 0, 60), config);
	}

	@Test
	void savesAndLoads() throws IOException {
		Path file = dir.resolve("config").resolve("easysplitscreen.properties");
		SplitConfig config = new SplitConfig(SplitLayout.SIDE_BY_SIDE, "Alex_2", 3072, 120);

		config.save(file);

		assertEquals(config, SplitConfig.load(file));
	}

	@Test
	void badValuesFallBackToDefaults() throws IOException {
		Path file = dir.resolve("easysplitscreen.properties");
		Files.writeString(file, "layout=DIAGONAL\nguestName=../x\nguestMemoryMb=12\nfpsLimit=abc\n");

		assertEquals(SplitConfig.DEFAULT, SplitConfig.load(file));
	}
}
