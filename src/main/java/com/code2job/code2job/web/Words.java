package com.code2job.code2job.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The site in other languages. Each file in resources/i18n maps the English text to its translation, so a page needs
 * no special marks: write it in English, add the sentence to the files, done. Text without a translation stays English.
 */
@Component
public class Words {

    /** tag goes into the html lang attribute, explainIn is the matching choice in the "Explain in" lists. */
    public record Language(String code, String tag, String name, String explainIn) {
        public String prefix() {
            return code.equals("en") ? "" : "/" + code;
        }
    }

    public static final List<Language> LANGUAGES = List.of(
            new Language("en", "en", "English", "English"),
            new Language("hi", "hi", "हिन्दी", "Hindi (हिन्दी)"),
            new Language("hinglish", "hi-Latn", "Hinglish", "Hinglish"),
            new Language("bn", "bn", "বাংলা", "Bengali (বাংলা)"),
            new Language("mr", "mr", "मराठी", "Marathi (मराठी)"),
            new Language("te", "te", "తెలుగు", "Telugu (తెలుగు)"),
            new Language("ta", "ta", "தமிழ்", "Tamil (தமிழ்)"),
            new Language("gu", "gu", "ગુજરાતી", "Gujarati (ગુજરાતી)"),
            new Language("es", "es", "Español", "Spanish (Español)"));

    private final Map<String, Map<String, String>> translations = new HashMap<>();
    private final Map<String, String> scripts = new HashMap<>();

    public Words(JsonMapper json) throws IOException {
        // The browser only needs the sentences that our scripts write or show: lessons and error messages. The rest is already in the page.
        var used = new StringBuilder();
        for (String file : List.of("static/content/lessons.json", "i18n/errors.json")) {
            used.append(new ClassPathResource(file).getContentAsString(StandardCharsets.UTF_8));
        }
        for (var file : new PathMatchingResourcePatternResolver().getResources("classpath:static/js/*.js")) {
            used.append(file.getContentAsString(StandardCharsets.UTF_8));
        }
        String source = used.toString().replace("\\\"", "\"").replace("\\n", "\n");

        for (Language language : LANGUAGES) {
            var file = new ClassPathResource("i18n/" + language.code() + ".json");
            Map<String, String> words = file.exists()
                    ? json.readValue(file.getContentAsByteArray(), new TypeReference<Map<String, String>>() { }) : Map.of();
            translations.put(language.code(), words);
            var forScripts = new TreeMap<String, String>();
            words.forEach((english, translated) -> {
                if (english.contains("{0}") || source.contains(english)) {
                    forScripts.put(english, translated);
                }
            });
            scripts.put(language.code(), "window.C2J_WORDS=" + json.writeValueAsString(forScripts) + ";");
        }
    }

    public static Language language(String code) {
        return LANGUAGES.stream().filter(l -> l.code().equals(code)).findFirst().orElse(LANGUAGES.getFirst());
    }

    public boolean has(String code, String english) {
        return code.equals("en") || translations.get(code).containsKey(english);
    }

    /** The translation, with the spaces around the text kept. */
    public String say(String code, String text) {
        var words = translations.getOrDefault(code, Map.of());
        String english = text.strip();
        if (words.isEmpty() || english.isEmpty()) {
            return text;
        }
        String translated = words.get(english.indexOf('\n') < 0 ? english : english.replaceAll("\\s+", " "));
        return translated == null ? text : text.replace(english, translated);
    }

    public String script(String code) {
        return scripts.get(code);
    }
}
