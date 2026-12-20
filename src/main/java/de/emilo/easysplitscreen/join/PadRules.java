package de.emilo.easysplitscreen.join;

import java.util.List;

/**
 * Who gets which controller. This follows from a setting instead of guessing from button presses,
 * which went wrong whenever player 2 touched the controller before joining.
 */
public final class PadRules {
	private PadRules() {
	}

	/**
	 * @param playsWithController what the settings say about player 1
	 * @param inUse the controller player 1 used last, null if unknown
	 * @return player 1's controller, null if they play with keyboard and mouse
	 */
	public static String hostPad(boolean playsWithController, String inUse, List<String> connected) {
		if (!playsWithController || connected.isEmpty()) {
			return null;
		}

		return inUse != null && connected.contains(inUse) ? inUse : connected.getFirst();
	}

	/** A controller for player 2, null if there is none. */
	public static String freePad(String hostPad, List<String> connected) {
		return connected.stream().filter(pad -> !pad.equals(hostPad)).findFirst().orElse(null);
	}
}
