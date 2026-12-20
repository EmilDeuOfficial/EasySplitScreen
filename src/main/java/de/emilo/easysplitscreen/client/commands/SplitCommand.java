package de.emilo.easysplitscreen.client.commands;

import com.mojang.brigadier.Command;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.network.chat.Component;

/** {@code /splitscreen on|off|status|reload}, with the short form {@code /ess}. Client side only. */
public final class SplitCommand {
	private SplitCommand() {
	}

	/**
	 * @param start starts the split screen, returns false if the player is not in an own world
	 * @param stop stops it, returns false if it was not running
	 * @param status lines describing the current state
	 * @param reload reads the settings file again
	 */
	public static void register(BooleanSupplier start, BooleanSupplier stop, Supplier<List<Component>> status, Runnable reload) {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			for (String name : new String[] {"splitscreen", "ess"}) {
				dispatcher.register(ClientCommands.literal(name)
						.then(ClientCommands.literal("on").executes(context -> {
							if (!start.getAsBoolean()) {
								context.getSource().sendError(Component.translatable("easysplitscreen.command.cannot_start"));
								return 0;
							}

							return Command.SINGLE_SUCCESS;
						}))
						.then(ClientCommands.literal("off").executes(context -> {
							if (!stop.getAsBoolean()) {
								context.getSource().sendError(Component.translatable("easysplitscreen.command.not_running"));
								return 0;
							}

							return Command.SINGLE_SUCCESS;
						}))
						.then(ClientCommands.literal("status").executes(context -> {
							status.get().forEach(context.getSource()::sendFeedback);
							return Command.SINGLE_SUCCESS;
						}))
						.then(ClientCommands.literal("reload").executes(context -> {
							reload.run();
							context.getSource().sendFeedback(Component.translatable("easysplitscreen.command.reloaded"));
							return Command.SINGLE_SUCCESS;
						})));
			}
		});
	}
}
