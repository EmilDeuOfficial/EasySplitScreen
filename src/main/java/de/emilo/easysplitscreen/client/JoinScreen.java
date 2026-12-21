package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.PlayerNames;
import java.util.Map;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The name picker, opened from the pause menu, by command and when a controller opens the pause menu. */
final class JoinScreen extends Screen {
	private static final int WIDTH = 200;

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 24, 28);

	/** The controller of the joining player, null if they join by mouse. */
	private final String pad;

	JoinScreen(String pad) {
		super(Component.translatable("easysplitscreen.lobby.title"));
		this.pad = pad;
	}

	@Override
	protected void init() {
		layout.addTitleHeader(title, font);
		LinearLayout rows = layout.addToContents(LinearLayout.vertical().spacing(2));

		for (String name : Settings.get().profiles().stream().limit(5).toList()) {
			rows.addChild(Button.builder(Component.literal(name), button -> join(name)).width(WIDTH).build());
		}

		EditBox box = new EditBox(font, WIDTH, 20, Component.translatable("easysplitscreen.lobby.new"));
		box.setMaxLength(16);
		box.setHint(Component.translatable("easysplitscreen.lobby.new"));
		rows.addChild(box);

		Button create = rows.addChild(Button.builder(Component.translatable("easysplitscreen.lobby.join_new"),
				button -> join(box.getValue())).width(WIDTH).build());
		create.active = false;
		box.setResponder(value -> create.active = PlayerNames.isValid(value));

		layout.addToFooter(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).width(WIDTH).build());
		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	void join(String name) {
		ScreenAccess.set(minecraft, null);
		HostSession.join(minecraft, name, pad != null ? pad : Lobby.freePad(), Map.of(), null);
	}

	@Override
	protected void repositionElements() {
		layout.arrangeElements();
	}
}
