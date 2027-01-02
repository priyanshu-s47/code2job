package com.code2job.code2job.web;

import com.code2job.code2job.learn.Content;
import com.code2job.code2job.web.Words.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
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
    private static final Words WORDS;

    static {
        try {
            WORDS = new Words(new JsonMapper());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Marathi, Bengali, Telugu, Tamil and Gujarati in English letters, the way people type them. */
    @ParameterizedTest
    @CsvSource({"mr, हे कसं करायचं ते पाहा, He kasa karaycha te paha", "mr, तुमच्या शब्दांत लिहा, Tumchya shabdant liha",
            "bn, এটা কীভাবে কাজ করে, Eta kibhabe kaj kore", "te, మీరు ఎలా నేర్చుకోవాలి, Meeru ela nerchukovaali",
            "ta, இது எப்படி வேலை செய்யுது, Idhu eppadi velai seyyudhu", "gu, તમે શું કરો છો, Tame shu karo chho"})
    void romanLettersLookTheWayPeopleType(String language, String said, String latin) {
        assertEquals(latin, new Romanizer(language, Map.of()).write(said));
    }

    /** One Tamil letter in the middle of a Tanglish sentence looks like a mistake. */
    @Test
    void romanPagesHaveOnlyEnglishLetters() {
        Words.LANGUAGES.stream().filter(l -> l.from() != null).forEach(l -> WORDS.of(l.code()).forEach((english, said) ->
                assertTrue(said.equals(english) || said.codePoints().noneMatch(c -> c >= 0x0980 && c < 0x0E00), l.code() + ": " + said)));
    }

    @ParameterizedTest
    @CsvSource({"loop mhanje kay aahe, minglish", "resume kasa lihaycha, minglish", "loop kivabe kaj kore, banglish", "java loop ante enti, tenglish",
            "java la loop epdi work aagudhu, tanglish", "array enna, tanglish", "java ma array shu chhe, gujlish", "loop kya hota hai, hinglish",
            "cómo hacer un resume para mi primer job, spanglish", "qué es un bucle en python, es", "what is a loop, en", "pourquoi le ciel est bleu, fr",
            "java میں loop کیا ہے, ur"})
    void mixedLanguagesAreRecognised(String question, String language) {
        assertEquals(language, Words.languageOf(question, "en"));
    }

    static Stream<Language> languages() {
        return Words.LANGUAGES.stream().skip(1);
    }

    @ParameterizedTest
    @MethodSource("languages")
    void translationsAreCompleteAndKeepTheirPlaceholders(Language language) throws IOException {
        Map<String, String> words = WORDS.of(language.code());
        words.forEach((english, said) -> {
            assertFalse(said.isBlank(), english);
            assertEquals(placeholders(english), placeholders(said), english);
        });
        for (SitePage page : Stream.concat(SitePage.ALL.stream(), SitePage.CALCULATORS.stream()).toList()) {
            assertTrue(words.containsKey(page.title()), language.code() + " needs the title of " + page.path());
            assertTrue(words.containsKey(page.description()), language.code() + " needs the description of " + page.path());
            page.faqs().forEach(f -> assertTrue(words.containsKey(f.answer()), language.code() + " needs: " + f.answer()));
        }
        var content = new Content(json);
        content.counted().values().forEach(c -> {
            c.how().forEach(text -> assertTrue(words.containsKey(text), language.code() + " needs: " + text));
            assertTrue(c.note() == null || words.containsKey(c.note()), language.code() + " needs: " + c.note());
        });
    }

    /** Code inside a sentence must stay the same in every language. */
    @ParameterizedTest
    @ValueSource(strings = {"hi", "hinglish"})
    void dsaCourseIsTranslated(String code) throws IOException {
        Map<String, String> course = json.readValue(new ClassPathResource("i18n/dsa/" + code + ".json").getContentAsByteArray(), new TypeReference<>() { });
        course.forEach((english, said) -> assertEquals(codeIn(english), codeIn(said), english));
        for (var topic : new Content(json).dsa()) {
            assertTrue(course.containsKey(PageController.dsaTitle(topic)), topic.slug());
            assertTrue(course.containsKey(topic.picture()), topic.slug());
            for (var problem : topic.problems()) {
                for (String text : List.of(PageController.dsaTitle(problem), problem.name(), problem.story(), problem.because(), problem.think(), problem.why())) {
                    assertTrue(course.containsKey(text), code + " needs: " + text);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"hi", "hinglish"})
    void languageCoursesAreTranslated(String code) throws IOException {
        Map<String, String> course = json.readValue(new ClassPathResource("i18n/course/" + code + ".json").getContentAsByteArray(), new TypeReference<>() { });
        course.forEach((english, said) -> assertEquals(codeIn(english), codeIn(said), english));
        var words = new Words(json);
        var content = new Content(json);
        for (var guide : content.guides()) {
            for (String text : List.of(guide.title(), guide.intro(), "Learn " + guide.name() + " from zero", "Good to know in " + guide.name())) {
                assertNotEquals(text, words.say(code, text), code + " needs: " + text);
            }
        }
        for (var topic : content.course()) {
            var texts = new java.util.ArrayList<>(List.of(topic.line(), topic.picture()));
            topic.idea().forEach(texts::add);
            topic.notes().values().forEach(texts::addAll);
            topic.problems().forEach(p -> {
                texts.addAll(List.of(p.story(), p.because(), p.think(), p.why()));
                texts.addAll(p.hints());
                p.slips().forEach(slip -> texts.add(slip.get(0).asString()));
            });
            texts.forEach(text -> assertTrue(words.has(code, text.replaceAll("\\s+", " ")), code + " needs: " + text));
        }
    }

    private static List<String> codeIn(String text) {
        return Pattern.compile("`[^`]*`").matcher(text).results().map(MatchResult::group).sorted().toList();
    }

    private static List<String> placeholders(String text) {
        return Pattern.compile("\\{\\w+}|\\[\\d]").matcher(text).results().map(MatchResult::group).distinct().sorted().toList();
    }
}
