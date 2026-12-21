package de.emilo.easysplitscreen.client;

//? if >=26.1 {
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
//?} else {
/*import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
*///?}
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

		try {
			long foreground = User32.foregroundWindow();

			if (foreground == 0 || foreground == lastForeground) {
				return;
			}

			lastForeground = foreground;
			long owner = User32.processOf(foreground);

			if (owner == ProcessHandle.current().pid() || owner == partnerPid) {
				place(minecraft, TOPMOST);
				raised = true;
			} else if (raised) {
				place(minecraft, NOT_TOPMOST);
				// Leaving the topmost group puts a window in front of everything else; go behind the new one.
				place(minecraft, foreground);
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
		long hwnd = SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(SplitWindow.handle(minecraft.getWindow())),
				SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
		//?} else {
		/*long hwnd = org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(SplitWindow.handle(minecraft.getWindow()));
		*///?}
		User32.setWindowPos(hwnd, after);
	}

	/**
	 * The three user32 calls the layer needs. Minecraft 26 runs on Java 25 where the foreign function
	 * API is final; 1.21 runs on Java 21 where it is only a preview, so JNA does the same there.
	 */
	private static final class User32 {
		//? if >=26.1 {
		private static MethodHandle foregroundWindow;
		private static MethodHandle windowProcess;
		private static MethodHandle setWindowPos;

		static long foregroundWindow() throws Throwable {
			load();
			return ((MemorySegment) foregroundWindow.invokeExact()).address();
		}

		static long processOf(long hwnd) throws Throwable {
			load();

			try (Arena arena = Arena.ofConfined()) {
				MemorySegment pid = arena.allocate(ValueLayout.JAVA_INT);
				int thread = (int) windowProcess.invokeExact(MemorySegment.ofAddress(hwnd), pid);
				return Integer.toUnsignedLong(pid.get(ValueLayout.JAVA_INT, 0));
			}
		}

		static void setWindowPos(long hwnd, long after) throws Throwable {
			load();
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
		//?} else {
		/*private interface Api extends com.sun.jna.Library {
			Pointer GetForegroundWindow();

			int GetWindowThreadProcessId(Pointer window, IntByReference pid);

			boolean SetWindowPos(Pointer window, Pointer after, int x, int y, int width, int height, int flags);
		}

		private static Api api;

		private static Api api() {
			if (api == null) {
				api = Native.load("user32", Api.class);
			}

			return api;
		}

		static long foregroundWindow() {
			return Pointer.nativeValue(api().GetForegroundWindow());
		}

		static long processOf(long hwnd) {
			IntByReference pid = new IntByReference();
			api().GetWindowThreadProcessId(new Pointer(hwnd), pid);
			return Integer.toUnsignedLong(pid.getValue());
		}

		static void setWindowPos(long hwnd, long after) {
			api().SetWindowPos(new Pointer(hwnd), new Pointer(after), 0, 0, 0, 0, FLAGS);
		}
		*///?}
	}
}
