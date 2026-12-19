package de.emilo.easysplitscreen.guest;

/** State shared between the client code and the login mixins. */
public final class GuestAccess {
	/** Environment variable that marks a process as a guest started by this mod. */
	public static final String GUEST_ENV = "EASYSPLIT_GUEST";

	/** Tickets issued by this process while it hosts. */
	public static final JoinTickets TICKETS = new JoinTickets();

	private static final boolean IS_GUEST = System.getenv(GUEST_ENV) != null;

	private static volatile String ownTicket;
	/** Name of the guest of the running session; other logins must not use it. */
	private static volatile String guestName;
	private static volatile boolean loopbackOnly;

	private GuestAccess() {
	}

	public static boolean isGuest() {
		return IS_GUEST;
	}

	/** The ticket this guest received from its host, null until it is told to join. */
	public static String ownTicket() {
		return ownTicket;
	}

	public static void setOwnTicket(String ticket) {
		ownTicket = ticket;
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
