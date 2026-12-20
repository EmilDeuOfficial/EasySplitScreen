package net.fabricmc.fabric.api.event.lifecycle.v1;

/**
 * Compile time stand-in. Fabric API 0.145 injects this interface into Entity but leaves it off the
 * compile classpath. It is not part of the mod jar; the real one is on the game's classpath.
 */
public interface EntityLoadData {
}
