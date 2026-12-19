package de.emilo.easysplitscreen.mixin;

import de.emilo.easysplitscreen.guest.TicketHolder;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Connection.class)
public class ConnectionMixin implements TicketHolder {
	@Unique
	private String easysplitscreen$ticket;

	@Override
	public String easysplitscreen$ticket() {
		return easysplitscreen$ticket;
	}

	@Override
	public void easysplitscreen$setTicket(String ticket) {
		easysplitscreen$ticket = ticket;
	}
}
