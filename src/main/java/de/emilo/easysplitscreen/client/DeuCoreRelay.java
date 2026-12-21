package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.cosmetics.CosmeticsRelay;
import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/**
 * Lets the players see each other's DeuClient capes, wings and logo. DeuCore's online service needs
 * an account, which the guest does not have, but DeuCore also sends the same data to the game
 * server. This relays it in the player's own world. DeuCore is optional and not on the compile
 * path, so its messages are reached by name.
 */
final class DeuCoreRelay {
	private static final String NETWORK = "eu.deusmp.deucore.net.DeuNetwork$";

	private static final CosmeticsRelay RELAY = new CosmeticsRelay();
	private static boolean registered;
	private static Constructor<?> user;
	private static Constructor<?> cape;
	private static Constructor<?> remove;

	private DeuCoreRelay() {
	}

	static void init() {
		if (!FabricLoader.getInstance().isModLoaded("deucore")) {
			return;
		}

		// DeuCore declares its messages while the mods load; by now all of them have.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			RELAY.clear();
			register();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				send(server, RELAY.left(Profiles.id(handler.getOwner()), online(server))));
	}

	private static void register() {
		if (registered) {
			return;
		}

		registered = true;

		try {
			CustomPacketPayload.Type<CustomPacketPayload> hello = type("Hello");
			CustomPacketPayload.Type<CustomPacketPayload> upload = type("CapeUpload");
			user = payload("User").getConstructor(UUID.class, String.class, String.class);
			cape = payload("CapeData").getConstructor(UUID.class, byte[].class);
			remove = payload("Remove").getConstructor(UUID.class);

			ServerPlayNetworking.registerGlobalReceiver(hello, (message, context) -> send(context.server(),
					RELAY.hello(uuidOf(context.player()), (String) read(message, "cape"), (String) read(message, "wings"),
							online(context.server()))));
			ServerPlayNetworking.registerGlobalReceiver(upload, (message, context) -> send(context.server(),
					RELAY.cape(uuidOf(context.player()), (byte[]) read(message, "png"), online(context.server()))));
		} catch (ReflectiveOperationException | RuntimeException e) {
			LoggerFactory.getLogger("easysplitscreen").warn("Cannot share DeuCore cosmetics", e);
		}
	}

	/** Reads the id by name: some 26.1 builds of Fabric API leave a class off the compile path that javac would need to look at. */
	static UUID uuidOf(Object player) {
		try {
			return (UUID) player.getClass().getMethod("getUUID").invoke(player);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Class<?> payload(String name) throws ClassNotFoundException {
		return Class.forName(NETWORK + name, true, DeuCoreRelay.class.getClassLoader());
	}

	@SuppressWarnings("unchecked")
	private static CustomPacketPayload.Type<CustomPacketPayload> type(String name) throws ReflectiveOperationException {
		return (CustomPacketPayload.Type<CustomPacketPayload>) payload(name).getField("TYPE").get(null);
	}

	private static Object read(CustomPacketPayload message, String name) {
		try {
			return message.getClass().getMethod(name).invoke(message);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Set<UUID> online(MinecraftServer server) {
		return server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).collect(Collectors.toSet());
	}

	private static void send(MinecraftServer server, List<CosmeticsRelay.Out> messages) {
		for (CosmeticsRelay.Out out : messages) {
			ServerPlayer player = server.getPlayerList().getPlayer(out.to());

			if (player == null) {
				continue;
			}

			try {
				CustomPacketPayload packet = (CustomPacketPayload) switch (out.message()) {
					case CosmeticsRelay.User m -> user.newInstance(m.player(), m.cape(), m.wings());
					case CosmeticsRelay.Cape m -> cape.newInstance(m.player(), m.png());
					case CosmeticsRelay.Remove m -> remove.newInstance(m.player());
				};

				if (ServerPlayNetworking.canSend(player, packet.type())) {
					ServerPlayNetworking.send(player, packet);
				}
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
