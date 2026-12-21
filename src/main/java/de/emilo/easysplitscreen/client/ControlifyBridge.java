package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.join.JoinOrder;
//? if >=26.1 {
import dev.isxander.controlify.impl.Controlify;
import java.util.List;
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

	/** Identifiers of the connected controllers, as Controlify sees them. */
	static List<String> connected() {
		if (broken) {
			return List.of();
		}

		try {
			return Controlify.instance().getConnectedControllers().stream().map(controller -> controller.uid()).toList();
		} catch (Throwable e) {
			fail(e);
			return List.of();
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
			boolean any = JoinOrder.ANY_PAD.equals(pad);

			// No controller id means Controlify picks one itself, also one that shows up a moment later.
			apply(any ? null : pad == null ? NONE : pad, true);
			LoggerFactory.getLogger("easysplitscreen").info("Controller of this player: {}", any ? "any" : pad == null ? "none" : pad);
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
//?} else {
/*import dev.isxander.controlify.Controlify;
import dev.isxander.controlify.controller.ControllerEntity;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

//
// Gives each client exactly one controller. Controlify 3 has no setting for that, so every other
// controller is closed in this client and closed again whenever it shows up. All use of Controlify
// is here, because it relies on internals that may change between versions.
//
final class ControlifyBridge {
	// How often the assignment is enforced again, in ticks.
	private static final int CHECK_TICKS = 20;

	private static boolean broken = !FabricLoader.getInstance().isModLoaded("controlify");

	private static boolean restricted;
	// The only controller this client may use; null means none.
	private static String assigned;
	private static boolean savedOutOfFocus;
	private static boolean savedOutOfFocusKnown;
	private static boolean hooked;
	// Every controller may be used, none is closed.
	private static boolean any;
	private static int ticks;

	private ControlifyBridge() {
	}

	static boolean available() {
		return !broken;
	}

	// The controller this client used last, null if unknown.
	static String currentPad() {
		if (broken) {
			return null;
		}

		try {
			return Controlify.instance().getCurrentController().map(ControllerEntity::uid).orElse(null);
		} catch (Throwable e) {
			fail(e);
			return null;
		}
	}

	// Identifiers of the connected controllers, as Controlify sees them.
	static List<String> connected() {
		if (broken) {
			return List.of();
		}

		try {
			var manager = Controlify.instance().getControllerManager().orElse(null);
			return manager == null ? List.of()
					: manager.getConnectedControllers().stream().map(ControllerEntity::uid).toList();
		} catch (Throwable e) {
			fail(e);
			return List.of();
		}
	}

	// True once this client is being played with its controller.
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

	// Nothing is written to player 1's controller settings in this version, so there is nothing to repair.
	static void repairHost() {
	}

	// Ties the host to its controller, or to none. Does nothing if that is already the case.
	static void pinHost(String pad) {
		any = false;
		restrict(pad);
	}

	static void releaseHost() {
		if (broken || !restricted) {
			return;
		}

		restricted = false;
		assigned = null;

		try {
			var config = Controlify.instance().config();

			if (savedOutOfFocusKnown) {
				config.getSettings().globalSettings().outOfFocusInput = savedOutOfFocus;
				savedOutOfFocusKnown = false;
				config.saveSafely();
			}

			// The controllers closed for the split come back.
			Controlify.instance().discoverControllers();
		} catch (Throwable e) {
			fail(e);
		}
	}

	static void useInGuest(String pad) {
		if (broken) {
			return;
		}

		any = JoinOrder.ANY_PAD.equals(pad);
		restrict(any ? null : pad);
		LoggerFactory.getLogger("easysplitscreen").info("Controller of this player: {}", any ? "any" : pad == null ? "none" : pad);
	}

	private static void restrict(String pad) {
		if (broken) {
			return;
		}

		try {
			var settings = Controlify.instance().config().getSettings().globalSettings();

			if (!savedOutOfFocusKnown) {
				savedOutOfFocus = settings.outOfFocusInput;
				savedOutOfFocusKnown = true;
			}

			settings.outOfFocusInput = true;
			restricted = true;
			assigned = pad;
			hook();
			enforce();
		} catch (Throwable e) {
			fail(e);
		}
	}

	private static void hook() {
		if (hooked) {
			return;
		}

		hooked = true;
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (restricted && !broken && ++ticks % CHECK_TICKS == 0) {
				try {
					enforce();
				} catch (Throwable e) {
					fail(e);
				}
			}
		});
	}

	// Closes every controller but the assigned one and makes that one the active controller.
	private static void enforce() {
		if (any) {
			return;
		}

		var controlify = Controlify.instance();
		var manager = controlify.getControllerManager().orElse(null);

		if (manager == null) {
			return;
		}

		ControllerEntity keep = null;

		for (ControllerEntity controller : List.copyOf(manager.getConnectedControllers())) {
			if (controller.uid().equals(assigned)) {
				keep = controller;
			} else {
				manager.closeController(controller.uid());
			}
		}

		if (keep != null) {
			ControllerEntity chosen = keep;

			if (controlify.getCurrentController().map(current -> current != chosen).orElse(true)) {
				controlify.setCurrentController(chosen, false);
			}
		}
	}

	private static void fail(Throwable e) {
		broken = true;
		LoggerFactory.getLogger("easysplitscreen").warn("This Controlify version cannot be steered", e);
	}
}
*///?}
