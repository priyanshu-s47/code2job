package com.code2job.code2job.learn;

import com.code2job.code2job.web.Words;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Finds an answer we already wrote. "What is a constructor?" should never cost an AI request. */
@Component
public class KnownAnswers {

    public record Found(String question, String answer, String code, String path) {
    }

    /** question: words of the question. all: with the topic. said: the question in Hindi and Hinglish. text: words of the answer. */
    private record Entry(Found found, Set<String> question, Set<String> all, Set<String> said, Set<String> text) {
    }

    private static final Set<String> COMMON = new HashSet<>(List.of(("a an the is are am was do does did how what why when where which who can could should would will you your "
            + "old invented made "
            + "i we it its in on of for and or to from with between difference explain tell me about mean means meaning use used using define definition give example please "
            + "kya hai hain hota hoti hote ka ke ki ko mein me aur kaise kyu kyun kyon batao samjhao matlab karte karna se hoon ho raha rahi rahe karein kare karo to hi bhi yeh ye woh wo ek aap main nahi nahin kabhi kab kahan lete leta lena dete deta dena sakte sakta jata jaata chahiye liye "
            + "क्या है हैं था थे थी होता होती होते आता आते आती जाता जाते जाती हुआ हुई किसने कितना कितने कितनी कहाँ कहां  का की के को में और कैसे क्यों कब कौन मतलब बताओ बताइए समझाओ समझाइए किसे कहते से "
            + "काय आहे आहेत म्हणजे कसे कसा का कधी कोण सांगा কী কি কেন কীভাবে কাকে বলে হয় মানে বলুন "
            + "ਦੀ ਦਾ ਦੇ ਕੀ ਹੈ ਹਨ ਕੌਣ ਕਿੱਥੇ ಏನು ಯಾವುದು ಯಾರು ಎಲ್ಲಿ എന്താണ് ആരാണ് എവിടെ کیا ہے ہیں کی کا کے کون کہاں ما هو هي من في est le les des une dans qui quelle quel pourquoi comment ist der die das wer was wo warum "
            + "कोणी कुठे केव्हा होते होता माहिती तुम्हाला কে কোথায় কখন "
            + "ఏమిటి అంటే ఎలా ఎందుకు ఏంటి చెప్పండి என்ன என்றால் எப்படி ஏன் சொல்லுங்கள் શું છે એટલે કેવી રીતે કેમ સમજાવો "
            + "তৈরি করেন করে ఎవరు ఎక్కడ எங்கே யார் எப்போது કોણ ક્યાં ક્યારે quién cuál cuándo dónde "
            + "aahe ahe aahet mhanje kay kasa kashi kase sanga kivabe kibhabe keno apni bolun hoy mane ante enti yela enduku cheppandi undi enna epdi eppadi yen sollunga irukku endral shu chhe etle kem kevi rite samjavo "
            + "qué es son cómo por el la los las un una de del para significa").split(" ")));

    /** Questions about somebody's own code or life need a real look. */
    private static final Pattern PERSONAL = Pattern.compile("(?i)\\b(my|mine|i'm|mera|meri|mere|this (code|program|line|loop|function)|line \\d+|yeh code|ye code)\\b");

    private final List<Entry> entries;

    /** In how many answers a word appears. A rare word says more about a question than a common one. */
    private final Map<String, Integer> seen = new HashMap<>();

    private final Words say;

    /** Several languages share the same answers, so each text is taken apart only once. */
    private final Map<String, Set<String>> texts = new HashMap<>();

    /** The same word is in many answers. Keeping it once saves most of the memory. */
    private final Map<String, String> pool = new HashMap<>();

    public KnownAnswers(Content content, Words say) {
        this.say = say;
        List<Entry> all = new ArrayList<>();
        content.topics().forEach(topic -> topic.questions().forEach(q ->
                all.add(entry(new Found(q.q(), q.a(), q.code(), "/questions/" + topic.slug()), topic.slug() + " " + topic.name()))));
        content.dsa().forEach(topic -> {
            String path = "/dsa/" + topic.slug(), subject = topic.slug() + " " + topic.name();
            all.add(entry(new Found(topic.name(), topic.line() + "\n\n" + topic.picture(), null, path), subject + " " + topic.words()));
            all.add(entry(new Found("Time and space complexity: " + topic.name(), topic.cost().stream()
                    .map(row -> row.get(0) + ": " + row.get(1) + ". " + row.get(2)).collect(Collectors.joining("\n")), null, path), subject + " big o fast slow speed"));
            topic.doubts().forEach(d -> all.add(entry(new Found(d.get(0), d.get(1), null, path), subject)));
        });
        content.guides().forEach(guide -> content.course(guide.slug()).forEach(topic -> {
            String path = "/learn/" + guide.slug() + "/" + topic.slug(), subject = guide.slug() + " " + guide.name() + " " + topic.slug() + " " + topic.name();
            String code = topic.code().get(guide.slug());
            all.add(entry(new Found(topic.name(), topic.line() + "\n" + topic.picture(), code, path), subject + " " + topic.words()));
            all.add(entry(new Found("Good to know in " + guide.name(), String.join("\n", topic.notes().get(guide.slug())), code, path), subject + " write syntax"));
            topic.doubts().forEach(d -> all.add(entry(new Found(d.get(0), d.get(1), null, path), subject)));
            topic.mistakes().forEach(m -> all.add(entry(new Found(m.get(0), m.get(1), null, path), subject + " mistake error wrong")));
        }));
        entries = List.copyOf(all);
        texts.clear();
        pool.clear();
        entries.forEach(e -> e.all().forEach(word -> seen.merge(word, 1, Integer::sum)));
    }

    private Entry entry(Found found, String subject) {
        return new Entry(found, small(words(found.question())), small(words(found.question() + " " + subject.replace('-', ' '))),
                small(translated(found.question())), texts.computeIfAbsent(found.answer(), a -> {
                    Set<String> text = words(a);
                    a.lines().forEach(line -> text.addAll(translated(line)));
                    return small(text);
                }));
    }

    private Set<String> small(Set<String> words) {
        return words.stream().map(w -> pool.computeIfAbsent(w, same -> same)).collect(Collectors.toUnmodifiableSet());
    }

    /** So that "loop kabhi khatam nahi hota" finds something too. */
    private Set<String> translated(String text) {
        return words(say.say("hinglish", text) + " " + say.say("hi", text));
    }

    public Optional<Found> find(String question, String subject) {
        Set<String> asked = words(question);
        if (asked.isEmpty() || asked.size() > 7 || PERSONAL.matcher(question).find()) {
            return Optional.empty();
        }
        String home = home(subject);
        return entries.stream()
                .filter(e -> hits(asked, e.question()) > 0)
                .filter(e -> hits(asked, e.all()) >= (asked.size() < 4 ? asked.size() : asked.size() - 1))
                .filter(e -> hits(asked, e.question()) * 2 >= e.question().size())
                .max(Comparator.<Entry>comparingLong(e -> hits(asked, e.question()))
                        .thenComparing(e -> e.found().path().equals(home))
                        .thenComparing(e -> -e.question().size()))
                .map(Entry::found);
    }

    /** True when somebody asked exactly the question we answered, apart from capitals and signs. "Why Java?" is not "What is Java?". */
    static boolean same(String asked, String ours) {
        return SPACES.matcher(asked.toLowerCase()).replaceAll(" ").strip().equals(SPACES.matcher(ours.toLowerCase()).replaceAll(" ").strip());
    }

    /** The closest answers we have, for when there is no AI or it is tired. Better three good neighbours than an error. */
    public List<Found> near(String question, String subject) {
        Set<String> asked = words(question);
        if (asked.contains("infinite") || asked.contains("endless")) {
            asked.addAll(List.of("never", "end"));
        }
        String home = home(subject);
        String sameCourse = home.length() < 2 ? "nowhere" : home.substring(0, home.lastIndexOf('/') + 1);
        Map<String, Found> best = new LinkedHashMap<>();
        // An answer that shares only one word of a long question is about something else.
        int enough = asked.size() / 2 + 1;
        entries.stream().filter(e -> asked.stream().filter(w -> e.all().contains(w) || e.said().contains(w) || e.text().contains(w)).count() >= enough)
                .map(e -> Map.entry(e, asked.stream()
                        .mapToDouble(w -> (e.question().contains(w) ? 2 : e.all().contains(w) || e.said().contains(w) ? 1 : e.text().contains(w) ? 0.6 : 0)
                                * Math.log(1.0 + (double) entries.size() / seen.getOrDefault(w, 1))).sum()
                        * (e.found().path().equals(home) ? 1.6 : e.found().path().startsWith(sameCourse) ? 1.4 : 1)))
                .filter(e -> e.getValue() > 4)
                .sorted(Map.Entry.<Entry, Double>comparingByValue().reversed())
                .map(e -> e.getKey().found())
                .takeWhile(f -> best.size() < 3)
                .forEach(f -> best.putIfAbsent(f.question(), f));
        return List.copyOf(best.values());
    }

    /** subject is dsa/stack, learn/java/loops or the name of an interview subject. */
    private static String home(String subject) {
        return subject == null ? "" : subject.contains("/") ? "/" + subject : "/questions/" + subject;
    }

    private static long hits(Set<String> asked, Set<String> have) {
        return asked.stream().filter(have::contains).count();
    }

    private static final Pattern SPACES = Pattern.compile("[^\\p{L}\\p{M}\\p{N}+#=]+");

    static Set<String> words(String text) {
        return inOrder(text).stream()
                .map(w -> w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w)
                .collect(Collectors.toCollection(HashSet::new));
    }

    /** The words that carry the meaning, as they were typed. */
    static List<String> inOrder(String text) {
        return SPACES.splitAsStream(text.toLowerCase()).filter(w -> !w.isBlank() && !COMMON.contains(w)).toList();
    }
}
