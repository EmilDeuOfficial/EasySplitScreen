package de.emilo.easysplitscreen.client;

import dev.isxander.controlify.impl.Controlify;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

/**
 * Gives each client exactly one controller through Controlify's own settings. All use of Controlify is
 * here, because it relies on internals that may change between versions.
 */
final class ControlifyBridge {
	/** Matches no controller, so that the client uses none. */
	private static final String NONE = "easysplitscreen-none";

	private static boolean broken = !FabricLoader.getInstance().isModLoaded("controlify");

	private static boolean pinned;
	private static String previousUid;
	private static boolean previousOutOfFocus;
	private static String pinnedTo;

	private ControlifyBridge() {
	}

	static boolean available() {
		return !broken;
	}

	/** The controller this client used last, null if unknown. */
	static String currentPad() {
		if (broken) {
			return null;
		}

		try {
			return Controlify.instance().getCurrentController().map(controller -> controller.uid()).orElse(null);
		} catch (Throwable e) {
			fail(e);
			return null;
		}
	}

	/** True once this client is being played with its controller. */
	static boolean playingWithController() {
		if (broken) {
			return false;
		}

		try {
			return Controlify.instance().currentInputMode().isController();
		} catch (Throwable e) {
			fail(e);
			return false;
		}
	}

	/** Removes a lock that an earlier run saved to player 1's settings, for example after a crash. */
	static void repairHost() {
		if (broken || pinned) {
			return;
		}

		try {
			var config = Controlify.instance().config();

			if (NONE.equals(config.getActiveProfile().controllerUid)) {
				apply(null, config.getSettings().globalSettings().outOfFocusInput);
				config.saveSafely();
			}
		} catch (Throwable e) {
			fail(e);
		}
	}

	/** Ties the host to its controller, or to none. Does nothing if that is already the case. */
	static void pinHost(String pad) {
		String uid = pad == null ? NONE : pad;

		if (broken || (pinned && uid.equals(pinnedTo))) {
			return;
		}

		try {
			var config = Controlify.instance().config();

			if (!pinned) {
				String stored = config.getActiveProfile().controllerUid;
				previousUid = NONE.equals(stored) ? null : stored;
				previousOutOfFocus = config.getSettings().globalSettings().outOfFocusInput;
				pinned = true;
			}

			pinnedTo = uid;
			apply(uid, true);
		} catch (Throwable e) {
			fail(e);
		}
	}

	static void releaseHost() {
		if (broken || !pinned) {
			return;
		}

		pinned = false;

		try {
			apply(previousUid, previousOutOfFocus);
			// Controlify may have written the lock to disk in the meantime.
			Controlify.instance().config().saveSafely();
		} catch (Throwable e) {
			fail(e);
		}
	}

	static void useInGuest(String pad) {
		if (broken) {
			return;
		}

		try {
			apply(pad == null ? NONE : pad, true);
			LoggerFactory.getLogger("easysplitscreen").info("Controller of this player: {}", pad == null ? "none" : pad);
		} catch (Throwable e) {
			fail(e);
		}
	}

	private static void apply(String uid, boolean outOfFocusInput) {
		Controlify controlify = Controlify.instance();
		controlify.config().getActiveProfile().controllerUid = uid;
		controlify.config().getSettings().globalSettings().outOfFocusInput = outOfFocusInput;
		controlify.getControllerCoordinator().ifPresent(coordinator -> coordinator.applyControllerSelection(false));
	}

	private static void fail(Throwable e) {
		broken = true;
		LoggerFactory.getLogger("easysplitscreen").warn("This Controlify version cannot be steered", e);
	}
}
