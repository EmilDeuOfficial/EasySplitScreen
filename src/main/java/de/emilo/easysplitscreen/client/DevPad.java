package de.emilo.easysplitscreen.client;

//? if >=26.3 {
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLJoystick;
import org.lwjgl.sdl.SDL_VirtualJoystickDesc;
import org.lwjgl.system.MemoryStack;

/** A virtual controller for the scripted test run. */
final class DevPad {
	private static final int HOLD_TICKS = 4;

	private final long joystick;
	private int button = -1;
	private int held;

	DevPad(int product) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			SDL_VirtualJoystickDesc desc = SDL_VirtualJoystickDesc.calloc(stack)
					.version(SDL_VirtualJoystickDesc.SIZEOF)
					.type((short) SDLJoystick.SDL_JOYSTICK_TYPE_GAMEPAD)
					.name(stack.UTF8("EasySplitScreen test pad " + product))
					.vendor_id((short) 0x1209)
					.product_id((short) product)
					.naxes((short) SDLGamepad.SDL_GAMEPAD_AXIS_COUNT)
					.nbuttons((short) SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT);
			joystick = SDLJoystick.SDL_OpenJoystick(SDLJoystick.SDL_AttachVirtualJoystick(desc));
		}
	}

	void press(int pressed) {
		button = pressed;
		held = 0;
		SDLJoystick.SDL_SetJoystickVirtualButton(joystick, pressed, true);
	}

	void tick() {
		if (button >= 0 && ++held >= HOLD_TICKS) {
			SDLJoystick.SDL_SetJoystickVirtualButton(joystick, button, false);
			button = -1;
		}
	}
}

//?}
