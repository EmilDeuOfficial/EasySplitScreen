package de.emilo.easysplitscreen.join;

/**
 * Decides which controller belongs to the host and when a button press asks to join, as on consoles:
 * the start button of any controller player 1 is not playing with lets player 2 in.
 */
public final class PadOwner {
	public enum Press {
		HOST, JOIN
	}

	private String hostPad;

	public String hostPad() {
		return hostPad;
	}

	/** Player 1 moved with the keyboard, so no controller is theirs for now. */
	public void keyboardUsed() {
		hostPad = null;
	}

	public void reset() {
		hostPad = null;
	}

	/**
	 * Call for every new button press or stick movement.
	 *
	 * @param playable whether player 1 can play with a controller at all, which needs controller support
	 */
	public Press press(String pad, boolean startButton, boolean playable) {
		if (pad.equals(hostPad)) {
			return Press.HOST;
		}

		if (startButton) {
			return Press.JOIN;
		}

		if (playable && hostPad == null) {
			hostPad = pad;
		}

		return Press.HOST;
	}
}
