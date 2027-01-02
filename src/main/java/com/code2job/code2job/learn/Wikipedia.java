package com.code2job.code2job.learn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * "What is photosynthesis?" has an answer in Wikipedia, in many languages, without a key. Used when no AI can answer.
 * Only an article about the thing asked counts, never one that just has a word in common. A wrong article would be worse than none.
 */
@Component
public class Wikipedia {

    private static final Logger log = LoggerFactory.getLogger(Wikipedia.class);

    private final JsonMapper json;
    private final String address;
    private final String name;

    /** Wikipedia asks for a break when too many requests come. Until then we ask nothing. */
    private volatile Instant breakUntil = Instant.MIN;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    private final Map<String, Optional<KnownAnswers.Found>> remembered = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Optional<KnownAnswers.Found>> eldest) {
            return size() > 500;
        }
    });

    /** address has {lang} in it. Empty turns Wikipedia off. */
    public Wikipedia(JsonMapper json, @Value("${code2job.wikipedia-url:}") String address, @Value("${code2job.wikipedia-contact:}") String contact) {
        this.json = json;
        this.address = address;
        this.name = "LearningSiteAnswers/1.0" + (contact.isBlank() || contact.matches("https?://(localhost|127\\.).*") ? "" : " (" + contact + ")");
    }

    public Optional<KnownAnswers.Found> find(String question, String lang) {
        Set<String> asked = KnownAnswers.words(question);
        if (address.isBlank() || asked.isEmpty() || asked.size() > 8) {
            return Optional.empty();
        }
        String key = lang + " " + asked.stream().sorted().toList();
        var known = remembered.get(key);
        if (known == null) {
            try {
                known = look(question, asked, lang);
                remembered.put(key, known);
            } catch (Exception problem) {
                if (problem instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                log.warn("Wikipedia did not answer: {} {}", problem.getClass().getSimpleName(), problem.getMessage());
                return Optional.empty();
            }
        }
        return known;
    }

    /** What Wikipedia says around a question, for the AI to read first. Newer than what the AI learned. Empty when nothing is found in time. */
    public String notes(String question, String lang) {
        Set<String> asked = KnownAnswers.words(question).stream().map(Wikipedia::spelled).collect(Collectors.toSet());
        if (address.isBlank() || asked.isEmpty() || asked.size() > 9) {
            return "";
        }
        try {
            return pages(question, lang, Duration.ofSeconds(2)).valueStream().sorted(Comparator.comparingInt(p -> p.path("index").asInt()))
                    .filter(p -> !p.has("pageprops") && !p.path("extract").asString("").isBlank())
                    .filter(p -> title(p).stream().anyMatch(asked::contains)).limit(4)
                    .map(p -> p.path("title").asString() + ": " + shorten(p.path("extract").asString().strip())).collect(Collectors.joining("\n"));
        } catch (Exception problem) {
            if (problem instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.info("No Wikipedia notes: {}", problem.getClass().getSimpleName());
            return "";
        }
    }

    private static String shorten(String text) {
        if (text.length() <= 600) {
            return text;
        }
        // Wikipedia counts sentences by the full stop, and Hindi ends them with a danda.
        String start = text.substring(0, 600);
        int end = Math.max(start.lastIndexOf('।'), Math.max(start.lastIndexOf(". "), start.lastIndexOf('。')));
        return end > 150 ? start.substring(0, end + 1) : start + "…";
    }

    private Optional<KnownAnswers.Found> look(String question, Set<String> asked, String lang) throws Exception {
        // Two words that stand together in the question and in the title are a name: "Don Quijote" in "Don Quijote de la Mancha".
        List<String> typed = KnownAnswers.inOrder(question);
        List<String> names = IntStream.range(1, typed.size()).mapToObj(i -> " " + spelled(typed.get(i - 1) + " " + typed.get(i)) + " ").toList();
        return best(pages(question, lang, Duration.ofSeconds(5)), asked, names);
    }

    private static Optional<KnownAnswers.Found> best(JsonNode pages, Set<String> asked, List<String> names) {
        Set<String> same = asked.stream().map(Wikipedia::spelled).collect(Collectors.toSet());
        return pages.valueStream().filter(p -> !p.has("pageprops") && !p.path("extract").asString("").isBlank())
                // "Apache Kafka" is not the answer to "kafka", and "Capital punishment in France" not to "capital of France". "France" is.
                // "Mercury (planet)" counts when the question says planet too.
                .filter(p -> !title(p).isEmpty() && (same.containsAll(title(p)) || named(p, names) && title(p).stream().filter(w -> !same.contains(w)).count() < 2))
                .sorted(Comparator.comparing((JsonNode p) -> !same.containsAll(title(p))).thenComparingInt(p -> same.containsAll(title(p)) ? -title(p).size() : 0).thenComparingInt(p -> p.path("index").asInt()))
                .map(p -> new KnownAnswers.Found(p.path("title").asString(), shorten(p.path("extract").asString().strip()), null, p.path("fullurl").asString()))
                .findFirst();
    }

    private static Set<String> title(JsonNode page) {
        return KnownAnswers.words(page.path("title").asString()).stream().map(Wikipedia::spelled).collect(Collectors.toSet());
    }

    private static boolean named(JsonNode page, List<String> names) {
        String title = " " + spelled(String.join(" ", KnownAnswers.inOrder(page.path("title").asString()))) + " ";
        return names.stream().anyMatch(title::contains);
    }

    /** भूकंप and भूकम्प are the same word. */
    private static String spelled(String word) {
        return word.replaceAll("[ङञणनम]्(?=[क-म])", "ं");
    }

    private JsonNode pages(String question, String lang, Duration patience) throws Exception {
        if (Instant.now().isBefore(breakUntil)) {
            throw new IllegalStateException("taking a break");
        }
        // "When did Kalidasa live" is in no article word for word. With OR we also find the one about Kalidasa.
        String search = String.join(" OR ", KnownAnswers.inOrder(question));
        URI uri = UriComponentsBuilder.fromUriString(address.replace("{lang}", lang))
                .queryParam("action", "query").queryParam("format", "json").queryParam("formatversion", 2)
                .queryParam("generator", "search").queryParam("gsrlimit", 10).queryParam("gsrsearch", "{search}")
                .queryParam("prop", "extracts|info|pageprops").queryParam("exintro", 1).queryParam("explaintext", 1)
                .queryParam("exsentences", 4).queryParam("exlimit", 10).queryParam("inprop", "url").queryParam("ppprop", "disambiguation")
                .encode().buildAndExpand(search).toUri();
        var request = HttpRequest.newBuilder(uri).timeout(patience).header("User-Agent", name).build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 429) {
            long seconds = response.headers().firstValue("Retry-After").filter(s -> s.matches("\\d{1,4}")).map(Long::parseLong).orElse(60L);
            breakUntil = Instant.now().plusSeconds(seconds);
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("status " + response.statusCode());
        }
        return json.readTree(response.body()).path("query").path("pages");
    }
}
