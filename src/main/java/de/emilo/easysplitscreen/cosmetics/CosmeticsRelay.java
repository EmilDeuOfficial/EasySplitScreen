package de.emilo.easysplitscreen.cosmetics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers what each player wears and says who has to be told. This is what the DeuBridge server
 * plugin does for DeuClient; the world of a single player has no plugin.
 */
public final class CosmeticsRelay {
	public static final int MAX_CAPE_BYTES = 16 * 1024;

	public sealed interface Message {
	}

	public record User(UUID player, String cape, String wings) implements Message {
	}

	public record Cape(UUID player, byte[] png) implements Message {
	}

	public record Remove(UUID player) implements Message {
	}

	public record Out(UUID to, Message message) {
	}

	private static final class Worn {
		private User user;
		private byte[] png;
	}

	private final Map<UUID, Worn> players = new LinkedHashMap<>();

	/** A player says what they wear: tell the others, and tell this player about the others. */
	public List<Out> hello(UUID from, String cape, String wings, Set<UUID> online) {
		Worn worn = players.computeIfAbsent(from, id -> new Worn());
		worn.user = new User(from, cape, wings);
		List<Out> out = new ArrayList<>(toOthers(from, worn.user, online));

		players.forEach((id, other) -> {
			if (!id.equals(from) && online.contains(id)) {
				out.add(new Out(from, other.user));

				if (other.png != null) {
					out.add(new Out(from, new Cape(id, other.png)));
				}
			}
		});

		return out;
	}

	/** A player's own cape image. */
	public List<Out> cape(UUID from, byte[] png, Set<UUID> online) {
		Worn worn = players.get(from);

		if (worn == null || png.length == 0 || png.length > MAX_CAPE_BYTES) {
			return List.of();
		}

		worn.png = png;
		return toOthers(from, new Cape(from, png), online);
	}

	public List<Out> left(UUID who, Set<UUID> online) {
		return players.remove(who) == null ? List.of() : toOthers(who, new Remove(who), online);
	}

	public void clear() {
		players.clear();
	}

	private static List<Out> toOthers(UUID from, Message message, Set<UUID> online) {
		return online.stream().filter(id -> !id.equals(from)).map(id -> new Out(id, message)).toList();
	}
}
