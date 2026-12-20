package de.emilo.easysplitscreen.loader;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Picks the code generation that matches the running Minecraft version.
 * <p>
 * The merged jar holds one relocated copy of the mod per generation (versions whose compiled code
 * is identical share one). {@code generations.properties} maps each built Minecraft version to its
 * generation. This package is never relocated, so every generation shares it.
 */
public final class Generations {
	/** Root package of the mod. Relocated copies live below {@code gen.<id>}. */
	public static final String ROOT = "de.emilo.easysplitscreen";

	private static String active;

	private Generations() {
	}

	/** The generation id for the running game, for example {@code v26_4}. */
	public static synchronized String active() {
		if (active == null) {
			String mc = FabricLoader.getInstance().getModContainer("minecraft")
				.orElseThrow(() -> new IllegalStateException("Minecraft container is missing"))
				.getMetadata().getVersion().getFriendlyString();
			active = pick(load(), mc);
			if (active == null) {
				throw new IllegalStateException("EasySplitScreen has no build for Minecraft " + mc);
			}
		}
		return active;
	}

	/** Fully qualified name of a class of the active generation, given its name below the root package. */
	public static String className(String generation, String relative) {
		return ROOT + ".gen." + generation + "." + relative;
	}

	/** The generation id taken from the package of a relocated mixin, or null for any other package. */
	static String idFromPackage(String pkg) {
		String prefix = ROOT + ".gen.";
		if (pkg == null || !pkg.startsWith(prefix)) {
			return null;
		}
		String rest = pkg.substring(prefix.length());
		int dot = rest.indexOf('.');
		return dot < 0 ? rest : rest.substring(0, dot);
	}

	/**
	 * The generation of the exact version, else the one built for the highest version below it,
	 * else null. A version between two builds therefore runs the older code.
	 */
	static String pick(Map<String, String> table, String mc) {
		String exact = table.get(mc);
		if (exact != null) {
			return exact;
		}
		String best = null;
		String bestVersion = null;
		for (Map.Entry<String, String> entry : table.entrySet()) {
			if (compare(entry.getKey(), mc) <= 0 && (bestVersion == null || compare(entry.getKey(), bestVersion) > 0)) {
				best = entry.getValue();
				bestVersion = entry.getKey();
			}
		}
		return best;
	}

	/** Compares dotted release versions numerically; anything after a dash or plus is ignored. */
	static int compare(String a, String b) {
		String[] left = core(a).split("\\.");
		String[] right = core(b).split("\\.");
		for (int i = 0; i < Math.max(left.length, right.length); i++) {
			int l = i < left.length ? number(left[i]) : 0;
			int r = i < right.length ? number(right[i]) : 0;
			if (l != r) {
				return Integer.compare(l, r);
			}
		}
		return 0;
	}

	private static String core(String version) {
		int end = version.length();
		for (int i = 0; i < version.length(); i++) {
			char c = version.charAt(i);
			if (c == '-' || c == '+') {
				end = i;
				break;
			}
		}
		return version.substring(0, end);
	}

	private static int number(String part) {
		try {
			return Integer.parseInt(part);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static Map<String, String> load() {
		Properties properties = new Properties();
		try (InputStream in = Generations.class.getResourceAsStream("/generations.properties")) {
			if (in == null) {
				throw new IllegalStateException("generations.properties is missing from the jar");
			}
			properties.load(in);
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read generations.properties", e);
		}
		Map<String, String> table = new TreeMap<>();
		for (String key : properties.stringPropertyNames()) {
			table.put(key, properties.getProperty(key));
		}
		return table;
	}
}
