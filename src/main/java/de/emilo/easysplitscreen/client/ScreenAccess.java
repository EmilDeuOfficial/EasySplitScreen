package de.emilo.easysplitscreen.client;

import net.minecraft.client.Minecraft;
//? if >=1.21.2 {
import net.minecraft.client.gui.components.toasts.ToastManager;
//?} else {
/*import net.minecraft.client.gui.components.toasts.ToastComponent;
*///?}
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;

/** Where Minecraft keeps the open screen. It moved from Minecraft to Gui in 26.2. */
final class ScreenAccess {
	private ScreenAccess() {
	}

	static void set(Minecraft minecraft, Screen screen) {
		//? if >=26.2 {
		minecraft.gui.setScreen(screen);
		//?} else {
		/*minecraft.setScreen(screen);
		*///?}
	}

	static Screen current(Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.screen();
		//?} else {
		/*return minecraft.screen;
		*///?}
	}

	static Overlay overlay(Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.overlay();
		//?} else {
		/*return minecraft.getOverlay();
		*///?}
	}

	//? if >=1.21.2 {
	static ToastManager toasts(Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.toastManager();
		//?} else {
		/*return minecraft.getToastManager();
		*///?}
	}
	//?} else {
	/*static ToastComponent toasts(Minecraft minecraft) {
		return minecraft.getToasts();
	}
	*///?}

	/** Runs the task on the next tick of the render thread. */
	static void later(Minecraft minecraft, Runnable task) {
		//? if >=1.21.2 {
		minecraft.schedule(task);
		//?} else {
		/*minecraft.tell(task);
		*///?}
	}
}
