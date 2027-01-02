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
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The site in other languages. Each file in resources/i18n maps the English text to its translation, so a page needs
 * no special marks: write it in English, add the sentence to the files, done. Text without a translation stays English.
 */
@Component
public class Words {

    /** tag goes into the html lang attribute, explainIn is the matching choice in the "Explain in" lists. from: the language this one is written from, by Romanizer. */
    public record Language(String code, String tag, String name, String explainIn, String from) {
        Language(String code, String tag, String name, String explainIn) {
            this(code, tag, name, explainIn, null);
        }

        /** An Indian language in English letters. */
        public boolean roman() {
            return tag.endsWith("-Latn");
        }

        public boolean rightToLeft() {
            return code.equals("ur");
        }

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
            new Language("ur", "ur", "اردو", "Urdu (اردو)"),
            new Language("es", "es", "Español", "Spanish (Español)"),
            new Language("banglish", "bn-Latn", "Banglish", "Banglish (Bengali in English letters)", "bn"),
            new Language("minglish", "mr-Latn", "Minglish", "Minglish (Marathi in English letters)", "mr"),
            new Language("tenglish", "te-Latn", "Tenglish", "Tenglish (Telugu in English letters)", "te"),
            new Language("tanglish", "ta-Latn", "Tanglish", "Tanglish (Tamil in English letters)", "ta"),
            new Language("gujlish", "gu-Latn", "Gujlish", "Gujlish (Gujarati in English letters)", "gu"),
            new Language("spanglish", "es-US", "Spanglish", "Spanglish (Spanish mixed with English)"));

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

        Map<String, Map<String, String>> spellings = json.readValue(new ClassPathResource("i18n/roman.json").getContentAsByteArray(), new TypeReference<>() { });
        for (Language language : LANGUAGES) {
            Map<String, String> words = new HashMap<>(), all = new HashMap<>();
            if (language.from() != null) {
                // The same sentences in other letters. A file of its own can still say some of them better.
                var romanizer = new Romanizer(language.from(), spellings.get(language.from()));
                translations.get(language.from()).forEach((english, said) -> all.put(english, inLetters(romanizer, english, said)));
                read(json, language.from()).keySet().forEach(english -> words.put(english, all.get(english)));
            }
            words.putAll(read(json, language.code()));
            all.putAll(words);
            // The courses are long, so their sentences have their own files.
            for (String folder : List.of("dsa/", "course/")) {
                all.putAll(read(json, folder + language.code()));
            }
            translations.put(language.code(), all);
            named.put(language.code(), all.entrySet().stream().filter(e -> e.getKey().contains("{language}") || e.getKey().startsWith("{name}")).map(e -> new Named(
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

    private static Map<String, String> read(JsonMapper json, String name) throws IOException {
        var file = new ClassPathResource("i18n/" + name + ".json");
        return file.exists() ? json.readValue(file.getContentAsByteArray(), new TypeReference<>() { }) : Map.of();
    }

    /** Indian scripts have no capitals. "is your last working day" stands in the middle of a sentence, so it stays small. */
    private static String inLetters(Romanizer romanizer, String english, String said) {
        String latin = romanizer.write(said);
        return Character.isLowerCase(english.charAt(0)) && !latin.isEmpty() && !latin.startsWith(said.substring(0, 1))
                ? latin.substring(0, 1).toLowerCase() + latin.substring(1) : latin;
    }

    /** Everything we can say in this language. */
    Map<String, String> of(String code) {
        return translations.get(code);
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

    /** Words that give away an Indian language typed in English letters. Left out: short ones that are also words of other languages, such as "la" and "mate". */
    private static final Map<String, Pattern> ROMAN = Map.of(
            "minglish", Pattern.compile("(?iu)\\b(aahe|ahe|aahet|ahet|kay|kasa|kashi|kase|kashe|mala|tumhi|tumhala|mhanje|mhanun|karaycha|karaychi|karayche|karava|karave|karavi|pahije|konta|konti|kuthe|kadhi|sanga|aani|ani|madhe|madhye|zala|jhala|majha|maza|mazha|majhi|tujha|hoto|hotat|lihaycha|lihaychi|shikaycha|shikayche|sathi)\\b"),
            "banglish", Pattern.compile("(?iu)\\b(kivabe|kibhabe|kibabe|keno|kothay|kobe|amar|amake|apni|apnar|tomar|bolun|korbo|korte|korben|korun|kore|hobe|holo|achhe|jonno|jonyo|ekta|kemon|bujhiye|theke|likhbo|likhte|parbo|shikhbo|shikhte|lagbe|bolte|kake|koto)\\b"),
            "tenglish", Pattern.compile("(?iu)\\b(ante|enti|emiti|yela|ela|enduku|ekkada|eppudu|evaru|naaku|naku|nenu|meeru|nuvvu|cheyali|cheyyali|cheyadam|cheppandi|cheppu|undi|unnayi|ledu|kavali|gurinchi|rayali|raayali|nerchukovali|avutundi|vastundi|entha|chesthe|telugulo)\\b"),
            "tanglish", Pattern.compile("(?iu)\\b(enna|ennanga|epdi|eppadi|yeppadi|enga|eppo|yaar|enaku|enakku|unaku|venum|vendum|sollu|sollunga|iruku|irukku|illa|panna|pannanum|pannunga|panradhu|panrathu|pandradhu|seivathu|seiya|endral|endraal|romba|ezhuthuvathu|ezhudhuradhu|ezhudha|eludhuvathu|padikanum|kathukanum|katthukkanum|evlo|evvalavu|theriyuma|tamilla)\\b"),
            "gujlish", Pattern.compile("(?iu)\\b(shu|chhe|kevi|kevu|kevo|tamne|tamari|etle|karvu|karvi|karvo|lakhvu|lakhvo|lakhvi|banavvu|banavvo|shikhvu|kyare|ketla|ketlo|ketli|joie|joiye|joiae|samjavo|nathi|maate|thay|mari|maro|mane|kem)\\b"));
    /** Everyday English inside a Spanish sentence. "loop" and "email" are not here: people in Madrid say them too. */
    private static final Pattern MIXED = Pattern.compile("(?iu)\\b(resume|job|jobs|interview|boss|raise|free|paycheck|my|the|to|skills|apply|aplicar for|how|get|need|with)\\b");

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
        String roman = null;
        long typed = 0;
        for (var language : ROMAN.entrySet()) {
            long count = language.getValue().matcher(text).results().count();
            if (count > typed || count > 0 && count == typed && language.getKey().equals(page)) {
                typed = count;
                roman = language.getKey();
            }
        }
        long most = Math.max(Math.max(hinglish, typed), Math.max(spanish, english));
        for (var other : OTHERS.entrySet()) {
            if (other.getValue().matcher(text).results().count() > most) {
                return other.getKey();
            }
        }
        return most == 0 ? page : most == english ? "en" : most == typed && (most > hinglish || roman.equals(page)) ? roman : most == hinglish ? "hinglish"
                : page.equals("spanglish") || MIXED.matcher(text).find() ? "spanglish" : "es";
    }

    /** Wikipedia has no Hinglish and no Tanglish. Their words for a subject are mostly English. */
    public static String wikipediaOf(String language) {
        return language.equals("spanglish") ? "es" : language(language).roman() ? "en" : language;
    }

    /** The letters an answer must have: "Tamil" for a Tamil question, "Roman" for Hinglish or Tanglish, null when any Latin text may be right. */
    public static String lettersOf(String question, String language) {
        return question.codePoints().filter(Character::isLetter).mapToObj(Character.UnicodeScript::of).filter(SCRIPTS::containsKey).findFirst()
                .map(script -> SCRIPTS.get(script).equals("ja") || script == Character.UnicodeScript.HAN ? "the same"
                        : script.name().charAt(0) + script.name().substring(1).toLowerCase())
                .orElse(language(language).roman() ? "Roman" : null);
    }

    private static final Set<Character.UnicodeScript> INDIAN = Set.of(Character.UnicodeScript.DEVANAGARI, Character.UnicodeScript.BENGALI,
            Character.UnicodeScript.TELUGU, Character.UnicodeScript.TAMIL, Character.UnicodeScript.GUJARATI);

    /** False when a Hinglish question got Devanagari, a Tamil one got no Tamil, or a weak model mixed two alphabets inside one word. */
    public static boolean writtenIn(String letters, String answer) {
        if (letters == null || letters.equals("the same") || answer == null) {
            return true;
        }
        boolean roman = letters.equals("Roman");
        for (String word : answer.split("[\\s\\p{Punct}]+")) {
            if (word.codePoints().filter(Character::isLetter).mapToObj(Character.UnicodeScript::of).filter(SCRIPTS::containsKey).distinct().count() > 1) {
                return false;
            }
        }
        var right = roman ? INDIAN : Set.of(Character.UnicodeScript.forName(letters));
        long count = answer.codePoints().filter(c -> right.contains(Character.UnicodeScript.of(c))).count();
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
                String language = match.namedGroups().containsKey("language") ? match.group("language") : "";
                return name == null ? null : sentence.said().replace("{name}", name).replace("{language}", language);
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
