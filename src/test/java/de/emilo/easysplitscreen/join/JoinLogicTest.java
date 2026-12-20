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
	void controllerHandedOverLaterSurvivesTheWire() {
		assertEquals("f00d-1", JoinOrder.parsePad(JoinOrder.padLine("f00d-1")));
		assertNull(JoinOrder.parsePad("PAD"));
		assertNull(JoinOrder.parsePad(new JoinOrder(1, "t", new ScreenArea(0, 0, 1, 1), 60, null, "w").line()));
		assertNull(JoinOrder.parse(JoinOrder.padLine("f00d-1")));
	}

	@Test
	void withoutControllerSupportEveryControllerCanJoin() {
		PadOwner owner = new PadOwner();
		assertEquals(PadOwner.Press.HOST, owner.press("one", false, false));
		assertEquals(PadOwner.Press.JOIN, owner.press("one", true, false));
		assertNull(owner.hostPad());
	}

	@Test
	void startOnAnotherControllerJoins() {
		PadOwner owner = new PadOwner();
		assertEquals(PadOwner.Press.HOST, owner.press("one", false, true));
		assertEquals(PadOwner.Press.HOST, owner.press("one", true, true));
		assertEquals(PadOwner.Press.JOIN, owner.press("two", true, true));
		assertEquals("one", owner.hostPad());
	}

	@Test
	void startOnAnUntouchedControllerJoins() {
		PadOwner owner = new PadOwner();
		assertEquals(PadOwner.Press.JOIN, owner.press("one", true, true));
		assertNull(owner.hostPad());
	}

	@Test
	void walkingWithTheKeyboardGivesTheControllerFree() {
		PadOwner owner = new PadOwner();
		owner.press("one", false, true);
		owner.keyboardUsed();
		assertNull(owner.hostPad());
		assertEquals(PadOwner.Press.JOIN, owner.press("one", true, true));
	}

	@Test
	void uidMatchesControlifyScheme() {
		// MD5 of the bytes 05 4c 0c e6 followed by the serial "aa-bb".
		assertEquals("524df3dcd0e4228a27bf159f32d2c42b", PadUid.of(0x054c, 0x0ce6, "aa-bb"));
		// MD5 of the four bytes 00 01 00 02.
		assertEquals("7879d0a53b1a7603bd1056e269ed2d69", PadUid.of(1, 2, null));
		assertEquals("x-1", PadUid.unique("x", List.of("x")));
		assertEquals("x-2", PadUid.unique("x", List.of("x", "x-1")));
		assertEquals("y", PadUid.unique("y", List.of("x")));
	}

	@Test
	void menuPicksAProfile() {
		JoinMenu menu = new JoinMenu(List.of("Anna", "Ben"));
		assertNull(menu.press(JoinMenu.Key.DOWN));
		assertEquals(new JoinMenu.Result("Ben"), menu.press(JoinMenu.Key.CONFIRM));
	}

	@Test
	void menuTypesANewName() {
		JoinMenu menu = new JoinMenu(List.of("Anna"));
		menu.press(JoinMenu.Key.DOWN);
		assertNull(menu.press(JoinMenu.Key.CONFIRM));
		assertEquals(true, menu.typing());

		menu.press(JoinMenu.Key.CONFIRM);
		menu.press(JoinMenu.Key.RIGHT);
		menu.press(JoinMenu.Key.CONFIRM);
		assertNull(menu.press(JoinMenu.Key.START));
		menu.press(JoinMenu.Key.SHIFT);
		menu.press(JoinMenu.Key.CONFIRM);
		menu.press(JoinMenu.Key.CONFIRM);
		menu.press(JoinMenu.Key.DELETE);

		assertEquals("ABb", menu.typed());
		assertEquals(new JoinMenu.Result("ABb"), menu.press(JoinMenu.Key.START));
	}

	@Test
	void backLeavesKeyboardThenMenu() {
		JoinMenu menu = new JoinMenu(List.of());
		menu.press(JoinMenu.Key.CONFIRM);
		assertNull(menu.press(JoinMenu.Key.BACK));
		assertEquals(false, menu.typing());
		assertEquals(new JoinMenu.Result(null), menu.press(JoinMenu.Key.BACK));
	}
}
