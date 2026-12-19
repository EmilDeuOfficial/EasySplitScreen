package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerNamesTest {
	@Test
	void acceptsVanillaNames() {
		assertTrue(PlayerNames.isValid("abc"));
		assertTrue(PlayerNames.isValid("Player_2"));
		assertTrue(PlayerNames.isValid("A234567890123456"));
	}

	@Test
	void rejectsBadLengthAndCharacters() {
		for (String bad : new String[] {null, "", "ab", "A2345678901234567", "a b", "ab-c", "näme", "..", "../x", "a/b", "a\\b", "abc\n"}) {
			assertFalse(PlayerNames.isValid(bad), String.valueOf(bad));
		}
	}

	@Test
	void rejectsWindowsDeviceNames() {
		for (String bad : new String[] {"CON", "nul", "Aux", "PRN", "COM1", "lpt9"}) {
			assertFalse(PlayerNames.isValid(bad), bad);
		}
	}

	@Test
	void takenIsCaseInsensitive() {
		assertTrue(PlayerNames.isTaken("steve", List.of("Alex", "Steve")));
		assertFalse(PlayerNames.isTaken("Steve2", List.of("Steve")));
	}

	@Test
	void offlineUuidMatchesVanillaScheme() {
		// Value of UUID.nameUUIDFromBytes("OfflinePlayer:Notch") as used by offline-mode servers.
		assertEquals(UUID.fromString("b50ad385-829d-3141-a216-7e7d7539ba7f"), PlayerNames.offlineId("Notch"));
	}
}
