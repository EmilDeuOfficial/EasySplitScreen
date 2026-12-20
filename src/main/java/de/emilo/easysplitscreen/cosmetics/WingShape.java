package de.emilo.easysplitscreen.cosmetics;

/** How a player wears DeuClient wings. Sizes outside DeuCore's range fall back to the model size. */
public record WingShape(float scale, boolean insteadOfElytra, boolean aura) {
	public WingShape {
		if (!(scale >= 0.3f && scale <= 2.0f)) {
			scale = 1.0f;
		}
	}
}
