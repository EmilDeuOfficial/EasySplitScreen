package de.emilo.easysplitscreen.join;

import de.emilo.easysplitscreen.guest.PlayerNames;
import java.util.List;
import java.util.Locale;

/** The name picker of the joining player, driven by controller buttons. */
public final class JoinMenu {
	public enum Key {
		UP, DOWN, LEFT, RIGHT, CONFIRM, BACK, DELETE, SHIFT, START
	}

	/** The menu is done. A null name means the player cancelled. */
	public record Result(String name) {
	}

	public static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_";
	public static final int COLUMNS = 10;

	private final List<String> profiles;
	private final StringBuilder typed = new StringBuilder();
	private int index;
	private int letter;
	private boolean typing;
	private boolean lowerCase;

	public JoinMenu(List<String> profiles) {
		this.profiles = List.copyOf(profiles);
	}

	public List<String> profiles() {
		return profiles;
	}

	/** Selected line: a profile, or {@code profiles().size()} for a new name. */
	public int index() {
		return index;
	}

	public boolean typing() {
		return typing;
	}

	public String typed() {
		return typed.toString();
	}

	public int letter() {
		return letter;
	}

	public String letters() {
		return lowerCase ? LETTERS.toLowerCase(Locale.ROOT) : LETTERS;
	}

	/** Returns null while the menu stays open. */
	public Result press(Key key) {
		return typing ? pressKeyboard(key) : pressList(key);
	}

	private Result pressList(Key key) {
		int lines = profiles.size() + 1;

		switch (key) {
			case UP -> index = (index + lines - 1) % lines;
			case DOWN -> index = (index + 1) % lines;
			case CONFIRM, START -> {
				if (index < profiles.size()) {
					return new Result(profiles.get(index));
				}

				typing = true;
				typed.setLength(0);
				letter = 0;
			}
			case BACK -> {
				return new Result(null);
			}
			default -> {
			}
		}

		return null;
	}

	private Result pressKeyboard(Key key) {
		switch (key) {
			case LEFT -> letter = Math.floorMod(letter - 1, LETTERS.length());
			case RIGHT -> letter = (letter + 1) % LETTERS.length();
			case UP -> letter = letter >= COLUMNS ? letter - COLUMNS : letter;
			case DOWN -> letter = Math.min(letter + COLUMNS, LETTERS.length() - 1);
			case CONFIRM -> {
				if (typed.length() < 16) {
					typed.append(letters().charAt(letter));
				}
			}
			case DELETE -> {
				if (!typed.isEmpty()) {
					typed.setLength(typed.length() - 1);
				}
			}
			case SHIFT -> lowerCase = !lowerCase;
			case BACK -> typing = false;
			case START -> {
				if (PlayerNames.isValid(typed())) {
					return new Result(typed());
				}
			}
		}

		return null;
	}
}
