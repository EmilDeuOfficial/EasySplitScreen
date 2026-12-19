package de.emilo.easysplitscreen.mixin;

import de.emilo.easysplitscreen.guest.JoinTickets;
import de.emilo.easysplitscreen.guest.TicketHolder;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.server.network.ServerHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerHandshakePacketListenerImpl.class)
public class ServerHandshakeMixin {
	@Shadow
	@Final
	private Connection connection;

	@Inject(method = "beginLogin", at = @At("HEAD"))
	private void easysplitscreen$readTicket(ClientIntentionPacket packet, boolean transfer, CallbackInfo info) {
		((TicketHolder) connection).easysplitscreen$setTicket(JoinTickets.tokenFromHost(packet.hostName()));
	}
}
