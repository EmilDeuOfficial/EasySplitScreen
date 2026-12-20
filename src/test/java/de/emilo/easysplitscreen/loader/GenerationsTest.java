package de.emilo.easysplitscreen.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class GenerationsTest {
	private static final Map<String, String> TABLE = Map.of(
		"26.1", "v26_1",
		"26.1.1", "v26_1",
		"26.1.2", "v26_1_2",
		"26.2", "v26_2",
		"26.4", "v26_4",
		"26.4.1", "v26_4");

	@Test
	void exactVersionWins() {
		assertEquals("v26_1_2", Generations.pick(TABLE, "26.1.2"));
		assertEquals("v26_4", Generations.pick(TABLE, "26.4.1"));
	}

	@Test
	void unbuiltVersionUsesTheHighestOlderBuild() {
		assertEquals("v26_2", Generations.pick(TABLE, "26.3"));
		assertEquals("v26_4", Generations.pick(TABLE, "26.5"));
	}

	@Test
	void versionBelowEveryBuildHasNoGeneration() {
		assertNull(Generations.pick(TABLE, "1.21.11"));
	}

	@Test
	void versionsCompareNumerically() {
		assertTrue(Generations.compare("1.21.10", "1.21.9") > 0);
		assertTrue(Generations.compare("1.21", "1.21.0") == 0);
		assertTrue(Generations.compare("26.4", "26.4.1") < 0);
		assertTrue(Generations.compare("26.5-rc1", "26.4.1") > 0);
	}

	@Test
	void generationIdIsReadFromTheMixinPackage() {
		assertEquals("v26_4", Generations.idFromPackage("de.emilo.easysplitscreen.gen.v26_4.mixin"));
		assertNull(Generations.idFromPackage("de.emilo.easysplitscreen.mixin"));
		assertNull(Generations.idFromPackage(null));
	}
}
