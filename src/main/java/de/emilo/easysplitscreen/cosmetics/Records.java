package de.emilo.easysplitscreen.cosmetics;

import java.lang.reflect.Array;
import java.lang.reflect.RecordComponent;
import java.util.Map;

/**
 * Builds a record of another mod by the names of its components, so that a component added by an
 * update of that mod does not break the call.
 */
public final class Records {
	private Records() {
	}

	public static Object create(Class<?> record, Map<String, Object> values) throws ReflectiveOperationException {
		RecordComponent[] components = record.getRecordComponents();
		Class<?>[] types = new Class<?>[components.length];
		Object[] arguments = new Object[components.length];

		for (int i = 0; i < components.length; i++) {
			types[i] = components[i].getType();
			Object value = values.get(components[i].getName());
			// The default of a primitive type, read from a new array of it.
			arguments[i] = value == null && types[i].isPrimitive() ? Array.get(Array.newInstance(types[i], 1), 0) : value;
		}

		var constructor = record.getDeclaredConstructor(types);
		constructor.trySetAccessible();
		return constructor.newInstance(arguments);
	}
}
