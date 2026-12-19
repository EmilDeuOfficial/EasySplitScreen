package de.emilo.easysplitscreen.guest;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.UUID;
import java.util.regex.Pattern;

/** Rules for guest player names. A valid name is also safe to use as a folder name. */
public final class PlayerNames {
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final Pattern WINDOWS_DEVICE = Pattern.compile("(?i)con|prn|aux|nul|com[0-9]|lpt[0-9]");

	private PlayerNames() {
	}

	public static boolean isValid(String name) {
		return name != null && VALID.matcher(name).matches() && !WINDOWS_DEVICE.matcher(name).matches();
	}

	public static boolean isTaken(String name, Collection<String> others) {
		return others.stream().anyMatch(name::equalsIgnoreCase);
	}

	/** Same UUID an offline-mode server would assign, so guest player data stays stable. */
	public static UUID offlineId(String name) {
		return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
	}
}
