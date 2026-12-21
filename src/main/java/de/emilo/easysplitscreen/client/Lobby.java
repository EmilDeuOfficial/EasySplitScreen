package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.join.PadRules;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
//? if >=1.21.9 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lets player 2 join like on a console: the menu button of a controller that player 1 does not use opens the
 * name picker. Controlify turns that button into the pause menu, so the pause menu is what is noticed here and
 * replaced. Reading the controllers separately did not work: a second reader loses the controller as soon as
 * Controlify opens it.
 */
final class Lobby {
	private static final int PREPARE_AFTER_TICKS = 20 * 8;
	/** How far back to look for player 1's controller: a press on another one may just have switched it. */
	private static final int SETTLE_TICKS = 10;

	private static final Logger LOGGER = LoggerFactory.getLogger("easysplitscreen");
	/** Development only: a controller id that counts as having opened the pause menu, as a test cannot press a button. */
	private static final String DEV_PAD = FabricLoader.getInstance().isDevelopmentEnvironment()
			? System.getProperty("easysplitscreen.devPausePad") : null;
	private static final Deque<String> RECENT_PADS = new ArrayDeque<>();
	private static String hostPad;
	private static boolean pauseWasOpen;
	private static int worldTicks;
	private static boolean preparedOnce;

	private Lobby() {
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Lobby::tick);
		//? if >=1.21.9 {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("easysplitscreen", "join"),
				//? if >=26.4 {
				Lobby::render);
				//?} else {
				/*(graphics, delta) -> render(graphics));
				*///?}
		//?} else {
		/*HudRenderCallback.EVENT.register((graphics, delta) -> render(graphics));
		*///?}
	}

	/** A controller player 1 is not using, for player 2 when joining by mouse. */
	static String freePad() {
		return PadRules.freePad(hostPad, ControlifyBridge.connected());
	}

	static boolean hostPlaysWithPad() {
		return hostPad != null;
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.getSingleplayerServer() == null || minecraft.player == null) {
			leaveWorld();
			return;
		}

		if (++worldTicks == 1) {
			ControlifyBridge.repairHost();
		}

		boolean pauseOpen = ScreenAccess.current(minecraft) instanceof PauseScreen;

		if (!HostSession.isActive()) {
			if (pauseOpen && !pauseWasOpen) {
				askedToJoin(minecraft);
			} else if (!pauseOpen && !(ScreenAccess.current(minecraft) instanceof JoinScreen)) {
				// Player 1's controller stays the same while a player is joining or playing.
				updateHostPad();
			}
		}

		pauseWasOpen = pauseOpen;

		// Controlify must not let player 2's controller play as player 1.
		if (HostSession.isActive()) {
			ControlifyBridge.pinHost(hostPad);
		} else {
			ControlifyBridge.releaseHost();
		}

		HostSession.tick(minecraft);

		if (worldTicks > PREPARE_AFTER_TICKS && !preparedOnce && wantsPreparedGuest()) {
			preparedOnce = true;
			HostSession.prepare(minecraft);
		}
	}

	/** The pause menu has just opened: a controller of player 2 made it, or player 1 pressed escape. */
	private static void askedToJoin(Minecraft minecraft) {
		if (DEV_PAD == null && !ControlifyBridge.playingWithController()) {
			return;
		}

		String pad = PadRules.joiningPad(hostPad, DEV_PAD != null ? DEV_PAD : ControlifyBridge.currentPad());

		if (pad != null) {
			LOGGER.info("Controller {} asks to join", pad);
			ScreenAccess.set(minecraft, new JoinScreen(pad));
		}
	}

	private static void updateHostPad() {
		RECENT_PADS.addLast(String.valueOf(ControlifyBridge.currentPad()));

		if (RECENT_PADS.size() > SETTLE_TICKS) {
			RECENT_PADS.removeFirst();
		}

		boolean controller = Settings.get().playerOne() == SplitConfig.PlayerOne.CONTROLLER;
		hostPad = PadRules.hostPad(controller, RECENT_PADS.getFirst(), ControlifyBridge.connected());
	}

	private static boolean wantsPreparedGuest() {
		SplitConfig.Prepare prepare = Settings.get().prepare();
		return prepare == SplitConfig.Prepare.ALWAYS || (prepare == SplitConfig.Prepare.AUTO && freePad() != null);
	}

	private static void leaveWorld() {
		if (worldTicks == 0) {
			return;
		}

		worldTicks = 0;
		preparedOnce = false;
		pauseWasOpen = false;
		hostPad = null;
		RECENT_PADS.clear();
		ControlifyBridge.releaseHost();
	}

	//? if >=26.1 {
	private static void render(GuiGraphicsExtractor graphics) {
	//?} else {
	/*private static void render(GuiGraphics graphics) {
	*///?}
		if (!HostSession.isJoining()) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		String text = Component.translatable("easysplitscreen.lobby.joining", Settings.get().guestName(),
				HostSession.joiningSeconds()).getString();
		panel(graphics, font, (graphics.guiWidth() - font.width(text)) / 2 - 6, 8, font.width(text) + 12, 16);
		text(graphics, font, text, (graphics.guiWidth() - font.width(text)) / 2, 12, 0xFFFFFFFF);
	}

	//? if >=26.1 {
	private static void panel(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height) {
	//?} else {
	/*private static void panel(GuiGraphics graphics, Font font, int x, int y, int width, int height) {
	*///?}
		graphics.fill(x, y, x + width, y + height, 0xE0101018);
		outline(graphics, x, y, width, height, 0xFF4A6FA5);
	}

	//? if >=26.1 {
	private static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x, y, color);
	}
	//?} else {
	/*private static void text(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
		graphics.drawString(font, text, x, y, color);
	}
	*///?}

	//? if >=26.1 {
	private static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
		graphics.outline(x, y, width, height, color);
	}
	//?} else if >=1.21.11 {
	/*private static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		graphics.renderOutline(x, y, width, height, color);
	}
	*///?} else if >=1.21.9 {
	/*private static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		graphics.submitOutline(x, y, width, height, color);
	}
	*///?} else {
	/*private static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		graphics.renderOutline(x, y, width, height, color);
	}
	*///?}
}
