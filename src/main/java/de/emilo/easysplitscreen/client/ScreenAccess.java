package de.emilo.easysplitscreen.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.ToastManager;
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

	static ToastManager toasts(Minecraft minecraft) {
		//? if >=26.2 {
		return minecraft.gui.toastManager();
		//?} else {
		/*return minecraft.getToastManager();
		*///?}
	}
}
