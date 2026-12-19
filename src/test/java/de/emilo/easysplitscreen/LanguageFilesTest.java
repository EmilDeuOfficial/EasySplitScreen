package de.emilo.easysplitscreen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class LanguageFilesTest {
	private static final List<String> LANGUAGES = List.of("en_us", "de_de", "ru_ru", "es_es", "fr_fr", "ja_jp", "zh_cn");
	private static final Pattern KEY = Pattern.compile("\"(easysplitscreen\\.[a-z_.]+)\"\\s*:");

	private static Set<String> keys(String language) throws IOException {
		try (InputStream stream = LanguageFilesTest.class.getResourceAsStream("/assets/easysplitscreen/lang/" + language + ".json")) {
			String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
			return KEY.matcher(json).results().map(match -> match.group(1)).collect(Collectors.toSet());
		}
	}

	@Test
	void allLanguagesHaveTheSameKeys() throws IOException {
		Set<String> english = keys("en_us");
		assertFalse(english.isEmpty());

		for (String language : LANGUAGES) {
			assertEquals(english, keys(language), language);
		}
	}
}
