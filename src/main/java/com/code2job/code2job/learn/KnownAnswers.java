package com.code2job.code2job.learn;

import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Finds an answer we already wrote. "What is a constructor?" should never cost an AI request. */
@Component
public class KnownAnswers {

    public record Found(String question, String answer, String code, String path) {
    }

    private record Entry(Found found, Set<String> question, Set<String> all) {
    }

    private static final Set<String> COMMON = new HashSet<>(List.of(("a an the is are am was do does did how what why when where which who can could should would will you your "
            + "i we it its in on of for and or to from with between difference explain tell me about mean means meaning use used using define definition give example please "
            + "kya hai hain hota hoti hote ka ke ki ko mein me aur kaise kyu kyun kyon batao samjhao matlab karte karna se").split(" ")));

    /** Questions about somebody's own code or life need a real look. */
    private static final Pattern PERSONAL = Pattern.compile("(?i)\\b(my|mine|i'm|mera|meri|mere|this (code|program|line|loop|function)|line \\d+|yeh code|ye code)\\b");

    private final List<Entry> entries;

    public KnownAnswers(Content content) {
        entries = content.topics().stream().flatMap(topic -> topic.questions().stream().map(q -> {
            var found = new Found(q.q(), q.a(), q.code(), "/questions/" + topic.slug());
            return new Entry(found, words(q.q()), words(q.q() + " " + topic.slug().replace('-', ' ') + " " + topic.name()));
        })).toList();
    }

    public Optional<Found> find(String question, String subject) {
        Set<String> asked = words(question);
        if (asked.isEmpty() || asked.size() > 7 || PERSONAL.matcher(question).find()) {
            return Optional.empty();
        }
        String home = "/questions/" + (subject == null ? "" : subject);
        return entries.stream()
                .filter(e -> hits(asked, e.question()) > 0)
                .filter(e -> hits(asked, e.all()) >= (asked.size() < 4 ? asked.size() : asked.size() - 1))
                .filter(e -> hits(asked, e.question()) * 2 >= e.question().size())
                .max(Comparator.<Entry>comparingLong(e -> hits(asked, e.question()))
                        .thenComparing(e -> e.found().path().equals(home))
                        .thenComparing(e -> -e.question().size()))
                .map(Entry::found);
    }

    private static long hits(Set<String> asked, Set<String> have) {
        return asked.stream().filter(have::contains).count();
    }

    private static Set<String> words(String text) {
        return Arrays.stream(text.toLowerCase().split("[^\\p{L}\\p{M}\\p{N}+#=]+"))
                .filter(w -> !w.isBlank() && !COMMON.contains(w))
                .map(w -> w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w)
                .collect(Collectors.toSet());
    }
}
