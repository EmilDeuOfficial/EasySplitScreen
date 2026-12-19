package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.join.JoinMenu;
import de.emilo.easysplitscreen.join.PadUid;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLStdinc;
import org.slf4j.LoggerFactory;

/**
 * Reads controller buttons through the SDL that the game ships, only to notice players joining and to
 * drive the name picker. Playing with a controller is Controlify's job.
 */
final class Pads {
	/** A newly pressed button. The key is null for buttons without a meaning in menus. */
	record Press(String pad, JoinMenu.Key key) {
	}

	private static final int STICK_THRESHOLD = 20_000;
	private static final Map<Integer, Pad> OPEN = new LinkedHashMap<>();
	private static Boolean available;

	private static final class Pad {
		private long handle;
		private String uid;
		private Set<JoinMenu.Key> held = new HashSet<>();
		private long buttons;
	}

	private Pads() {
	}

	private static boolean available() {
		if (available == null) {
			SDLHints.SDL_SetHint(SDLHints.SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
			available = SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_GAMEPAD);
		}

		return available;
	}

	/** Identifiers of the connected controllers. */
	static List<String> connected() {
		return OPEN.values().stream().map(pad -> pad.uid).toList();
	}

	/** Call once per tick. */
	static List<Press> poll() {
		List<Press> presses = new ArrayList<>();

		if (!available()) {
			return presses;
		}

		SDLGamepad.SDL_UpdateGamepads();
		refresh();

		for (Pad pad : OPEN.values()) {
			long buttons = 0;

			for (int button = 0; button < SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT; button++) {
				if (SDLGamepad.SDL_GetGamepadButton(pad.handle, button)) {
					buttons |= 1L << button;
				}
			}

			Set<JoinMenu.Key> held = new HashSet<>();

			for (int button = 0; button < SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT; button++) {
				if ((buttons & 1L << button) != 0) {
					JoinMenu.Key key = key(button);

					if (key != null) {
						held.add(key);
					} else if ((pad.buttons & 1L << button) == 0) {
						presses.add(new Press(pad.uid, null));
					}
				}
			}

			stick(held, pad.handle, SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX, JoinMenu.Key.LEFT, JoinMenu.Key.RIGHT);
			stick(held, pad.handle, SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY, JoinMenu.Key.UP, JoinMenu.Key.DOWN);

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

	private static void stick(Set<JoinMenu.Key> held, long handle, int axis, JoinMenu.Key low, JoinMenu.Key high) {
		int value = SDLGamepad.SDL_GetGamepadAxis(handle, axis);

		if (value < -STICK_THRESHOLD) {
			held.add(low);
		} else if (value > STICK_THRESHOLD) {
			held.add(high);
		}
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
		IntBuffer ids = SDLGamepad.SDL_GetGamepads();

		if (ids == null) {
			return;
		}

		Set<Integer> present = new HashSet<>();

		for (int i = ids.position(); i < ids.limit(); i++) {
			present.add(ids.get(i));
		}

		OPEN.entrySet().removeIf(entry -> {
			if (present.contains(entry.getKey())) {
				return false;
			}

			SDLGamepad.SDL_CloseGamepad(entry.getValue().handle);
			return true;
		});

		for (int i = ids.position(); i < ids.limit(); i++) {
			int id = ids.get(i);

			if (OPEN.containsKey(id)) {
				continue;
			}

			long handle = SDLGamepad.SDL_OpenGamepad(id);

			if (handle != 0) {
				Pad pad = new Pad();
				pad.handle = handle;
				pad.uid = PadUid.unique(PadUid.of(SDLGamepad.SDL_GetGamepadVendorForID(id) & 0xFFFF,
						SDLGamepad.SDL_GetGamepadProductForID(id) & 0xFFFF, SDLGamepad.SDL_GetGamepadSerial(handle)),
						connected());
				OPEN.put(id, pad);
				LoggerFactory.getLogger("easysplitscreen").info("Controller connected: {}", pad.uid);
			}
		}

		SDLStdinc.SDL_free(ids);
	}
}
