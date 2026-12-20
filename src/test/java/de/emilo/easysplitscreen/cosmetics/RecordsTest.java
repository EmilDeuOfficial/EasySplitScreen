package de.emilo.easysplitscreen.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RecordsTest {
	record Old(String name, boolean wings, float size) {
	}

	record Newer(String name, boolean wings, float size, boolean aura, int layers, String note) {
	}

	@Test
	void fillsComponentsByNameAndIgnoresExtraValues() throws ReflectiveOperationException {
		assertEquals(new Old("a", true, 0.5f), Records.create(Old.class, Map.of("name", "a", "wings", true, "size", 0.5f, "aura", true)));
	}

	@Test
	void newComponentsGetEmptyValuesInsteadOfBreaking() throws ReflectiveOperationException {
		assertEquals(new Newer("a", false, 0.5f, false, 0, null),
				Records.create(Newer.class, Map.of("name", "a", "size", 0.5f)));
	}
}
