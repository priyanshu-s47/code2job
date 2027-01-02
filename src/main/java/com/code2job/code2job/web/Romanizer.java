package com.code2job.code2job.web;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes Marathi, Bengali, Telugu, Tamil and Gujarati in English letters, the way people type them on a phone: कसं → kasa, எப்படி → eppadi.
 * So "Tanglish" needs no translation of its own. Our Tamil already has the English words in it, only the letters change.
 * The scripts of India share one order in Unicode: the letter "ka" is the 21st in each. One table is enough for all of them.
 */
public final class Romanizer {

    private static final Map<String, Integer> START = Map.of("mr", 0x0900, "bn", 0x0980, "gu", 0x0A80, "ta", 0x0B80, "te", 0x0C00);

    private static final Map<Integer, String> CONSONANTS = new HashMap<>();
    private static final Map<Integer, String> VOWELS = new HashMap<>();
    private static final Map<Integer, String> SIGNS = new HashMap<>();
    private static final Pattern SENTENCE = Pattern.compile("(^|[.!?]\\s+)(\\p{Ll})");
    private static final int HALANT = 0x4D, ANUSVARA = 0x02, CANDRABINDU = 0x01, VISARGA = 0x03, NUKTA = 0x3C;

    static {
        String[] consonants = "k kh g gh n ch chh j jh n t th d dh n t th d dh n n p f b bh m y r r l l zh v sh sh s h".split(" ");
        for (int i = 0; i < consonants.length; i++) {
            CONSONANTS.put(0x15 + i, consonants[i]);
        }
        CONSONANTS.putAll(Map.of(0x5C, "r", 0x5D, "rh", 0x5F, "y", 0x4E, "t"));
        put(VOWELS, 0x05, "a aa i ee u oo ru - e e e ai o o o au");
        put(SIGNS, 0x3E, "aa i ee u oo ru - e e e ai o o o au");
        SIGNS.put(0x57, "au");
    }

    private static void put(Map<Integer, String> map, int from, String sounds) {
        String[] all = sounds.split(" ");
        for (int i = 0; i < all.length; i++) {
            map.put(from + i, all[i]);
        }
    }

    /** One consonant (or none) with the vowel after it. quiet: the vowel is the "a" nobody wrote. */
    private static final class Syllable {
        int letter;
        String sound = "", vowel = "", end = "";
        boolean quiet;
    }

    private final String language;
    private final int start;
    private final Map<String, String> known;
    private final Pattern word;

    /** known has the words people write in another way than the rules say. */
    /** "पॅलिंड्रोम नंबर (palindrome)" would say the same word twice in English letters. */
    private static final Pattern TWICE = Pattern.compile("(?i)\\b([a-z]+(?: [a-z]+)?)\\b([^()]*) \\(\\1\\)");

    public Romanizer(String language, Map<String, String> known) {
        this.language = language;
        this.start = START.get(language);
        this.known = known;
        this.word = Pattern.compile("[\\x{%x}-\\x{%x}\\x{200C}\\x{200D}]+".formatted(start, start + 0x7F));
    }

    public String write(String text) {
        String latin = word.matcher(text).replaceAll(m -> Matcher.quoteReplacement(word(m.group()))).replace('।', '.');
        latin = TWICE.matcher(latin).replaceAll("$1$2");
        // A sentence starts with a capital letter, as in English.
        return text.equals(latin) ? text : SENTENCE.matcher(latin).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2).toUpperCase()));
    }

    String word(String written) {
        String plain = written.replaceAll("[\\x{200C}\\x{200D}]", "");
        String exact = known.get(plain);
        if (exact != null) {
            return exact;
        }
        // "calculators" and "in the calculator" keep the spelling of "calculator".
        for (int end = plain.length() - 1; end >= 4; end--) {
            String start = known.get(plain.substring(0, end));
            if (start != null && Character.isLetter(plain.charAt(end))) {
                List<Syllable> rest = syllables(plain.substring(end));
                if (rest.size() == 1 && rest.getFirst().quiet && START.get(language) < 0x0B80) {
                    rest.getFirst().vowel = ""; // চাকরির is "chakrir"
                }
                return start + join(rest);
            }
        }
        return join(syllables(plain));
    }

    private List<Syllable> syllables(String text) {
        List<Syllable> all = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            int c = text.charAt(i) - start;
            Syllable last = all.isEmpty() ? null : all.getLast();
            if (CONSONANTS.containsKey(c)) {
                var s = new Syllable();
                s.letter = c;
                s.sound = CONSONANTS.get(c);
                s.vowel = language.equals("bn") ? "o" : "a";
                s.quiet = true;
                all.add(s);
            } else if (VOWELS.containsKey(c)) {
                var s = new Syllable();
                s.vowel = VOWELS.get(c);
                all.add(s);
            } else if (c >= 0x66 && c <= 0x6F) {
                var s = new Syllable();
                s.sound = String.valueOf(c - 0x66);
                all.add(s);
            } else if (last != null && SIGNS.containsKey(c)) {
                last.vowel = SIGNS.get(c);
                last.quiet = false;
            } else if (last != null && c == HALANT) {
                last.vowel = "";
                last.quiet = false;
            } else if (last != null && c == NUKTA && language.equals("bn")) {
                last.sound = last.letter == 0x2F ? "y" : "r";
                last.letter = 0x5F;
            } else if (last != null && (c == ANUSVARA || c == CANDRABINDU || c == VISARGA)) {
                last.end = c == ANUSVARA ? "n" : c == VISARGA ? "h" : "";
            }
        }
        return all;
    }

    private String join(List<Syllable> all) {
        boolean drops = !language.equals("ta") && !language.equals("te");
        if (drops) {
            dropSilentVowels(all, language.equals("bn"));
        }
        var out = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            Syllable s = all.get(i), before = i == 0 ? null : all.get(i - 1), after = i + 1 < all.size() ? all.get(i + 1) : null;
            String sound = switch (language) {
                case "ta" -> tamil(s, before, after);
                case "bn" -> s.letter == 0x2F ? before != null && before.vowel.isEmpty() ? "y" : "j" : s.letter == 0x35 ? "b" : s.letter == 0x1B ? "ch" : s.sound;
                default -> s.sound;
            };
            if (s.letter == 0x1E && before != null && before.letter == 0x1C && before.vowel.isEmpty()) { // ज्ञ
                out.setLength(out.length() - 1);
                sound = language.equals("mr") ? "dny" : language.equals("bn") ? "gg" : "gn";
            }
            out.append(sound).append(vowel(s, after == null, all.size() == 1)).append(ending(s, after));
        }
        String word = out.toString();
        if (language.equals("bn")) {
            word = word.replace("aoya", "aowa").replace("chch", "cch");
        }
        return word.replace("chchh", "chh").replace("chch", "cch").replace("thth", "tth").replace("shsh", "ssh").replace("aaa", "aa");
    }

    private String vowel(Syllable s, boolean last, boolean alone) {
        boolean own = s.sound.isEmpty(), drawn = language.equals("ta") || language.equals("te");
        return switch (s.vowel) {
            // People write the long vowels only where they are heard clearly: "aathavda", "naan", but "sadharan".
            case "aa" -> own && (!last || alone) && !language.equals("bn") || drawn && alone || drawn && !last ? "aa" : "a";
            case "ee" -> drawn && (!last || alone) ? "ee" : "i";
            case "oo" -> drawn && !last ? "oo" : "u";
            case "-" -> "";
            case "a" -> language.equals("bn") ? "o" : "a";
            case "ai" -> language.equals("bn") ? "oi" : "ai";
            case "au" -> language.equals("bn") ? "ou" : "au";
            default -> s.vowel;
        };
    }

    private String ending(Syllable s, Syllable after) {
        if (!s.end.equals("n")) {
            return s.end;
        }
        if (language.equals("bn")) {
            return "ng";
        }
        if (after == null) {
            return language.equals("te") ? "m" : ""; // सगळं is "sagla", શું is "shu"
        }
        if (after.sound.isEmpty()) {
            return "";
        }
        return after.letter >= 0x2A && after.letter <= (language.equals("mr") ? 0x2D : 0x2E) || after.letter == 0x35 && language.equals("te") ? "m" : "n";
    }

    /** करतो is written ka-ra-to and spoken "karto". The "a" falls away at the end, and between two syllables that have a vowel. */
    private static void dropSilentVowels(List<Syllable> all, boolean bengali) {
        for (int i = all.size() - 1; i > 0; i--) {
            Syllable s = all.get(i), before = all.get(i - 1);
            if (s.quiet && i == all.size() - 1 && before.vowel.isEmpty() && !bengali && "ytdshkgjbp".contains(s.sound.substring(0, 1)) && s.letter != 0x2F) {
                s.vowel = ""; // शब्द is "shabd", but मित्र stays "mitra"
                continue;
            }
            if (bengali && s.quiet && i + 1 < all.size() && all.get(i + 1).sound.isEmpty() && all.get(i + 1).vowel.equals("o")) {
                s.vowel = ""; // আরও is "aro"
                continue;
            }
            if (!s.quiet || !s.end.isEmpty() || before.vowel.isEmpty()) {
                continue;
            }
            boolean last = i == all.size() - 1;
            Syllable after = last ? null : all.get(i + 1);
            // तुमच्या is "tumchya": a consonant with y counts as one.
            boolean withY = !last && after.vowel.isEmpty() && i + 2 < all.size() && all.get(i + 2).letter == 0x2F && after.letter != 0x27;
            if (last || withY || !after.vowel.isEmpty() && !after.sound.isEmpty()) {
                s.vowel = "";
            }
        }
    }

    private static boolean half(Syllable s) {
        return s.vowel.isEmpty();
    }

    private static boolean soft(Syllable s) {
        return s.letter == 0x2F || s.letter == 0x30 || s.letter == 0x32 || s.letter == 0x33 || s.letter == 0x34;
    }

    /** Tamil has one letter for k and g. Which one it is depends on the neighbours. */
    private static String tamil(Syllable s, Syllable before, Syllable after) {
        boolean first = before == null, twice = !first && before.letter == s.letter && before.vowel.isEmpty(), half = s.vowel.isEmpty();
        boolean nasal = !first && before.vowel.isEmpty() && (before.letter == 0x19 || before.letter == 0x1E || before.letter == 0x23 || before.letter == 0x28 || before.letter == 0x29 || before.letter == 0x2E);
        boolean hard = first || twice || half || before.vowel.isEmpty() && !nasal;
        return switch (s.letter) {
            case 0x15 -> hard && !(!first && half(before) && soft(before)) ? "k" : "g";
            case 0x1A -> half && after != null && after.letter == 0x1A ? "" : nasal ? "j" : first || !hard ? "s" : "ch";
            case 0x1F -> hard ? "t" : "d";
            case 0x24 -> twice || first ? "th" : half ? after != null && after.letter == 0x24 ? "" : "th" : nasal ? "dh" : hard ? "th" : "dh";
            case 0x1E -> half ? "n" : "ny";
            case 0x2A -> hard ? "p" : "b";
            case 0x31 -> twice ? "r" : half && after != null && after.letter == 0x31 ? "t" : nasal ? "dr" : "r";
            default -> s.sound;
        };
    }
}
