package de.emilo.easysplitscreen.guest;

/** State shared between the client code and the login mixins. */
public final class GuestAccess {
	/** Environment variable that hands the join ticket to the guest process. */
	public static final String TICKET_ENV = "EASYSPLIT_TICKET";

	/** Tickets issued by this process while it hosts. */
	public static final JoinTickets TICKETS = new JoinTickets();

	private static final String OWN_TICKET = System.getenv(TICKET_ENV);

	/** Name of the guest of the running session; other logins must not use it. */
	private static volatile String guestName;
	private static volatile boolean loopbackOnly;

	private GuestAccess() {
	}

	/** The ticket of this process if it was started as a guest, otherwise null. */
	public static String ownTicket() {
		return OWN_TICKET;
	}

	public static String guestName() {
		return guestName;
	}

	public static void setGuestName(String name) {
		guestName = name;
	}

	public static boolean loopbackOnly() {
		return loopbackOnly;
	}

	public static void setLoopbackOnly(boolean value) {
		loopbackOnly = value;
	}
}
