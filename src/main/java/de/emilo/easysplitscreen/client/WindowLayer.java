package de.emilo.easysplitscreen.client;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import net.minecraft.client.Minecraft;
//? if >=26.3 {
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
//?}
import org.slf4j.LoggerFactory;

/**
 * Keeps the split windows above the Windows task bar, but only while one of the two games is in
 * front. When the player switches to another program the windows go behind it again.
 */
final class WindowLayer {
	private static final long TOPMOST = -1;
	private static final long NOT_TOPMOST = -2;
	/** Keep size and position and do not take the focus. */
	private static final int FLAGS = 0x0001 | 0x0002 | 0x0010;

	private static boolean broken = !System.getProperty("os.name").startsWith("Windows");
	private static MethodHandle foregroundWindow;
	private static MethodHandle windowProcess;
	private static MethodHandle setWindowPos;
	private static long lastForeground;
	private static boolean raised;

	private WindowLayer() {
	}

	/** Applies the layer again on the next update, after the window was moved. */
	static void reset() {
		lastForeground = 0;
	}

	/** Call every tick while the screen is split. */
	static void update(Minecraft minecraft, long partnerPid) {
		if (broken) {
			return;
		}

		try (Arena arena = Arena.ofConfined()) {
			load();
			MemorySegment foreground = (MemorySegment) foregroundWindow.invokeExact();

			if (foreground.address() == 0 || foreground.address() == lastForeground) {
				return;
			}

			lastForeground = foreground.address();
			MemorySegment pid = arena.allocate(ValueLayout.JAVA_INT);
			int thread = (int) windowProcess.invokeExact(foreground, pid);
			long owner = Integer.toUnsignedLong(pid.get(ValueLayout.JAVA_INT, 0));

			if (owner == ProcessHandle.current().pid() || owner == partnerPid) {
				place(minecraft, TOPMOST);
				raised = true;
			} else if (raised) {
				place(minecraft, NOT_TOPMOST);
				// Leaving the topmost group puts a window in front of everything else; go behind the new one.
				place(minecraft, foreground.address());
				raised = false;
			}
		} catch (Throwable e) {
			broken = true;
			LoggerFactory.getLogger("easysplitscreen").warn("Cannot cover the task bar", e);
		}
	}

	static void release(Minecraft minecraft) {
		lastForeground = 0;

		if (broken || !raised) {
			return;
		}

		raised = false;

		try {
			place(minecraft, NOT_TOPMOST);
		} catch (Throwable e) {
			broken = true;
		}
	}

	private static void place(Minecraft minecraft, long after) throws Throwable {
		//? if >=26.3 {
		long hwnd = SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(minecraft.getWindow().handle()),
				SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
		//?} else {
		/*long hwnd = org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(minecraft.getWindow().handle());
		*///?}
		int done = (int) setWindowPos.invokeExact(MemorySegment.ofAddress(hwnd), MemorySegment.ofAddress(after), 0, 0, 0, 0, FLAGS);
	}

	private static void load() {
		if (setWindowPos != null) {
			return;
		}

		Linker linker = Linker.nativeLinker();
		SymbolLookup user32 = SymbolLookup.libraryLookup("user32", Arena.global());
		foregroundWindow = linker.downcallHandle(user32.find("GetForegroundWindow").orElseThrow(),
				FunctionDescriptor.of(ValueLayout.ADDRESS));
		windowProcess = linker.downcallHandle(user32.find("GetWindowThreadProcessId").orElseThrow(),
				FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
		setWindowPos = linker.downcallHandle(user32.find("SetWindowPos").orElseThrow(),
				FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
						ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
	}
}
