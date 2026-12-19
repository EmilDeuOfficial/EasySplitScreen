package de.emilo.easysplitscreen.join;

/**
 * Decides which controller belongs to the host and when a button press asks to join, as on consoles:
 * the start button of any controller player 1 is not using lets player 2 in.
 */
public final class PadOwner {
	public enum Press {
		HOST, JOIN
	}

	private String hostPad;
	private boolean keyboardUsed;

	public String hostPad() {
		return hostPad;
	}

	public void keyboardUsed() {
		keyboardUsed = true;
	}

	public void reset() {
		hostPad = null;
		keyboardUsed = false;
	}

	/** Call for every new button press or stick movement. */
	public Press press(String pad, boolean startButton) {
		if (pad.equals(hostPad)) {
			return Press.HOST;
		}

		if (startButton && (hostPad != null || keyboardUsed)) {
			return Press.JOIN;
		}

		if (hostPad == null) {
			hostPad = pad;
		}

		return Press.HOST;
	}
}
