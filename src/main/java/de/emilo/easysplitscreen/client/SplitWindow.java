package de.emilo.easysplitscreen.client;

import com.mojang.blaze3d.platform.Window;
import de.emilo.easysplitscreen.guest.ScreenArea;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
//? if >=26.3 {
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.system.MemoryStack;
//?} else {
/*import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.system.MemoryStack;
*///?}

/** Moves the game window. All window calls of the mod live here. */
final class SplitWindow {
	/** How long after the split a minimized window is brought back, in ticks. */
	private static final int WATCH_TICKS = 20 * 6;

	/** How long after placing the window its size is checked and applied again, in ticks. */
	private static final int ENFORCE_TICKS = 20 * 3;

	private static ScreenArea previous;
	private static int watchTicks;
	private static boolean watching;
	private static ScreenArea wanted;
	private static int enforceTicks;
	private static boolean enforcing;

	private SplitWindow() {
	}

	/** The native window handle. {@code Window.getWindow()} became {@code handle()} in 1.21.9. */
	static long handle(Window window) {
		//? if >=1.21.9 {
		return window.handle();
		//?} else {
		/*return window.getWindow();
		*///?}
	}

	/** The whole display the window is on; the task bar gets covered, see {@link WindowLayer}. */
	static ScreenArea screen(Minecraft minecraft) {
		long handle = handle(minecraft.getWindow());

		//? if >=26.3 {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			SDL_Rect rect = SDL_Rect.malloc(stack);

			if (!SDLVideo.SDL_GetDisplayBounds(SDLVideo.SDL_GetDisplayForWindow(handle), rect)) {
				throw new IllegalStateException("Could not read display bounds");
			}

			return new ScreenArea(rect.x(), rect.y(), rect.w(), rect.h());
		}
		//?} else {
		/*try (MemoryStack stack = MemoryStack.stackPush()) {
			int[] x = new int[1];
			int[] y = new int[1];
			int[] width = new int[1];
			int[] height = new int[1];
			GLFW.glfwGetWindowPos(handle, x, y);
			GLFW.glfwGetWindowSize(handle, width, height);
			// The monitor that holds the middle of the window.
			int centerX = x[0] + width[0] / 2;
			int centerY = y[0] + height[0] / 2;
			var monitors = GLFW.glfwGetMonitors();

			for (int i = 0; monitors != null && i < monitors.limit(); i++) {
				GLFWVidMode mode = GLFW.glfwGetVideoMode(monitors.get(i));
				int[] left = new int[1];
				int[] top = new int[1];
				GLFW.glfwGetMonitorPos(monitors.get(i), left, top);

				if (mode != null && centerX >= left[0] && centerX < left[0] + mode.width()
						&& centerY >= top[0] && centerY < top[0] + mode.height()) {
					return new ScreenArea(left[0], top[0], mode.width(), mode.height());
				}
			}

			GLFWVidMode primary = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
			return new ScreenArea(0, 0, primary.width(), primary.height());
		}
		*///?}
	}

	static void place(Minecraft minecraft, ScreenArea area) {
		Window window = minecraft.getWindow();

		fullscreen(minecraft, false);

		long handle = handle(window);

		if (previous == null) {
			previous = new ScreenArea(window.getX(), window.getY(), window.getScreenWidth(), window.getScreenHeight());
		}

		restoreWindow(handle);
		setBordered(handle, false);
		setBounds(handle, area);
		WindowLayer.reset();
		enforce(area);
	}

	/**
	 * Leaving fullscreen only happens at the end of the frame, and the window then goes back to its old windowed
	 * size. That would undo the size set just now, so it is set again until the window has it.
	 */
	private static void enforce(ScreenArea area) {
		wanted = area;
		enforceTicks = ENFORCE_TICKS;

		if (enforcing) {
			return;
		}

		enforcing = true;
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (wanted == null || enforceTicks <= 0) {
				return;
			}

			Window window = minecraft.getWindow();

			if (--enforceTicks % 2 == 0 && (window.getX() != wanted.x() || window.getY() != wanted.y()
					|| window.getScreenWidth() != wanted.width() || window.getScreenHeight() != wanted.height())) {
				setBounds(handle(window), wanted);
			}
		});
	}

	/** Ends the split: player 1 gets the whole screen. */
	static void restore(Minecraft minecraft) {
		if (previous == null) {
			return;
		}

		wanted = null;

		long handle = handle(minecraft.getWindow());
		WindowLayer.release(minecraft);
		setBordered(handle, true);
		setBounds(handle, previous);
		previous = null;

		fullscreen(minecraft, true);
		watchForMinimize();
	}

	/**
	 * A fullscreen window minimizes itself when it loses focus. While the second window is closing it
	 * can still hold the focus, so player 1 would be left with a minimized game.
	 */
	private static void watchForMinimize() {
		watchTicks = WATCH_TICKS;

		if (!watching) {
			watching = true;
			ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
				if (watchTicks > 0 && --watchTicks % 5 == 0) {
					long handle = handle(minecraft.getWindow());

					if (isMinimized(handle)) {
						restoreWindow(handle);
					}
				}
			});
		}
	}

	private static boolean isMinimized(long handle) {
		//? if >=26.3 {
		return (SDLVideo.SDL_GetWindowFlags(handle) & SDLVideo.SDL_WINDOW_MINIMIZED) != 0;
		//?} else {
		/*return GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE;
		*///?}
	}

	private static void fullscreen(Minecraft minecraft, boolean on) {
		Window window = minecraft.getWindow();
		minecraft.options.fullscreen().set(on);
		//? if >=26.3 {
		window.setFullscreen(on);
		//?} else {
		/*if (window.isFullscreen() != on) {
			window.toggleFullScreen();
		}
		*///?}
		//? if >=26.1 {
		window.updateFullscreenIfChanged();
		//?}
	}

	/** Shows a window that was created hidden. */
	static void show(Minecraft minecraft) {
		//? if >=26.4 {
		minecraft.getWindow().show();
		//?} else if >=26.3 {
		/*SDLVideo.SDL_ShowWindow(handle(minecraft.getWindow()));
		*///?} else {
		/*GLFW.glfwShowWindow(handle(minecraft.getWindow()));
		*///?}
	}

	private static void restoreWindow(long handle) {
		//? if >=26.3 {
		SDLVideo.SDL_RestoreWindow(handle);
		//?} else {
		/*GLFW.glfwRestoreWindow(handle);
		*///?}
	}

	private static void setBordered(long handle, boolean bordered) {
		//? if >=26.3 {
		SDLVideo.SDL_SetWindowBordered(handle, bordered);
		//?} else {
		/*GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, bordered ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
		*///?}
	}

	private static void setBounds(long handle, ScreenArea area) {
		//? if >=26.3 {
		SDLVideo.SDL_SetWindowSize(handle, area.width(), area.height());
		SDLVideo.SDL_SetWindowPosition(handle, area.x(), area.y());
		SDLVideo.SDL_SyncWindow(handle);
		//?} else {
		/*GLFW.glfwSetWindowSize(handle, area.width(), area.height());
		GLFW.glfwSetWindowPos(handle, area.x(), area.y());
		*///?}
	}
}
