package com.code2job.code2job.web;

import com.code2job.code2job.web.Words.Language;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Every language must be complete for the fixed pages, and {0} must survive the translation. */
class WordsTest {

    private final JsonMapper json = new JsonMapper();

    static Stream<Language> languages() {
        return Words.LANGUAGES.stream().skip(1);
    }

    @ParameterizedTest
    @MethodSource("languages")
    void translationsAreCompleteAndKeepTheirPlaceholders(Language language) throws IOException {
        Map<String, String> words = json.readValue(new ClassPathResource("i18n/" + language.code() + ".json").getContentAsByteArray(),
                new TypeReference<>() { });
        words.forEach((english, said) -> {
            assertFalse(said.isBlank(), english);
            assertEquals(placeholders(english), placeholders(said), english);
        });
        for (SitePage page : Stream.concat(SitePage.ALL.stream(), SitePage.CALCULATORS.stream()).toList()) {
            assertTrue(words.containsKey(page.title()), language.code() + " needs the title of " + page.path());
            assertTrue(words.containsKey(page.description()), language.code() + " needs the description of " + page.path());
            page.faqs().forEach(f -> assertTrue(words.containsKey(f.answer()), language.code() + " needs: " + f.answer()));
        }
    }

    private static List<String> placeholders(String text) {
        return Pattern.compile("\\{\\d}").matcher(text).results().map(MatchResult::group).sorted().toList();
    }
}
