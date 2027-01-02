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
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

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
    private final Map<String, List<Named>> named = new HashMap<>();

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
            // The courses are long, so their sentences have their own files.
            var all = new HashMap<>(words);
            for (String folder : List.of("dsa", "course")) {
                var course = new ClassPathResource("i18n/" + folder + "/" + language.code() + ".json");
                if (course.exists()) {
                    all.putAll(json.readValue(course.getContentAsByteArray(), new TypeReference<Map<String, String>>() { }));
                }
            }
            translations.put(language.code(), all);
            named.put(language.code(), all.entrySet().stream().filter(e -> e.getKey().contains("{language}")).map(e -> new Named(
                    Pattern.compile("^\\Q" + e.getKey().replace("{name}", "\\E(?<name>.+)\\Q").replace("{language}", "\\E(?<language>\\S+)\\Q") + "\\E$"),
                    e.getValue(), e.getKey().contains("{name}"))).toList());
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

    private static final Map<Character.UnicodeScript, String> SCRIPTS = Map.ofEntries(Map.entry(Character.UnicodeScript.DEVANAGARI, "hi"),
            Map.entry(Character.UnicodeScript.BENGALI, "bn"), Map.entry(Character.UnicodeScript.TELUGU, "te"), Map.entry(Character.UnicodeScript.TAMIL, "ta"),
            Map.entry(Character.UnicodeScript.GUJARATI, "gu"), Map.entry(Character.UnicodeScript.GURMUKHI, "pa"), Map.entry(Character.UnicodeScript.KANNADA, "kn"),
            Map.entry(Character.UnicodeScript.MALAYALAM, "ml"), Map.entry(Character.UnicodeScript.ORIYA, "or"), Map.entry(Character.UnicodeScript.ARABIC, "ur"),
            Map.entry(Character.UnicodeScript.CYRILLIC, "ru"), Map.entry(Character.UnicodeScript.HAN, "zh"), Map.entry(Character.UnicodeScript.HIRAGANA, "ja"),
            Map.entry(Character.UnicodeScript.KATAKANA, "ja"), Map.entry(Character.UnicodeScript.HANGUL, "ko"), Map.entry(Character.UnicodeScript.THAI, "th"));
    private static final Pattern HINGLISH = Pattern.compile("(?iu)\\b(kya|hai|hain|hota|hoti|hote|kaise|kyu|kyun|kyon|kab|kahan|kaun|kitna|kitne|matlab|batao|samjhao|mujhe|mera|meri|nahi|nahin|karna|karte|chahiye|aur|mein|ka|ke|ki|ko|yeh|raha|rahi)\\b");
    private static final Pattern SPANISH = Pattern.compile("(?iu)[¿¡ñ]|\\b(qué|cómo|cuál|cuándo|dónde|quién|por|para|una|los|las|del|es|el|son|hacer|puedo)\\b");
    private static final Pattern MARATHI = Pattern.compile("(?<!\\p{M}|\\p{L})(आहे|आहेत|काय|कसे|कसा|कशी|म्हणजे|कोण|कुठे|मला|तुम्हाला|नाही|होते|आणि)(?!\\p{M}|\\p{L})(?!.*(है|हैं|था|थे))");
    private static final Pattern HINDI = Pattern.compile("(?<!\\p{M}|\\p{L})(है|हैं|क्या|था|थे|में|नहीं|और|कैसे)(?!\\p{M}|\\p{L})");
    private static final Pattern URDU = Pattern.compile("[ٹڈڑےںہکی]");

    /** Languages we don't translate the pages into, but people ask in them and Wikipedia has them. */
    private static final Map<String, Pattern> OTHERS = Map.of(
            "fr", Pattern.compile("(?iu)\\b(pourquoi|comment|quel|quelle|qui|est-il|est-ce|qu'est|le|les|des|une|dans|est)\\b"),
            "de", Pattern.compile("(?iu)\\b(warum|wie|was|wer|wann|wo|ist|der|die|das|ein|eine|und|nicht)\\b"),
            "pt", Pattern.compile("(?iu)\\b(por que|como|qual|quem|quando|onde|o que|é|uma|não|são|você|do|da)\\b"),
            "id", Pattern.compile("(?iu)\\b(apa|mengapa|kenapa|bagaimana|siapa|kapan|dimana|adalah|yang|itu|dan|di)\\b"));
    private static final Pattern ENGLISH = Pattern.compile("(?iu)\\b(what|why|how|when|where|who|which|is|are|the|does|do|can|an|of|explain|should|between)\\b");

    /** The language somebody wrote in. page is the language of the page, for when the text doesn't tell, such as "loop". */
    public static String languageOf(String text, String page) {
        for (int letter : text.codePoints().filter(Character::isLetter).toArray()) {
            String script = SCRIPTS.get(Character.UnicodeScript.of(letter));
            if (script != null) {
                return script.equals("hi") && (MARATHI.matcher(text).find() || page.equals("mr") && !HINDI.matcher(text).find()) ? "mr"
                        : script.equals("ur") && !URDU.matcher(text).find() ? "ar" : script;
            }
        }
        long hinglish = HINGLISH.matcher(text).results().count(), spanish = SPANISH.matcher(text).results().count(), english = ENGLISH.matcher(text).results().count();
        long most = Math.max(hinglish, Math.max(spanish, english));
        for (var other : OTHERS.entrySet()) {
            if (other.getValue().matcher(text).results().count() > most) {
                return other.getKey();
            }
        }
        return most == 0 ? page : most == english ? "en" : most == hinglish ? "hinglish" : "es";
    }

    /** The letters an answer must have: "Tamil" for a Tamil question, "Roman" for Hinglish, null when any Latin text may be right. */
    public static String lettersOf(String question, String language) {
        return question.codePoints().filter(Character::isLetter).mapToObj(Character.UnicodeScript::of).filter(SCRIPTS::containsKey).findFirst()
                .map(script -> SCRIPTS.get(script).equals("ja") || script == Character.UnicodeScript.HAN ? "the same"
                        : script.name().charAt(0) + script.name().substring(1).toLowerCase())
                .orElse(language.equals("hinglish") ? "Roman" : null);
    }

    /** False when a Hinglish question got Devanagari, a Tamil one got no Tamil, or a weak model mixed two alphabets inside one word. */
    public static boolean writtenIn(String letters, String answer) {
        if (letters == null || letters.equals("the same") || answer == null) {
            return true;
        }
        boolean roman = letters.equals("Roman");
        var script = Character.UnicodeScript.forName(roman ? "DEVANAGARI" : letters);
        for (String word : answer.split("[\\s\\p{Punct}]+")) {
            if (word.codePoints().filter(Character::isLetter).mapToObj(Character.UnicodeScript::of).filter(SCRIPTS::containsKey).distinct().count() > 1) {
                return false;
            }
        }
        long count = answer.codePoints().filter(c -> Character.UnicodeScript.of(c) == script).count();
        return roman ? count < 6 : count * 4 >= answer.codePoints().filter(Character::isLetter).count();
    }

    public boolean has(String code, String english) {
        return code.equals("en") || translations.get(code).containsKey(english) || withNames(code, english) != null;
    }

    /** The translation, with the spaces around the text kept. */
    public String say(String code, String text) {
        var words = translations.getOrDefault(code, Map.of());
        String english = text.strip();
        if (words.isEmpty() || english.isEmpty()) {
            return text;
        }
        String translated = words.get(english.indexOf('\n') < 0 ? english : english.replaceAll("\\s+", " "));
        if (translated == null && english.length() < 60) {
            translated = withNumbers(words, english);
        }
        if (translated == null && english.length() < 160) {
            translated = withNames(code, english);
        }
        return translated == null ? text : text.replace(english, translated);
    }

    private record Named(Pattern english, String said, boolean withName) {
    }

    /** "Loops in Java, in simple words" is in the files once, as "{name} in {language}, in simple words". The name has its own translation. */
    private String withNames(String code, String english) {
        for (Named sentence : named.getOrDefault(code, List.of())) {
            var match = sentence.english().matcher(english);
            if (match.matches()) {
                String name = sentence.withName() ? translations.get(code).get(match.group("name")) : "";
                return name == null ? null : sentence.said().replace("{name}", name).replace("{language}", match.group("language"));
            }
        }
        return null;
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+");

    /** "Topic 3 of 27" is in the files once, as "Topic {0} of {1}". */
    private static String withNumbers(Map<String, String> words, String english) {
        List<String> numbers = NUMBER.matcher(english).results().map(MatchResult::group).toList();
        int[] at = {0};
        String said = numbers.isEmpty() ? null : words.get(NUMBER.matcher(english).replaceAll(m -> "{" + at[0]++ + "}"));
        for (int i = 0; said != null && i < numbers.size(); i++) {
            said = said.replace("{" + i + "}", numbers.get(i));
        }
        return said;
    }

    public String script(String code) {
        return scripts.get(code);
    }
}
