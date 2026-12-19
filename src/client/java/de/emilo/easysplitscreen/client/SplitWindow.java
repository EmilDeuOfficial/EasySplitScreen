package de.emilo.easysplitscreen.client;

import com.mojang.blaze3d.platform.Window;
import de.emilo.easysplitscreen.guest.ScreenArea;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.system.MemoryStack;

/** Moves the game window. All SDL window calls of the mod live here. */
final class SplitWindow {
	private static ScreenArea previous;

	private SplitWindow() {
	}

	/** The whole display the window is on; the task bar gets covered, see {@link WindowLayer}. */
	static ScreenArea screen(Minecraft minecraft) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			SDL_Rect rect = SDL_Rect.malloc(stack);
			int display = SDLVideo.SDL_GetDisplayForWindow(minecraft.getWindow().handle());

			if (!SDLVideo.SDL_GetDisplayBounds(display, rect)) {
				throw new IllegalStateException("Could not read display bounds");
			}

			return new ScreenArea(rect.x(), rect.y(), rect.w(), rect.h());
		}
	}

	static void place(Minecraft minecraft, ScreenArea area) {
		Window window = minecraft.getWindow();

		minecraft.options.fullscreen().set(false);
		window.setFullscreen(false);
		window.updateFullscreenIfChanged();

		long handle = window.handle();

		if (previous == null) {
			previous = new ScreenArea(window.getX(), window.getY(), window.getScreenWidth(), window.getScreenHeight());
		}

		SDLVideo.SDL_RestoreWindow(handle);
		SDLVideo.SDL_SetWindowBordered(handle, false);
		SDLVideo.SDL_SetWindowSize(handle, area.width(), area.height());
		SDLVideo.SDL_SetWindowPosition(handle, area.x(), area.y());
		SDLVideo.SDL_SyncWindow(handle);
		WindowLayer.reset();
	}

	/** Ends the split: player 1 gets the whole screen. */
	static void restore(Minecraft minecraft) {
		if (previous == null) {
			return;
		}

		long handle = minecraft.getWindow().handle();
		WindowLayer.release(minecraft);
		SDLVideo.SDL_SetWindowBordered(handle, true);
		SDLVideo.SDL_SetWindowSize(handle, previous.width(), previous.height());
		SDLVideo.SDL_SetWindowPosition(handle, previous.x(), previous.y());
		SDLVideo.SDL_SyncWindow(handle);
		previous = null;

		minecraft.options.fullscreen().set(true);
		minecraft.getWindow().setFullscreen(true);
		minecraft.getWindow().updateFullscreenIfChanged();
	}
}
