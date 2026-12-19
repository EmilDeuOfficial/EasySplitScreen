package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import org.junit.jupiter.api.Test;

class JoinTicketsTest {
	private static final SocketAddress LOOPBACK = new InetSocketAddress(InetAddress.getLoopbackAddress(), 50000);
	private static final SocketAddress LAN = new InetSocketAddress("192.168.1.20", 50000);

	private final JoinTickets tickets = new JoinTickets();

	@Test
	void tokenIsLongAndUnique() {
		String a = tickets.issue("Player2");
		String b = tickets.issue("Player3");
		assertTrue(a.length() >= 32, a);
		assertNotEquals(a, b);
	}

	@Test
	void redeemsOnce() {
		String token = tickets.issue("Player2");
		assertTrue(tickets.redeem(token, "Player2", LOOPBACK));
		assertFalse(tickets.redeem(token, "Player2", LOOPBACK));
	}

	@Test
	void refusesRemoteAddress() {
		String token = tickets.issue("Player2");
		assertFalse(tickets.redeem(token, "Player2", LAN));
		assertFalse(tickets.redeem(token, "Player2", null));
	}

	@Test
	void refusesOtherNameAndUnknownToken() {
		String token = tickets.issue("Player2");
		assertFalse(tickets.redeem(token, "Host", LOOPBACK));
		assertFalse(tickets.redeem("nope", "Player2", LOOPBACK));
		assertFalse(tickets.redeem(null, "Player2", LOOPBACK));
	}

	@Test
	void reissueAndRevokeInvalidateOldToken() {
		String old = tickets.issue("Player2");
		String fresh = tickets.issue("Player2");
		assertFalse(tickets.redeem(old, "Player2", LOOPBACK));
		tickets.revoke("Player2");
		assertFalse(tickets.redeem(fresh, "Player2", LOOPBACK));
	}

	@Test
	void handshakeHostCarriesToken() {
		String host = JoinTickets.addToHost("127.0.0.1", "abc123");
		assertEquals("abc123", JoinTickets.tokenFromHost(host));
		assertEquals(null, JoinTickets.tokenFromHost("127.0.0.1"));
		assertEquals(null, JoinTickets.tokenFromHost(null));
	}
}
