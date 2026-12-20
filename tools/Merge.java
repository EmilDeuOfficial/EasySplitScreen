import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

/**
 * Merges the per-version jars of one Minecraft family into a single jar.
 * <p>
 * Versions whose compiled code is identical form one generation. Each generation is relocated into
 * {@code de.emilo.easysplitscreen.gen.<id>} and gets its own mixin config; the {@code loader}
 * package stays where it is and picks the generation of the running game.
 * <p>
 * Usage: {@code java -cp asm,asm-commons,asm-tree,gson tools/Merge.java --out <jar> --version <modVersion>
 * <mcVersion>=<jar>...} with the versions in ascending order.
 */
public final class Merge {
	private static final String ROOT = "de/emilo/easysplitscreen/";
	private static final String LOADER = ROOT + "loader/";
	private static final String PLUGIN = "de.emilo.easysplitscreen.loader.GenerationPlugin";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** One built Minecraft version. */
	private record Build(String mc, Map<String, byte[]> entries) {
	}

	/** Versions that share identical code. */
	private static final class Generation {
		final String id;
		final List<Build> builds = new ArrayList<>();

		Generation(String id) {
			this.id = id;
		}

		Build first() {
			return builds.get(0);
		}
	}

	public static void main(String[] args) throws Exception {
		Path out = null;
		String version = null;
		List<String[]> inputs = new ArrayList<>();
		for (int i = 0; i < args.length; i++) {
			switch (args[i]) {
				case "--out" -> out = Path.of(args[++i]);
				case "--version" -> version = args[++i];
				default -> {
					int eq = args[i].indexOf('=');
					if (eq < 0) {
						throw new IllegalArgumentException("Expected <mcVersion>=<jar>, got " + args[i]);
					}
					inputs.add(new String[] {args[i].substring(0, eq), args[i].substring(eq + 1)});
				}
			}
		}
		if (out == null || version == null || inputs.isEmpty()) {
			throw new IllegalArgumentException("Usage: --out <jar> --version <modVersion> <mcVersion>=<jar>...");
		}

		List<Build> builds = new ArrayList<>();
		for (String[] input : inputs) {
			builds.add(new Build(input[0], readJar(Path.of(input[1]))));
		}
		List<Generation> generations = group(builds);

		// The loader package must be byte-identical in every build, otherwise it is not safe to share.
		Map<String, byte[]> loader = loaderClasses(builds.get(0));
		if (loader.isEmpty()) {
			throw new IllegalStateException("The builds hold no loader package");
		}
		for (Build build : builds) {
			if (!sameBytes(loader, loaderClasses(build))) {
				throw new IllegalStateException("Loader classes of " + build.mc + " differ from " + builds.get(0).mc);
			}
		}

		Map<String, byte[]> merged = new TreeMap<>();
		Build template = builds.get(0);

		// Everything that is neither code nor config comes from the first build (assets, license).
		for (Map.Entry<String, byte[]> entry : template.entries.entrySet()) {
			String name = entry.getKey();
			if (!name.startsWith(ROOT) && !isMetadata(name)) {
				merged.put(name, entry.getValue());
			}
		}
		merged.putAll(loader);

		List<String> mixinConfigs = new ArrayList<>();
		for (Generation generation : generations) {
			relocate(generation, merged, mixinConfigs);
		}

		StringBuilder table = new StringBuilder("# Minecraft version to code generation. Written by tools/Merge.java.\n");
		for (Generation generation : generations) {
			for (Build build : generation.builds) {
				table.append(build.mc).append('=').append(generation.id).append('\n');
			}
		}
		merged.put("generations.properties", table.toString().getBytes(StandardCharsets.UTF_8));
		merged.put("fabric.mod.json", modJson(template, version, builds, mixinConfigs).getBytes(StandardCharsets.UTF_8));

		write(out, merged);

		System.out.println("Merged " + builds.size() + " builds into " + generations.size() + " generations: " + out);
		for (Generation generation : generations) {
			StringBuilder line = new StringBuilder("  " + generation.id + " <-");
			generation.builds.forEach(build -> line.append(' ').append(build.mc));
			System.out.println(line);
		}
		System.out.println("  " + merged.size() + " entries, " + Files.size(out) / 1024 + " KB");
	}

	/** Groups the builds, in order, by the hash of their code and mixin configs. */
	private static List<Generation> group(List<Build> builds) throws Exception {
		Map<String, Generation> bySignature = new LinkedHashMap<>();
		for (Build build : builds) {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			for (Map.Entry<String, byte[]> entry : new TreeMap<>(build.entries).entrySet()) {
				String name = entry.getKey();
				boolean code = name.startsWith(ROOT) && !name.startsWith(LOADER);
				if (code || name.endsWith(".mixins.json") || name.endsWith("refmap.json")) {
					digest.update(name.getBytes(StandardCharsets.UTF_8));
					digest.update(entry.getValue());
				}
			}
			String signature = HexFormat.of().formatHex(digest.digest());
			bySignature.computeIfAbsent(signature, key -> new Generation("v" + build.mc.replace('.', '_'))).builds.add(build);
		}
		return new ArrayList<>(bySignature.values());
	}

	/** Copies the code of one generation below {@code gen.<id>} and writes its mixin config. */
	private static void relocate(Generation generation, Map<String, byte[]> merged, List<String> mixinConfigs) throws IOException {
		String prefix = ROOT + "gen/" + generation.id + "/";
		Remapper remapper = new Remapper() {
			@Override
			public String map(String internalName) {
				if (internalName.startsWith(ROOT) && !internalName.startsWith(LOADER)) {
					return prefix + internalName.substring(ROOT.length());
				}
				return internalName;
			}
		};

		Build build = generation.first();
		for (Map.Entry<String, byte[]> entry : build.entries.entrySet()) {
			String name = entry.getKey();
			if (name.startsWith(ROOT) && !name.startsWith(LOADER) && name.endsWith(".class")) {
				ClassReader reader = new ClassReader(entry.getValue());
				ClassWriter writer = new ClassWriter(0);
				reader.accept(new ClassRemapper(writer, remapper), 0);
				merged.put(prefix + name.substring(ROOT.length()), writer.toByteArray());
			}
		}

		for (Map.Entry<String, byte[]> entry : build.entries.entrySet()) {
			String name = entry.getKey();
			if (!name.endsWith(".mixins.json")) {
				continue;
			}
			JsonObject config = JsonParser.parseString(new String(entry.getValue(), StandardCharsets.UTF_8)).getAsJsonObject();
			String pkg = config.get("package").getAsString();
			config.addProperty("package", pkg.replace("de.emilo.easysplitscreen", "de.emilo.easysplitscreen.gen." + generation.id));
			config.addProperty("plugin", PLUGIN);
			if (config.has("refmap")) {
				String refmapName = config.get("refmap").getAsString();
				byte[] refmap = build.entries.get(refmapName);
				if (refmap == null) {
					throw new IllegalStateException("Mixin config " + name + " names a refmap that is not in the jar: " + refmapName);
				}
				String relocatedName = refmapName.replace("refmap.json", generation.id + ".refmap.json");
				config.addProperty("refmap", relocatedName);
				merged.put(relocatedName, relocateRefmap(refmap, prefix).getBytes(StandardCharsets.UTF_8));
			}
			String configName = name.replace(".mixins.json", "." + generation.id + ".mixins.json");
			merged.put(configName, GSON.toJson(config).getBytes(StandardCharsets.UTF_8));
			mixinConfigs.add(configName);
		}
	}

	/** Renames the mixin class keys of a refmap; the mapped targets belong to Minecraft and stay. */
	private static String relocateRefmap(byte[] refmap, String prefix) {
		JsonObject root = JsonParser.parseString(new String(refmap, StandardCharsets.UTF_8)).getAsJsonObject();
		JsonObject result = new JsonObject();
		for (Map.Entry<String, JsonElement> top : root.entrySet()) {
			if (top.getKey().equals("mappings")) {
				result.add("mappings", relocateKeys(top.getValue().getAsJsonObject(), prefix));
			} else if (top.getKey().equals("data")) {
				JsonObject data = new JsonObject();
				for (Map.Entry<String, JsonElement> namespace : top.getValue().getAsJsonObject().entrySet()) {
					data.add(namespace.getKey(), relocateKeys(namespace.getValue().getAsJsonObject(), prefix));
				}
				result.add("data", data);
			} else {
				result.add(top.getKey(), top.getValue());
			}
		}
		return GSON.toJson(result);
	}

	private static JsonObject relocateKeys(JsonObject mappings, String prefix) {
		JsonObject result = new JsonObject();
		for (Map.Entry<String, JsonElement> entry : mappings.entrySet()) {
			String key = entry.getKey();
			if (key.startsWith(ROOT) && !key.startsWith(LOADER)) {
				key = prefix + key.substring(ROOT.length());
			}
			result.add(key, entry.getValue());
		}
		return result;
	}

	private static String modJson(Build template, String version, List<Build> builds, List<String> mixinConfigs) {
		JsonObject json = JsonParser.parseString(new String(template.entries.get("fabric.mod.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		json.addProperty("version", version);

		JsonObject entrypoints = json.getAsJsonObject("entrypoints");
		JsonObject relocated = new JsonObject();
		for (Map.Entry<String, JsonElement> entry : entrypoints.entrySet()) {
			JsonArray targets = new JsonArray();
			for (JsonElement target : entry.getValue().getAsJsonArray()) {
				String name = target.getAsString();
				if (name.endsWith(".EasySplitScreenClient")) {
					name = "de.emilo.easysplitscreen.loader.Loader";
				} else if (name.endsWith(".ModMenuEntry")) {
					name = "de.emilo.easysplitscreen.loader.ModMenuLoader";
				} else {
					throw new IllegalStateException("Unknown entrypoint " + name + ": add it to Merge.modJson");
				}
				targets.add(name);
			}
			relocated.add(entry.getKey(), targets);
		}
		json.add("entrypoints", relocated);

		JsonArray mixins = new JsonArray();
		mixinConfigs.forEach(mixins::add);
		json.add("mixins", mixins);

		String first = builds.get(0).mc;
		String last = builds.get(builds.size() - 1).mc;
		json.getAsJsonObject("depends").addProperty("minecraft", ">=" + first + " <=" + last);
		return GSON.toJson(json) + "\n";
	}

	private static boolean isMetadata(String name) {
		return name.equals("fabric.mod.json") || name.equals("META-INF/MANIFEST.MF") || name.endsWith(".mixins.json")
			|| name.endsWith("refmap.json") || name.endsWith("/");
	}

	private static Map<String, byte[]> loaderClasses(Build build) {
		Map<String, byte[]> result = new TreeMap<>();
		build.entries.forEach((name, bytes) -> {
			if (name.startsWith(LOADER) && name.endsWith(".class")) {
				result.put(name, bytes);
			}
		});
		return result;
	}

	private static boolean sameBytes(Map<String, byte[]> a, Map<String, byte[]> b) {
		if (!a.keySet().equals(b.keySet())) {
			return false;
		}
		for (String key : a.keySet()) {
			if (!Arrays.equals(a.get(key), b.get(key))) {
				return false;
			}
		}
		return true;
	}

	private static Map<String, byte[]> readJar(Path path) throws IOException {
		Map<String, byte[]> entries = new TreeMap<>();
		try (JarFile jar = new JarFile(path.toFile())) {
			for (var e = jar.entries(); e.hasMoreElements(); ) {
				JarEntry entry = e.nextElement();
				if (entry.isDirectory()) {
					continue;
				}
				try (InputStream in = jar.getInputStream(entry)) {
					entries.put(entry.getName(), in.readAllBytes());
				}
			}
		}
		return entries;
	}

	private static void write(Path out, Map<String, byte[]> entries) throws IOException {
		Files.createDirectories(out.toAbsolutePath().getParent());
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
		try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(out), manifest)) {
			for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
				ZipEntry zip = new ZipEntry(entry.getKey());
				zip.setTime(0L);
				jar.putNextEntry(zip);
				jar.write(entry.getValue());
				jar.closeEntry();
			}
		}
	}
}
