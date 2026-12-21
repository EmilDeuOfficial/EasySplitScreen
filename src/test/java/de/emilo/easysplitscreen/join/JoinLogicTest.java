package de.emilo.easysplitscreen.join;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import de.emilo.easysplitscreen.guest.ScreenArea;
import java.util.List;
import org.junit.jupiter.api.Test;

class JoinLogicTest {
	@Test
	void orderSurvivesTheWire() {
		JoinOrder order = new JoinOrder(25565, "abc123", new ScreenArea(0, 540, 1920, 540), 60, "f00d-1", JoinOrder.worldLabel("My World (2)"));
		assertEquals("splitscreen-My_World__2_", order.world());
		assertEquals(order, JoinOrder.parse(order.line()));

		JoinOrder keyboard = new JoinOrder(1, "t", new ScreenArea(-1920, 0, 960, 1080), 144, null, "splitscreen-a");
		assertEquals(keyboard, JoinOrder.parse(keyboard.line()));
		assertNull(JoinOrder.parse("something else"));
		assertNull(JoinOrder.parse("JOIN 1 2"));
	}

	@Test
	void anyControllerSurvivesTheWire() {
		JoinOrder any = new JoinOrder(7, "t", new ScreenArea(0, 540, 1920, 540), 60, JoinOrder.ANY_PAD, "splitscreen-a");
		assertEquals(any, JoinOrder.parse(any.line()));
		assertEquals(JoinOrder.ANY_PAD, JoinOrder.parse(any.line()).pad());
	}

	@Test
	void controllerHandedOverLaterSurvivesTheWire() {
		assertEquals("f00d-1", JoinOrder.parsePad(JoinOrder.padLine("f00d-1")));
		assertNull(JoinOrder.parsePad("PAD"));
		assertNull(JoinOrder.parsePad(new JoinOrder(1, "t", new ScreenArea(0, 0, 1, 1), 60, null, "w").line()));
		assertNull(JoinOrder.parse(JoinOrder.padLine("f00d-1")));
	}

	@Test
	void withKeyboardAndMouseEveryControllerIsPlayerTwos() {
		assertNull(PadRules.hostPad(false, "one", List.of("one")));
		assertEquals("one", PadRules.freePad(null, List.of("one")));
		assertNull(PadRules.freePad(null, List.of()));
	}

	@Test
	void aPlayerOneWithControllerKeepsTheOneTheyUse() {
		assertEquals("two", PadRules.hostPad(true, "two", List.of("one", "two")));
		assertEquals("one", PadRules.hostPad(true, null, List.of("one", "two")));
		assertEquals("one", PadRules.hostPad(true, "gone", List.of("one")));
		assertNull(PadRules.hostPad(true, null, List.of()));
		assertEquals("one", PadRules.freePad("two", List.of("one", "two")));
		assertNull(PadRules.freePad("one", List.of("one")));
	}

	@Test
	void aControllerOpeningThePauseMenuAsksToJoinUnlessItIsPlayerOnes() {
		// Player 1 plays with keyboard and mouse: any controller is player 2's.
		assertEquals("pad", PadRules.joiningPad(null, "pad"));
		assertNull(PadRules.joiningPad(null, null));
		// Player 1 plays with a controller: their own menu button just opens the pause menu.
		assertNull(PadRules.joiningPad("one", "one"));
		assertEquals("two", PadRules.joiningPad("one", "two"));
	}
}
