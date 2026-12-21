package de.emilo.easysplitscreen.join;

import de.emilo.easysplitscreen.guest.ScreenArea;

/**
 * What the host tells a waiting guest over its standard input.
 *
 * @param pad controller identifier for the guest, null if the guest gets none
 * @param world label the guest stores per server data under, such as map waypoints; the port changes each time
 */
public record JoinOrder(int port, String ticket, ScreenArea area, int fpsLimit, String pad, String world) {
	private static final String COMMAND = "JOIN";
	private static final String PAD_COMMAND = "PAD ";
	/**
	 * Pad value for "use any controller you find": player 1 plays with keyboard and mouse, so every controller
	 * belongs to player 2, whether or not player 1's client has noticed one.
	 */
	public static final String ANY_PAD = "*";

	public static String worldLabel(String worldFolder) {
		return "splitscreen-" + worldFolder.replaceAll("[^A-Za-z0-9_-]", "_");
	}

	/** Sent when a controller for player 2 shows up after they were told to join. */
	public static String padLine(String pad) {
		return PAD_COMMAND + pad;
	}

	public static String parsePad(String line) {
		String trimmed = line.trim();
		return trimmed.startsWith(PAD_COMMAND) ? trimmed.substring(PAD_COMMAND.length()).trim() : null;
	}

	public String line() {
		return String.join(" ", COMMAND, Integer.toString(port), ticket, Integer.toString(area.x()),
				Integer.toString(area.y()), Integer.toString(area.width()), Integer.toString(area.height()),
				Integer.toString(fpsLimit), pad == null ? "-" : pad, world);
	}

	/** Returns null for anything that is not a complete order. */
	public static JoinOrder parse(String line) {
		String[] parts = line.trim().split(" ");

		if (parts.length != 10 || !parts[0].equals(COMMAND)) {
			return null;
		}

		try {
			ScreenArea area = new ScreenArea(Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
					Integer.parseInt(parts[5]), Integer.parseInt(parts[6]));
			return new JoinOrder(Integer.parseInt(parts[1]), parts[2], area, Integer.parseInt(parts[7]),
					parts[8].equals("-") ? null : parts[8], parts[9]);
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
