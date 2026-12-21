package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.join.JoinMenu;
import de.emilo.easysplitscreen.join.PadUid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.LoggerFactory;
//? if >=26.3 {
import java.nio.IntBuffer;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLStdinc;
//?} else {
/*import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;
*///?}

/**
 * Reads controller buttons only to notice players joining and to drive the name picker, through the
 * library the game ships: SDL from 26.3 on, GLFW before. Playing with a controller is Controlify's job.
 */
final class Pads {
	/** A newly pressed button. The key is null for buttons without a meaning in menus. */
	record Press(String pad, JoinMenu.Key key) {
	}

	private static final class Pad {
		private int id;
		private long handle;
		private String uid;
		private Set<JoinMenu.Key> held = new HashSet<>();
		private long buttons;
	}

	private static final Map<Integer, Pad> OPEN = new LinkedHashMap<>();

	private Pads() {
	}

	/** Identifiers of the connected controllers. */
	static List<String> connected() {
		return OPEN.values().stream().map(pad -> pad.uid).toList();
	}

	/** Call once per tick. */
	static List<Press> poll() {
		List<Press> presses = new ArrayList<>();

		if (!start()) {
			return presses;
		}

		refresh();

		for (Pad pad : OPEN.values()) {
			long buttons = 0;
			Set<JoinMenu.Key> held = new HashSet<>();

			for (int button = 0; button < buttonCount(); button++) {
				if (!down(pad, button)) {
					continue;
				}

				buttons |= 1L << button;
				JoinMenu.Key key = key(button);

				if (key != null) {
					held.add(key);
				} else if ((pad.buttons & 1L << button) == 0) {
					presses.add(new Press(pad.uid, null));
				}
			}

			stick(held, axis(pad, true), JoinMenu.Key.LEFT, JoinMenu.Key.RIGHT);
			stick(held, axis(pad, false), JoinMenu.Key.UP, JoinMenu.Key.DOWN);

			for (JoinMenu.Key key : held) {
				if (!pad.held.contains(key)) {
					presses.add(new Press(pad.uid, key));
				}
			}

			pad.held = held;
			pad.buttons = buttons;
		}

		return presses;
	}

	private static void stick(Set<JoinMenu.Key> held, float value, JoinMenu.Key low, JoinMenu.Key high) {
		if (value < -0.6f) {
			held.add(low);
		} else if (value > 0.6f) {
			held.add(high);
		}
	}

	private static void removed(Pad pad) {
		LoggerFactory.getLogger("easysplitscreen").info("Controller gone: {}", pad.uid);
	}

	private static void added(Pad pad) {
		OPEN.put(pad.id, pad);
		LoggerFactory.getLogger("easysplitscreen").info("Controller connected: {}", pad.uid);
	}

	//? if >=26.3 {
	private static Boolean available;

	private static boolean start() {
		if (available == null) {
			SDLHints.SDL_SetHint(SDLHints.SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
			available = SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_GAMEPAD);
		}

		return available;
	}

	private static int buttonCount() {
		return SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT;
	}

	private static boolean down(Pad pad, int button) {
		return SDLGamepad.SDL_GetGamepadButton(pad.handle, button);
	}

	private static float axis(Pad pad, boolean horizontal) {
		return SDLGamepad.SDL_GetGamepadAxis(pad.handle, horizontal ? SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX
				: SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY) / 32767f;
	}

	private static JoinMenu.Key key(int button) {
		return switch (button) {
			case SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH -> JoinMenu.Key.CONFIRM;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_EAST -> JoinMenu.Key.BACK;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_WEST -> JoinMenu.Key.DELETE;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH -> JoinMenu.Key.SHIFT;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_START -> JoinMenu.Key.START;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_UP -> JoinMenu.Key.UP;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN -> JoinMenu.Key.DOWN;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_LEFT -> JoinMenu.Key.LEFT;
			case SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_RIGHT -> JoinMenu.Key.RIGHT;
			default -> null;
		};
	}

	/** Opens newly connected controllers and drops removed ones. */
	private static void refresh() {
		SDLGamepad.SDL_UpdateGamepads();
		IntBuffer ids = SDLGamepad.SDL_GetGamepads();

		if (ids == null) {
			return;
		}

		Set<Integer> present = new HashSet<>();

		for (int i = ids.position(); i < ids.limit(); i++) {
			present.add(ids.get(i));
		}

		// The second client takes a controller for itself; this client then no longer sees it, but it still exists.
		OPEN.entrySet().removeIf(entry -> {
			if (present.contains(entry.getKey()) || HostSession.guestRunning()) {
				return false;
			}

			SDLGamepad.SDL_CloseGamepad(entry.getValue().handle);
			removed(entry.getValue());
			return true;
		});

		for (int id : present) {
			if (OPEN.containsKey(id)) {
				continue;
			}

			long handle = SDLGamepad.SDL_OpenGamepad(id);

			if (handle != 0) {
				Pad pad = new Pad();
				pad.id = id;
				pad.handle = handle;
				pad.uid = PadUid.unique(PadUid.of(SDLGamepad.SDL_GetGamepadVendorForID(id) & 0xFFFF,
						SDLGamepad.SDL_GetGamepadProductForID(id) & 0xFFFF, SDLGamepad.SDL_GetGamepadSerial(handle)),
						connected());
				added(pad);
			}
		}

		SDLStdinc.SDL_free(ids);
	}
	//?} else {
	/*private static final GLFWGamepadState STATE = GLFWGamepadState.create();

	private static boolean start() {
		return true;
	}

	private static int buttonCount() {
		return GLFW.GLFW_GAMEPAD_BUTTON_LAST + 1;
	}

	private static boolean down(Pad pad, int button) {
		return GLFW.glfwGetGamepadState(pad.id, STATE) && STATE.buttons(button) == GLFW.GLFW_PRESS;
	}

	private static float axis(Pad pad, boolean horizontal) {
		return GLFW.glfwGetGamepadState(pad.id, STATE)
				? STATE.axes(horizontal ? GLFW.GLFW_GAMEPAD_AXIS_LEFT_X : GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y) : 0;
	}

	private static JoinMenu.Key key(int button) {
		return switch (button) {
			case GLFW.GLFW_GAMEPAD_BUTTON_A -> JoinMenu.Key.CONFIRM;
			case GLFW.GLFW_GAMEPAD_BUTTON_B -> JoinMenu.Key.BACK;
			case GLFW.GLFW_GAMEPAD_BUTTON_X -> JoinMenu.Key.DELETE;
			case GLFW.GLFW_GAMEPAD_BUTTON_Y -> JoinMenu.Key.SHIFT;
			case GLFW.GLFW_GAMEPAD_BUTTON_START -> JoinMenu.Key.START;
			case GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP -> JoinMenu.Key.UP;
			case GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN -> JoinMenu.Key.DOWN;
			case GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT -> JoinMenu.Key.LEFT;
			case GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT -> JoinMenu.Key.RIGHT;
			default -> null;
		};
	}

	// Looks at all joystick slots; GLFW keeps them up to date while the game runs, focused or not.
	private static void refresh() {
		for (int id = GLFW.GLFW_JOYSTICK_1; id <= GLFW.GLFW_JOYSTICK_LAST; id++) {
			boolean usable = GLFW.glfwJoystickPresent(id) && GLFW.glfwJoystickIsGamepad(id);

			if (!usable) {
				// The second client takes a controller for itself; this client then no longer sees it, but it still exists.
				Pad gone = HostSession.guestRunning() ? null : OPEN.remove(id);

				if (gone != null) {
					removed(gone);
				}
			} else if (!OPEN.containsKey(id)) {
				Pad pad = new Pad();
				pad.id = id;
				pad.uid = PadUid.unique(uid(GLFW.glfwGetJoystickGUID(id)), connected());
				added(pad);
			}
		}
	}

	// Vendor and product out of an SDL style GUID: bytes 4 to 5 and 8 to 9, little endian.
	private static String uid(String guid) {
		if (guid == null || guid.length() < 20) {
			return PadUid.of(0, 0, guid);
		}

		int vendor = Integer.parseInt(guid.substring(10, 12) + guid.substring(8, 10), 16);
		int product = Integer.parseInt(guid.substring(18, 20) + guid.substring(16, 18), 16);
		return PadUid.of(vendor, product, null);
	}
	*///?}
}
