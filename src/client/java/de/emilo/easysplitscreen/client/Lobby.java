package de.emilo.easysplitscreen.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.join.JoinMenu;
import de.emilo.easysplitscreen.join.PadOwner;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
	private static final int KEYBOARD_MEMORY_TICKS = 20 * 30;

	private static final Logger LOGGER = LoggerFactory.getLogger("easysplitscreen");
	private static final PadOwner OWNER = new PadOwner();
	private static JoinMenu menu;
	private static String joiningPad;
	private static int menuTicks;
	private static int worldTicks;
	private static int keyboardTick = -KEYBOARD_MEMORY_TICKS;
	private static boolean preparedOnce;

	private Lobby() {
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Lobby::tick);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("easysplitscreen", "join"),
				Lobby::render);
	}

	/** A controller player 1 is not using, for player 2 when joining by mouse. */
	static String freePad() {
		return Pads.connected().stream().filter(pad -> !pad.equals(OWNER.hostPad())).findFirst().orElse(null);
	}

	static boolean hostPlaysWithPad() {
		return OWNER.hostPad() != null;
	}

	private static void tick(Minecraft minecraft) {
		List<Pads.Press> presses = Pads.poll();

		if (minecraft.getSingleplayerServer() == null || minecraft.player == null) {
			leaveWorld();
			return;
		}

		worldTicks++;

		// Read the keys themselves: Controlify presses the game's key bindings for its controller.
		if (InputConstants.isKeyDown(InputConstants.KEY_W) || InputConstants.isKeyDown(InputConstants.KEY_A)
				|| InputConstants.isKeyDown(InputConstants.KEY_S) || InputConstants.isKeyDown(InputConstants.KEY_D)
				|| InputConstants.isKeyDown(InputConstants.KEY_SPACE)) {
			OWNER.keyboardUsed();
			keyboardTick = worldTicks;
		}

		for (Pads.Press press : presses) {
			handle(minecraft, press);
		}

		// Controlify must not let the second controller play as player 1.
		if (OWNER.hostPad() != null) {
			ControlifyBridge.pinHost(OWNER.hostPad());
		} else if (menu != null || HostSession.isActive()) {
			ControlifyBridge.pinHost(null);
		}

		// The same button press may have opened player 1's pause menu just before.
		if (menu != null && ++menuTicks < 10 && minecraft.gui.screen() instanceof PauseScreen) {
			minecraft.gui.setScreen(null);
		}

		HostSession.tick(minecraft);

		if (worldTicks > PREPARE_AFTER_TICKS && !preparedOnce && wantsPreparedGuest()) {
			preparedOnce = true;
			HostSession.prepare(minecraft);
		}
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
		keyboardTick = -KEYBOARD_MEMORY_TICKS;
		preparedOnce = false;
		menu = null;
		OWNER.reset();
		ControlifyBridge.releaseHost();
	}

	private static void handle(Minecraft minecraft, Pads.Press press) {
		if (press.pad().equals(HostSession.guestPad())) {
			// Player 2's controller never becomes player 1's.
			return;
		}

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
		} else if (OWNER.press(press.pad(), press.key() == JoinMenu.Key.START,
				ControlifyBridge.available() && worldTicks - keyboardTick > KEYBOARD_MEMORY_TICKS) == PadOwner.Press.JOIN
				&& !HostSession.isActive()) {
			LOGGER.info("Controller {} asks to join", press.pad());
			joiningPad = press.pad();
			menu = new JoinMenu(Settings.get().profiles());
			menuTicks = 0;
			minecraft.gui.setScreen(null);
		}
	}

	private static void render(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;

		if (menu == null) {
			if (HostSession.isJoining()) {
				String text = Component.translatable("easysplitscreen.lobby.joining", Settings.get().guestName(),
						HostSession.joiningSeconds()).getString();
				panel(graphics, font, (graphics.guiWidth() - font.width(text)) / 2 - 6, 8, font.width(text) + 12, 16);
				graphics.text(font, text, (graphics.guiWidth() - font.width(text)) / 2, 12, 0xFFFFFFFF);
			}

			return;
		}

		int width = 220;
		int height = menu.typing() ? 108 : 40 + (menu.profiles().size() + 1) * 12;
		int x = (graphics.guiWidth() - width) / 2;
		int y = (graphics.guiHeight() - height) / 2;

		panel(graphics, font, x, y, width, height);
		graphics.text(font, Component.translatable("easysplitscreen.lobby.title").getString(), x + 8, y + 6, 0xFFFFD84D);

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

				graphics.text(font, text, x + 8, top, 0xFFFFFFFF);
			}
		}

		graphics.text(font, Component.translatable(menu.typing() ? "easysplitscreen.lobby.keys" : "easysplitscreen.lobby.choose")
				.getString(), x + 8, y + height - 12, 0xFFAAAAAA);
	}

	private static void renderKeyboard(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, menu.typed() + "_", x + 8, y + 20, 0xFFFFFFFF);
		String letters = menu.letters();

		for (int i = 0; i < letters.length(); i++) {
			int left = x + 10 + i % JoinMenu.COLUMNS * 20;
			int top = y + 36 + i / JoinMenu.COLUMNS * 13;

			if (i == menu.letter()) {
				graphics.fill(left - 4, top - 2, left + 10, top + 10, 0xFF4A6FA5);
			}

			graphics.text(font, String.valueOf(letters.charAt(i)), left, top, 0xFFFFFFFF);
		}
	}

	private static void panel(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, 0xE0101018);
		graphics.outline(x, y, width, height, 0xFF4A6FA5);
	}
}
