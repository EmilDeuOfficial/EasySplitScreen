package de.emilo.easysplitscreen.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WingShapeTest {
	@Test
	void keepsSizesInDeuCoresRange() {
		assertEquals(0.3f, new WingShape(0.3f, false, false).scale());
		assertEquals(2.0f, new WingShape(2.0f, true, true).scale());

		for (float bad : new float[] {0.1f, 50f, -1f, Float.NaN, Float.POSITIVE_INFINITY}) {
			assertEquals(1.0f, new WingShape(bad, false, false).scale(), String.valueOf(bad));
		}
	}
}
