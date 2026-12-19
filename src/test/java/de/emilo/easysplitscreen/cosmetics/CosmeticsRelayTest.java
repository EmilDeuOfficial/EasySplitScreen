package de.emilo.easysplitscreen.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.emilo.easysplitscreen.cosmetics.CosmeticsRelay.Out;
import de.emilo.easysplitscreen.cosmetics.CosmeticsRelay.Remove;
import de.emilo.easysplitscreen.cosmetics.CosmeticsRelay.User;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CosmeticsRelayTest {
	private static final UUID HOST = new UUID(0, 1);
	private static final UUID GUEST = new UUID(0, 2);
	private final CosmeticsRelay relay = new CosmeticsRelay();

	@Test
	void eachSideLearnsAboutTheOther() {
		assertEquals(List.of(), relay.hello(HOST, "gold", "engel", Set.of(HOST)));
		assertEquals(List.of(new Out(HOST, new User(GUEST, "eis", "")), new Out(GUEST, new User(HOST, "gold", "engel"))),
				relay.hello(GUEST, "eis", "", Set.of(HOST, GUEST)));
	}

	@Test
	void ownCapeImagesAreForwardedAndKeptForLaterPlayers() {
		byte[] png = {1, 2, 3};
		relay.hello(HOST, "custom", "", Set.of(HOST));
		assertEquals(List.of(), relay.cape(HOST, png, Set.of(HOST)));

		List<Out> sent = relay.hello(GUEST, "", "", Set.of(HOST, GUEST));

		assertEquals(3, sent.size());
		assertEquals(new Out(GUEST, new CosmeticsRelay.Cape(HOST, png)), sent.get(2));
		assertEquals(List.of(), relay.cape(HOST, new byte[CosmeticsRelay.MAX_CAPE_BYTES + 1], Set.of(HOST, GUEST)));
	}

	@Test
	void leavingPlayersAreRemoved() {
		relay.hello(HOST, "gold", "", Set.of(HOST));
		relay.hello(GUEST, "eis", "", Set.of(HOST, GUEST));

		assertEquals(List.of(new Out(HOST, new Remove(GUEST))), relay.left(GUEST, Set.of(HOST, GUEST)));
		assertEquals(List.of(), relay.left(GUEST, Set.of(HOST)));
	}
}
