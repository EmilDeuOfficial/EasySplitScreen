package de.emilo.easysplitscreen.mixin;

import de.emilo.easysplitscreen.guest.GuestAccess;
import de.emilo.easysplitscreen.guest.JoinTickets;
import net.minecraft.network.ServerConnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerConnectionDetails.class)
public class ServerConnectionDetailsMixin {
	/** Guest side: present the ticket, but only to a server on this computer. */
	@Inject(method = "hostForIntentPacket", at = @At("RETURN"), cancellable = true)
	private void easysplitscreen$addTicket(CallbackInfoReturnable<String> info) {
		String ticket = GuestAccess.ownTicket();

		if (ticket != null && info.getReturnValue().equals("127.0.0.1")) {
			info.setReturnValue(JoinTickets.addToHost(info.getReturnValue(), ticket));
		}
	}
}
