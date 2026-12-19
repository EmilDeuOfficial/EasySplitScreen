package de.emilo.easysplitscreen.guest;

/** How the two windows share a screen. The host gets the left or top part. */
public enum SplitLayout {
	SIDE_BY_SIDE,
	STACKED;

	public ScreenArea host(ScreenArea screen) {
		return this == SIDE_BY_SIDE
				? new ScreenArea(screen.x(), screen.y(), screen.width() / 2, screen.height())
				: new ScreenArea(screen.x(), screen.y(), screen.width(), screen.height() / 2);
	}

	public ScreenArea guest(ScreenArea screen) {
		ScreenArea host = host(screen);
		return this == SIDE_BY_SIDE
				? new ScreenArea(screen.x() + host.width(), screen.y(), screen.width() - host.width(), screen.height())
				: new ScreenArea(screen.x(), screen.y() + host.height(), screen.width(), screen.height() - host.height());
	}
}
