package de.emilo.easysplitscreen.guest;

/** Added to network connections by a mixin to carry the ticket from handshake to login. */
public interface TicketHolder {
	String easysplitscreen$ticket();

	void easysplitscreen$setTicket(String ticket);
}
