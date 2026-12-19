package de.emilo.easysplitscreen.guest;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One-time tickets that let a guest started by this mod join without account verification.
 * A ticket is bound to one player name and only works over loopback.
 */
public final class JoinTickets {
	private static final String MARKER = "\0esc:";

	private final SecureRandom random = new SecureRandom();
	private final Map<String, String> tokenByName = new ConcurrentHashMap<>();

	public String issue(String name) {
		byte[] bytes = new byte[24];
		random.nextBytes(bytes);
		String token = HexFormat.of().formatHex(bytes);
		tokenByName.put(name, token);
		return token;
	}

	public void revoke(String name) {
		tokenByName.remove(name);
	}

	/** Returns true exactly once for a matching token, name and loopback address. */
	public boolean redeem(String token, String name, SocketAddress remote) {
		if (token == null || name == null || !(remote instanceof InetSocketAddress inet)
				|| inet.getAddress() == null || !inet.getAddress().isLoopbackAddress()) {
			return false;
		}

		String expected = tokenByName.get(name);

		if (expected == null || !MessageDigest.isEqual(
				expected.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
			return false;
		}

		return tokenByName.remove(name, expected);
	}

	/** Appends the token to the host name sent in the handshake packet. */
	public static String addToHost(String host, String token) {
		return host + MARKER + token;
	}

	public static String tokenFromHost(String host) {
		if (host == null) {
			return null;
		}

		int index = host.indexOf(MARKER);
		return index < 0 ? null : host.substring(index + MARKER.length());
	}
}
