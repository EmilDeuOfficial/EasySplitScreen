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
	/** Keep size and position and do not take the focus. */
	private static final int FLAGS = 0x0001 | 0x0002 | 0x0010;

	private static boolean broken = !System.getProperty("os.name").startsWith("Windows");
	/** How often the layer is checked, in ticks. */
	private static final int CHECK_TICKS = 10;
	/** WS_EX_TOPMOST of the extended window style. */
	private static final int TOPMOST_STYLE = 0x8;
	private static final int EXTENDED_STYLE = -20;
	private static final int STYLE = -16;

	private static boolean raised;
	private static int checkTicks;
	private static boolean failureLogged;

	private WindowLayer() {
	}

	/** Applies the layer again on the next update, after the window was moved. */
	static void reset() {
		raised = false;
		checkTicks = CHECK_TICKS - 1;
	}

	/** Call every tick while the screen is split. */
	static void update(Minecraft minecraft, long partnerPid) {
		if (broken || ++checkTicks % CHECK_TICKS != 0) {
			return;
		}

		try {
			long foreground = User32.foregroundWindow();

			if (foreground == 0) {
				return;
			}

			long owner = User32.processOf(foreground);
			boolean inFront = owner == ProcessHandle.current().pid() || isPartner(owner, partnerPid);
			long hwnd = handle(minecraft);

			// Looks at the real state each time instead of remembering what was done: moving or resizing the
			// window, or the task bar coming back on top, can change it without anyone switching programs.
			if (inFront && (!raised || !User32.isTopmost(hwnd))) {
				boolean done = alwaysOnTop(minecraft, true);
				raised = true;

				if (!User32.isTopmost(hwnd) && !failureLogged) {
					failureLogged = true;
					LoggerFactory.getLogger("easysplitscreen").warn(
							"The window did not stay above the task bar (library returned {}, window flags {}, in front: pid {}, partner {}, style {}, extended {})",
							done, flags(minecraft), owner, partnerPid, Integer.toHexString(User32.style(hwnd, STYLE)),
							Integer.toHexString(User32.style(hwnd, EXTENDED_STYLE)));
				}
			} else if (!inFront && raised) {
				LoggerFactory.getLogger("easysplitscreen").info("Window behind the task bar again (in front: pid {})", owner);
				alwaysOnTop(minecraft, false);
				// Leaving the topmost group puts a window in front of everything else; go behind the new one.
				place(minecraft, foreground);
				raised = false;
			}
		} catch (Throwable e) {
			broken = true;
			LoggerFactory.getLogger("easysplitscreen").warn("Cannot cover the task bar", e);
		}
	}

	/** The window belongs to the other game, or to a process it started: java.exe may be a stub that starts the real one. */
	private static boolean isPartner(long owner, long partnerPid) {
		return owner == partnerPid
				|| ProcessHandle.of(owner).flatMap(ProcessHandle::parent).map(parent -> parent.pid() == partnerPid).orElse(false);
	}

	static void release(Minecraft minecraft) {
		if (broken || !raised) {
			return;
		}

		raised = false;

		try {
			alwaysOnTop(minecraft, false);
		} catch (Throwable e) {
			broken = true;
		}
	}

	private static long handle(Minecraft minecraft) {
		//? if >=26.3 {
		return SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(SplitWindow.handle(minecraft.getWindow())),
				SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
		//?} else {
		/*return org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(SplitWindow.handle(minecraft.getWindow()));
		*///?}
	}

	/**
	 * Goes through the window library, which also keeps the state when it moves or resizes the window later.
	 * A plain {@code SetWindowPos} reported success on the second window but did not change anything.
	 */
	private static boolean alwaysOnTop(Minecraft minecraft, boolean on) {
		//? if >=26.3 {
		return SDLVideo.SDL_SetWindowAlwaysOnTop(SplitWindow.handle(minecraft.getWindow()), on);
		//?} else {
		/*org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(SplitWindow.handle(minecraft.getWindow()), org.lwjgl.glfw.GLFW.GLFW_FLOATING,
				on ? org.lwjgl.glfw.GLFW.GLFW_TRUE : org.lwjgl.glfw.GLFW.GLFW_FALSE);
		return true;
		*///?}
	}

	private static String flags(Minecraft minecraft) {
		//? if >=26.3 {
		return Long.toHexString(SDLVideo.SDL_GetWindowFlags(SplitWindow.handle(minecraft.getWindow())));
		//?} else {
		/*return "n/a";
		*///?}
	}

	private static boolean place(Minecraft minecraft, long after) throws Throwable {
		return User32.setWindowPos(handle(minecraft), after);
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
		private static MethodHandle windowLong;

		static boolean isTopmost(long hwnd) throws Throwable {
			return (style(hwnd, EXTENDED_STYLE) & TOPMOST_STYLE) != 0;
		}

		static int style(long hwnd, int index) throws Throwable {
			load();
			return (int) windowLong.invokeExact(MemorySegment.ofAddress(hwnd), index);
		}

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

		static boolean setWindowPos(long hwnd, long after) throws Throwable {
			load();
			int done = (int) setWindowPos.invokeExact(MemorySegment.ofAddress(hwnd), MemorySegment.ofAddress(after), 0, 0, 0, 0, FLAGS);
			return done != 0;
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
			windowLong = linker.downcallHandle(user32.find("GetWindowLongW").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
			setWindowPos = linker.downcallHandle(user32.find("SetWindowPos").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
							ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
		}
		//?} else {
		/*private interface Api extends com.sun.jna.Library {
			Pointer GetForegroundWindow();

			int GetWindowThreadProcessId(Pointer window, IntByReference pid);

			boolean SetWindowPos(Pointer window, Pointer after, int x, int y, int width, int height, int flags);

			int GetWindowLongW(Pointer window, int index);
		}

		private static Api api;

		private static Api api() {
			if (api == null) {
				api = Native.load("user32", Api.class);
			}

			return api;
		}

		static boolean isTopmost(long hwnd) {
			return (style(hwnd, EXTENDED_STYLE) & TOPMOST_STYLE) != 0;
		}

		static int style(long hwnd, int index) {
			return api().GetWindowLongW(new Pointer(hwnd), index);
		}

		static long foregroundWindow() {
			return Pointer.nativeValue(api().GetForegroundWindow());
		}

		static long processOf(long hwnd) {
			IntByReference pid = new IntByReference();
			api().GetWindowThreadProcessId(new Pointer(hwnd), pid);
			return Integer.toUnsignedLong(pid.getValue());
		}

		static boolean setWindowPos(long hwnd, long after) {
			return api().SetWindowPos(new Pointer(hwnd), new Pointer(after), 0, 0, 0, 0, FLAGS);
		}
		*///?}
	}
}
