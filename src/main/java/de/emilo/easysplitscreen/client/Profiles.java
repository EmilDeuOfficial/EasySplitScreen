package de.emilo.easysplitscreen.client;

import com.mojang.authlib.GameProfile;
import java.util.UUID;

/** Reads a game profile. It became a record with {@code name()} and {@code id()} in Minecraft 1.21.9. */
public final class Profiles {
	private Profiles() {
	}

	public static String name(GameProfile profile) {
		//? if >=1.21.9 {
		return profile.name();
		//?} else {
		/*return profile.getName();
		*///?}
	}

	public static UUID id(GameProfile profile) {
		//? if >=1.21.9 {
		return profile.id();
		//?} else {
		/*return profile.getId();
		*///?}
	}
}
