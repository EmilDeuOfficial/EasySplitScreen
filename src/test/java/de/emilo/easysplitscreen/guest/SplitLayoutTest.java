package de.emilo.easysplitscreen.guest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SplitLayoutTest {
	private static final ScreenArea SCREEN = new ScreenArea(1920, 0, 1921, 1080);

	@Test
	void sideBySideHostLeft() {
		assertEquals(new ScreenArea(1920, 0, 960, 1080), SplitLayout.SIDE_BY_SIDE.host(SCREEN));
		assertEquals(new ScreenArea(2880, 0, 961, 1080), SplitLayout.SIDE_BY_SIDE.guest(SCREEN));
	}

	@Test
	void stackedHostTop() {
		assertEquals(new ScreenArea(1920, 0, 1921, 540), SplitLayout.STACKED.host(SCREEN));
		assertEquals(new ScreenArea(1920, 540, 1921, 540), SplitLayout.STACKED.guest(SCREEN));
	}
}
