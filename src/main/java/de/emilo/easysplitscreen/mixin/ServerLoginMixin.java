package de.emilo.easysplitscreen.mixin;

import com.mojang.authlib.GameProfile;
import de.emilo.easysplitscreen.client.Profiles;
import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.PlayerNames;
import de.emilo.easysplitscreen.guest.TicketHolder;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginMixin {
	@Shadow
	@Final
	private Connection connection;

	@Shadow
	@Final
	private MinecraftServer server;

	@Shadow
	private String requestedUsername;

	// Renamed in 26.4.
	//? if >=26.4 {
	@Shadow
	private void startOfflineClientVerification(GameProfile profile) {
		throw new AssertionError();
	}
	//?} else {
	/*@Shadow
	private void startClientVerification(GameProfile profile) {
		throw new AssertionError();
	}
	*///?}

	private void easysplitscreen$verify(GameProfile profile) {
		//? if >=26.4 {
		startOfflineClientVerification(profile);
		//?} else {
		/*startClientVerification(profile);
		*///?}
	}

	@Shadow
	public abstract void disconnect(Component reason);

	@Inject(method = "handleHello", at = @At("HEAD"), cancellable = true)
	private void easysplitscreen$checkGuest(ServerboundHelloPacket packet, CallbackInfo info) {
		// The host connects in memory; everything else came over the network.
		if (connection.isMemoryConnection()) {
			return;
		}

		String name = packet.name();
		GameProfile host = server.getSingleplayerProfile();

		// Vanilla skips verification for the host name even on network connections.
		if (host != null && Profiles.name(host).equalsIgnoreCase(name)) {
			disconnect(Component.translatable("multiplayer.disconnect.name_taken"));
			info.cancel();
			return;
		}

		String ticket = ((TicketHolder) connection).easysplitscreen$ticket();

		if (ticket != null && PlayerNames.isValid(name) && server.getPlayerList().getPlayerByName(name) == null
				&& GuestAccess.TICKETS.redeem(ticket, name, connection.getRemoteAddress())) {
			requestedUsername = name;
			easysplitscreen$verify(new GameProfile(PlayerNames.offlineId(name), name));
			info.cancel();
		} else if (name.equalsIgnoreCase(GuestAccess.guestName())) {
			disconnect(Component.translatable("multiplayer.disconnect.name_taken"));
			info.cancel();
		}
	}
}
