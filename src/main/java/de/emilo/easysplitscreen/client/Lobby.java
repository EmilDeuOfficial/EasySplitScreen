package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.join.JoinMenu;
import de.emilo.easysplitscreen.join.PadRules;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
 * Lets player 2 join like on a console: the start button of a free controller opens a name picker on
 * top of player 1's game, which keeps running.
 */
final class Lobby {
	private static final int PREPARE_AFTER_TICKS = 20 * 8;
	/** How far back to look for player 1's controller: a press on another one may just have switched it. */
	private static final int SETTLE_TICKS = 10;

	private static final Logger LOGGER = LoggerFactory.getLogger("easysplitscreen");
	private static final Deque<String> RECENT_PADS = new ArrayDeque<>();
	private static String hostPad;
	private static JoinMenu menu;
	private static String joiningPad;
	private static int menuTicks;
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
		return PadRules.freePad(hostPad, Pads.connected());
	}

	static boolean hostPlaysWithPad() {
		return hostPad != null;
	}

	private static void tick(Minecraft minecraft) {
		List<Pads.Press> presses = Pads.poll();

		if (minecraft.getSingleplayerServer() == null || minecraft.player == null) {
			leaveWorld();
			return;
		}

		if (++worldTicks == 1) {
			ControlifyBridge.repairHost();
		}

		// Player 1's controller stays the same while a player is joining or playing.
		if (menu == null && !HostSession.isActive()) {
			updateHostPad();
		}

		for (Pads.Press press : presses) {
			handle(minecraft, press);
		}

		// Controlify must not let player 2's controller play as player 1.
		if (menu != null || HostSession.isActive()) {
			ControlifyBridge.pinHost(hostPad);
		} else {
			ControlifyBridge.releaseHost();
		}

		// The same button press may have opened player 1's pause menu just before.
		if (menu != null && ++menuTicks < 10 && ScreenAccess.current(minecraft) instanceof PauseScreen) {
			ScreenAccess.set(minecraft, null);
		}

		HostSession.tick(minecraft);

		if (worldTicks > PREPARE_AFTER_TICKS && !preparedOnce && wantsPreparedGuest()) {
			preparedOnce = true;
			HostSession.prepare(minecraft);
		}
	}

	private static void updateHostPad() {
		RECENT_PADS.addLast(String.valueOf(ControlifyBridge.currentPad()));

		if (RECENT_PADS.size() > SETTLE_TICKS) {
			RECENT_PADS.removeFirst();
		}

		boolean controller = Settings.get().playerOne() == SplitConfig.PlayerOne.CONTROLLER;
		hostPad = PadRules.hostPad(controller, RECENT_PADS.getFirst(), Pads.connected());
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
		menu = null;
		hostPad = null;
		RECENT_PADS.clear();
		ControlifyBridge.releaseHost();
	}

	private static void handle(Minecraft minecraft, Pads.Press press) {
		if (menu != null) {
			if (press.pad().equals(joiningPad) && press.key() != null) {
				JoinMenu.Result result = menu.press(press.key());

				if (result != null) {
					menu = null;

					if (result.name() != null) {
						HostSession.join(minecraft, result.name(), joiningPad, Map.of(), null);
					}
				}
			}
		} else if (press.key() == JoinMenu.Key.START && !press.pad().equals(hostPad) && !HostSession.isActive()) {
			LOGGER.info("Controller {} asks to join", press.pad());
			joiningPad = press.pad();
			menu = new JoinMenu(Settings.get().profiles());
			menuTicks = 0;
			ScreenAccess.set(minecraft, null);
		}
	}

	//? if >=26.1 {
	private static void render(GuiGraphicsExtractor graphics) {
	//?} else {
	/*private static void render(GuiGraphics graphics) {
	*///?}
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;

		if (menu == null) {
			if (HostSession.isJoining()) {
				String text = Component.translatable("easysplitscreen.lobby.joining", Settings.get().guestName(),
						HostSession.joiningSeconds()).getString();
				panel(graphics, font, (graphics.guiWidth() - font.width(text)) / 2 - 6, 8, font.width(text) + 12, 16);
				text(graphics, font, text, (graphics.guiWidth() - font.width(text)) / 2, 12, 0xFFFFFFFF);
			}

			return;
		}

		int width = 220;
		int height = menu.typing() ? 108 : 40 + (menu.profiles().size() + 1) * 12;
		int x = (graphics.guiWidth() - width) / 2;
		int y = (graphics.guiHeight() - height) / 2;

		panel(graphics, font, x, y, width, height);
		text(graphics, font, Component.translatable("easysplitscreen.lobby.title").getString(), x + 8, y + 6, 0xFFFFD84D);

		if (menu.typing()) {
			renderKeyboard(graphics, font, x, y);
		} else {
			for (int line = 0; line <= menu.profiles().size(); line++) {
				String text = line < menu.profiles().size()
						? menu.profiles().get(line) : Component.translatable("easysplitscreen.lobby.new").getString();
				int top = y + 20 + line * 12;

				if (line == menu.index()) {
					graphics.fill(x + 4, top - 2, x + width - 4, top + 10, 0xFF4A6FA5);
				}

				text(graphics, font, text, x + 8, top, 0xFFFFFFFF);
			}
		}

		text(graphics, font, Component.translatable(menu.typing() ? "easysplitscreen.lobby.keys" : "easysplitscreen.lobby.choose")
				.getString(), x + 8, y + height - 12, 0xFFAAAAAA);
	}

	//? if >=26.1 {
	private static void renderKeyboard(GuiGraphicsExtractor graphics, Font font, int x, int y) {
	//?} else {
	/*private static void renderKeyboard(GuiGraphics graphics, Font font, int x, int y) {
	*///?}
		text(graphics, font, menu.typed() + "_", x + 8, y + 20, 0xFFFFFFFF);
		String letters = menu.letters();

		for (int i = 0; i < letters.length(); i++) {
			int left = x + 10 + i % JoinMenu.COLUMNS * 20;
			int top = y + 36 + i / JoinMenu.COLUMNS * 13;

			if (i == menu.letter()) {
				graphics.fill(left - 4, top - 2, left + 10, top + 10, 0xFF4A6FA5);
			}

			text(graphics, font, String.valueOf(letters.charAt(i)), left, top, 0xFFFFFFFF);
		}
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
