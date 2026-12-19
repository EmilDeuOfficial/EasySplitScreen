package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuestCommandTest {
	private static final String SECRET = "eyJhbGciOiJIUzI1NiJ9.host-access-token";

	private static GuestCommand command() {
		return new GuestCommand(
				List.of("-Xmx8G", "-Xms2G", "-Dfoo=bar", "-Xss1M",
						"-agentlib:jdwp=transport=dt_socket,address=5005",
						"-Dauth.token=" + SECRET),
				"a.jar;b.jar",
				List.of("--username", "HostName", "--uuid", "1234", "--accessToken", SECRET, "--gameDir", "C:/mc",
						"--assetIndex", "19", "--width", "1920", "--quickPlaySingleplayer", "World", "--demo",
						"--xuid", "99", "--versionType", "release"),
				"Player2", Path.of("guests", "Player2"), 2048, List.of(SECRET));
	}

	@Test
	void neverContainsHostSecrets() {
		assertFalse(String.join(" ", command().argFileLines()).contains(SECRET));
	}

	@Test
	void replacesIdentityAndKeepsEnvironment() {
		List<String> lines = command().argFileLines();
		String all = String.join("\n", lines);
		assertFalse(all.contains("HostName"));
		assertFalse(all.contains("World"));
		assertFalse(all.contains("\"--demo\""));
		assertFalse(all.contains("\"--xuid\""));
		assertFalse(all.contains("jdwp"));
		assertTrue(all.contains("\"--assetIndex\"\n\"19\""));
		assertTrue(all.contains("\"--versionType\"\n\"release\""));
		assertTrue(all.contains("\"--username\"\n\"Player2\""));
		assertTrue(all.contains("\"--accessToken\"\n\"0\""));
		assertTrue(all.contains("\"--uuid\"\n\"" + PlayerNames.offlineId("Player2") + "\""));
		assertTrue(lines.contains("\"-Dfoo=bar\""));
		assertTrue(lines.contains("\"-Xss1M\""));
	}

	@Test
	void usesGuestMemoryAndKnot() {
		List<String> lines = command().argFileLines();
		assertTrue(lines.contains("\"-Xmx2048M\""));
		assertFalse(lines.contains("\"-Xmx8G\""));
		assertFalse(lines.contains("\"-Xms2G\""));
		assertEquals(lines.indexOf("\"-cp\"") + 2, lines.indexOf("\"" + GuestCommand.MAIN_CLASS + "\""));
	}

	@Test
	void quotesBackslashesAndSpaces() {
		assertEquals("\"C:\\\\Program Files\\\\x \\\"y\\\"\"", GuestCommand.quote("C:\\Program Files\\x \"y\""));
	}
}
