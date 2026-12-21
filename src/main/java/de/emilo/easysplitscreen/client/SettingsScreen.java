package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.PlayerNames;
import de.emilo.easysplitscreen.guest.SplitConfig;
import de.emilo.easysplitscreen.guest.SplitLayout;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Settings of the mod, reachable through Mod Menu. */
public class SettingsScreen extends Screen {
	private static final int WIDTH = 220;
	private static final List<Integer> MEMORY_STEPS = List.of(0, 2048, 3072, 4096, 6144, 8192);
	private static final List<Integer> FPS_STEPS = List.of(30, 60, 90, 120, 144, 165, 240, SplitConfig.UNLIMITED_FPS);

	private final Screen parent;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private String name = Settings.get().guestName();

	public SettingsScreen(Screen parent) {
		super(Component.translatable("easysplitscreen.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		layout.addTitleHeader(title, font);
		LinearLayout rows = layout.addToContents(LinearLayout.vertical().spacing(4));

		if (GuestAccess.isGuest()) {
			rows.addChild(new StringWidget(Component.translatable("easysplitscreen.settings.guest"), font));
		} else {
			addOptions(rows);
		}

		layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).width(WIDTH).build());
		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	private void addOptions(LinearLayout rows) {
		SplitConfig config = Settings.get();

		rows.addChild(cycle((SplitLayout value) -> Component.translatable(
						"easysplitscreen.settings.layout." + value.name().toLowerCase(Locale.ROOT)), config.layout())
				.withValues(SplitLayout.STACKED, SplitLayout.SIDE_BY_SIDE)
				.create(0, 0, WIDTH, 20, Component.translatable("easysplitscreen.settings.layout"),
						(button, value) -> Settings.set(Settings.get().withLayout(value))));

		rows.addChild(cycle((SplitConfig.PlayerOne value) -> Component.translatable(
						"easysplitscreen.settings.player_one." + value.name().toLowerCase(Locale.ROOT)), config.playerOne())
				.withValues(SplitConfig.PlayerOne.values())
				.create(0, 0, WIDTH, 20, Component.translatable("easysplitscreen.settings.player_one"),
						(button, value) -> Settings.set(Settings.get().withPlayerOne(value))));

		rows.addChild(new StringWidget(Component.translatable("easysplitscreen.settings.name"), font));
		EditBox box = new EditBox(font, WIDTH, 20, Component.translatable("easysplitscreen.settings.name"));
		box.setMaxLength(16);
		box.setValue(name);
		box.setResponder(value -> {
			// Keeps the last valid name while the player is still typing.
			name = value;
		});
		rows.addChild(box);

		rows.addChild(steps("easysplitscreen.settings.memory", MEMORY_STEPS, config.guestMemoryMb(),
				value -> value == 0 ? Component.translatable("easysplitscreen.settings.auto") : Component.literal(value + " MB"),
				value -> Settings.set(Settings.get().withMemory(value))));

		rows.addChild(steps("easysplitscreen.settings.fps", FPS_STEPS, config.fpsLimit(),
				value -> value == SplitConfig.UNLIMITED_FPS
						? Component.translatable("options.framerateLimit.max") : Component.literal(value.toString()),
				value -> Settings.set(Settings.get().withFpsLimit(value))));

		rows.addChild(cycle((SplitConfig.Prepare value) -> Component.translatable(
						"easysplitscreen.settings.prepare." + value.name().toLowerCase(Locale.ROOT)), config.prepare())
				.withValues(SplitConfig.Prepare.values())
				.create(0, 0, WIDTH, 20, Component.translatable("easysplitscreen.settings.prepare"),
						(button, value) -> Settings.set(Settings.get().withPrepare(value))));
	}

	private static <T> CycleButton.Builder<T> cycle(java.util.function.Function<T, Component> label, T initial) {
		//? if >=1.21.11 {
		return CycleButton.builder(label, initial);
		//?} else {
		/*return CycleButton.builder(label).withInitialValue(initial);
		*///?}
	}

	private static AbstractWidget steps(String key, List<Integer> values, int current,
			java.util.function.Function<Integer, Component> label, java.util.function.Consumer<Integer> onChange) {
		return cycle(label, current)
				.withValues(values)
				.create(0, 0, WIDTH, 20, Component.translatable(key), (button, value) -> onChange.accept(value));
	}

	@Override
	public void removed() {
		if (PlayerNames.isValid(name) && !name.equals(Settings.get().guestName())) {
			Settings.set(Settings.get().withGuest(name));
		}
	}

	@Override
	protected void repositionElements() {
		layout.arrangeElements();
	}

	@Override
	public void onClose() {
		ScreenAccess.set(minecraft, parent);
	}
}
