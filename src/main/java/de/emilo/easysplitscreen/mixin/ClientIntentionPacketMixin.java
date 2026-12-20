package de.emilo.easysplitscreen.mixin;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.JoinTickets;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientIntentionPacket.class)
public class ClientIntentionPacketMixin {
	/** Guest side: present the ticket in the handshake, but only to a server on this computer. */
	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static String easysplitscreen$addTicket(String hostName) {
		String ticket = GuestAccess.ownTicket();
		return ticket != null && "127.0.0.1".equals(hostName) ? JoinTickets.addToHost(hostName, ticket) : hostName;
	}
}
