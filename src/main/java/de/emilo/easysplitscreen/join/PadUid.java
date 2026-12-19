package de.emilo.easysplitscreen.join;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;

/**
 * Controller identifiers built the way Controlify builds them, so that a controller seen by this mod
 * can be named in Controlify's settings. Same in every process on the same computer.
 */
public final class PadUid {
	private PadUid() {
	}

	public static String of(int vendor, int product, String serial) {
		try {
			MessageDigest md5 = MessageDigest.getInstance("MD5");

			if (vendor != 0 && product != 0) {
				md5.update(new byte[] {(byte) (vendor >> 8), (byte) vendor, (byte) (product >> 8), (byte) product});
			}

			if (serial != null) {
				md5.update(serial.getBytes(StandardCharsets.UTF_8));
			}

			return HexFormat.of().formatHex(md5.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Identical controllers without a serial number get a running suffix. */
	public static String unique(String uid, Collection<String> used) {
		String candidate = uid;

		for (int suffix = 1; used.contains(candidate); suffix++) {
			candidate = uid + "-" + suffix;
		}

		return candidate;
	}
}
