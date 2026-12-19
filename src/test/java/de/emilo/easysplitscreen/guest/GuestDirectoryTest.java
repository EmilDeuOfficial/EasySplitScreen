package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuestDirectoryTest {
	@TempDir
	Path game;

	private void write(String file, String content) throws IOException {
		Path path = game.resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}

	@Test
	void copiesOnlyWhitelistedFilesOnFirstStart() throws IOException {
		write("options.txt", "renderDistance:12");
		write("config/sodium-options.json", "{}");
		write("shaderpacks/pack.zip", "zip");
		write("launcher_accounts.json", "secret");
		write("saves/World/level.dat", "world");

		Path dir = GuestDirectory.prepare(game, "Player2");

		assertEquals(game.resolve("easysplitscreen").resolve("guests").resolve("Player2"), dir);
		assertTrue(Files.exists(dir.resolve("options.txt")));
		assertTrue(Files.exists(dir.resolve("config/sodium-options.json")));
		assertTrue(Files.exists(dir.resolve("shaderpacks/pack.zip")));
		assertFalse(Files.exists(dir.resolve("launcher_accounts.json")));
		assertFalse(Files.exists(dir.resolve("saves")));
	}

	@Test
	void keepsGuestChangesOnLaterStarts() throws IOException {
		write("options.txt", "host-first");
		Path dir = GuestDirectory.prepare(game, "Player2");
		Files.writeString(dir.resolve("options.txt"), "guest");
		write("options.txt", "host-later");

		GuestDirectory.prepare(game, "Player2");

		assertEquals("guest", Files.readString(dir.resolve("options.txt")));
	}

	@Test
	void minimapShowsCreaturesForTheGuest() throws IOException {
		write("config/deucore.json", "{\n  \"radar\": true,\n  \"radarServers\": false\n}");

		Path dir = GuestDirectory.prepare(game, "Player2");
		GuestDirectory.prepare(game, "Player2");

		assertEquals("{\n  \"radar\": true,\n  \"radarServers\": true\n}", Files.readString(dir.resolve("config/deucore.json")));
		assertEquals("{\n  \"radar\": true,\n  \"radarServers\": false\n}", Files.readString(game.resolve("config/deucore.json")));
	}

	@Test
	void refusesInvalidName() {
		assertThrows(IllegalArgumentException.class, () -> GuestDirectory.prepare(game, "../evil"));
	}
}
