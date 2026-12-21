package de.emilo.easysplitscreen.client;

import de.emilo.easysplitscreen.cosmetics.Records;
import de.emilo.easysplitscreen.cosmetics.WingShape;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/**
 * Shares wing size and "wings instead of elytra" between the players. DeuCore sends these only to
 * its online service, not to the game server, and the guest cannot use that service. Each client
 * repeats its values, so changes show at once and nothing has to be remembered on the server.
 */
final class DeuCoreWings {
	private static final int CHECK_TICKS = 5;
	private static final int REPEAT_TICKS = 40;

	record Mine(float scale, boolean insteadOfElytra, boolean aura) implements CustomPacketPayload {
		static final Type<Mine> TYPE = new Type<>(Identifier.fromNamespaceAndPath("easysplitscreen", "wings"));
		static final StreamCodec<RegistryFriendlyByteBuf, Mine> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeFloat(p.scale);
					buf.writeBoolean(p.insteadOfElytra);
					buf.writeBoolean(p.aura);
				},
				buf -> new Mine(buf.readFloat(), buf.readBoolean(), buf.readBoolean()));

		@Override
		public Type<Mine> type() {
			return TYPE;
		}
	}

	record Theirs(UUID player, float scale, boolean insteadOfElytra, boolean aura) implements CustomPacketPayload {
		static final Type<Theirs> TYPE = new Type<>(Identifier.fromNamespaceAndPath("easysplitscreen", "wings_of"));
		static final StreamCodec<RegistryFriendlyByteBuf, Theirs> CODEC = StreamCodec.of(
				(buf, p) -> {
					UUIDUtil.STREAM_CODEC.encode(buf, p.player);
					buf.writeFloat(p.scale);
					buf.writeBoolean(p.insteadOfElytra);
					buf.writeBoolean(p.aura);
				},
				buf -> new Theirs(UUIDUtil.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readBoolean(), buf.readBoolean()));

		@Override
		public Type<Theirs> type() {
			return TYPE;
		}
	}

	private static WingShape sent;
	private static int ticks;
	private static boolean broken;

	private DeuCoreWings() {
	}

	static void init() {
		if (!FabricLoader.getInstance().isModLoaded("deucore")) {
			return;
		}

		//? if >=26.1 {
		PayloadTypeRegistry.serverboundPlay().register(Mine.TYPE, Mine.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Theirs.TYPE, Theirs.CODEC);
		//?} else {
		/*PayloadTypeRegistry.playC2S().register(Mine.TYPE, Mine.CODEC);
		PayloadTypeRegistry.playS2C().register(Theirs.TYPE, Theirs.CODEC);
		*///?}

		ServerPlayNetworking.registerGlobalReceiver(Mine.TYPE, (mine, context) -> {
			Theirs theirs = new Theirs(DeuCoreRelay.uuidOf(context.player()), mine.scale(), mine.insteadOfElytra(), mine.aura());

			for (ServerPlayer player : context.server().getPlayerList().getPlayers()) {
				if (player != context.player() && ServerPlayNetworking.canSend(player, Theirs.TYPE)) {
					ServerPlayNetworking.send(player, theirs);
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(Theirs.TYPE, (theirs, context) ->
				apply(theirs.player(), new WingShape(theirs.scale(), theirs.insteadOfElytra(), theirs.aura())));
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> send());
	}

	private static void send() {
		if (broken || ++ticks % CHECK_TICKS != 0 || !ClientPlayNetworking.canSend(Mine.TYPE)) {
			return;
		}

		try {
			Class<?> config = deucore("DeuConfig");
			Object settings = config.getMethod("get").invoke(null);
			WingShape shape = new WingShape(config.getField("wingScale").getFloat(settings),
					config.getField("elytraWings").getBoolean(settings), optional(config, settings, "auraParticles"));

			if (!shape.equals(sent) || ticks % REPEAT_TICKS == 0) {
				sent = shape;
				ClientPlayNetworking.send(new Mine(shape.scale(), shape.insteadOfElytra(), shape.aura()));
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			fail(e);
		}
	}

	/** A setting that older DeuCore versions do not have. */
	private static boolean optional(Class<?> config, Object settings, String name) throws IllegalAccessException {
		try {
			return config.getField(name).getBoolean(settings);
		} catch (NoSuchFieldException e) {
			return false;
		}
	}

	/** Puts the values where DeuCore looks for those of other players. */
	private static void apply(UUID player, WingShape shape) {
		if (broken) {
			return;
		}

		try {
			Class<?> cosmetics = deucore("cosmetics.Cosmetics");
			Class<?> loadout = deucore("cosmetics.Cosmetics$Loadout");
			Class<?> online = deucore("cosmetics.Cosmetics$Online");
			// Cape and wings themselves arrive through DeuCore's own messages, which take precedence.
			Object nothing = Records.create(loadout, Map.of("cape", "", "wings", ""));
			Object theirs = Records.create(online, Map.of("loadout", nothing, "elytraWings", shape.insteadOfElytra(),
					"wingScale", shape.scale(), "aura", shape.aura()));
			cosmetics.getMethod("setOnline", UUID.class, online).invoke(null, player, theirs);
		} catch (ReflectiveOperationException | RuntimeException e) {
			fail(e);
		}
	}

	private static Class<?> deucore(String name) throws ClassNotFoundException {
		return Class.forName("eu.deusmp.deucore." + name, true, DeuCoreWings.class.getClassLoader());
	}

	private static void fail(Exception e) {
		broken = true;
		LoggerFactory.getLogger("easysplitscreen").warn("Cannot share DeuCore wing sizes", e);
	}
}
