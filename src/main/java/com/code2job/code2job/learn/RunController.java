package com.code2job.code2job.learn;

import com.code2job.code2job.ai.AiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Predicate;

/**
 * Runs code in languages a browser cannot run. The program never touches our server: it goes to
 * Wandbox, a free public compiler. Python, JavaScript, SQL and HTML do not come here at all,
 * they run inside the visitor's own browser.
 */
@RestController
public class RunController {

    private static final Logger log = LoggerFactory.getLogger(RunController.class);
    private static final int MAX_OUTPUT = 20_000;
    private static final String STOPPED = "Your program was stopped. It ran too long or used too much memory. Look for a loop that never ends.";

    public record RunRequest(
            @NotBlank(message = "Choose a programming language.") @Size(max = 20) String language,
            @NotBlank(message = "Write some code first.") @Size(max = 20_000, message = "Keep the program under 20,000 characters.") String code,
            @Size(max = 5000, message = "Keep the input under 5,000 characters.") String input) {
    }

    /** ask is only filled when the compiler is tired of our server: the browser can then send the same program itself. */
    public record RunResult(boolean ok, String output, String error, Ask ask) {
    }

    public record Ask(String url, Map<String, String> body) {
    }

    /** The compiler allows each address only so many programs a minute. */
    private static class Busy extends IOException {
        Busy() {
            super("status 429");
        }
    }

    /** known is used when the list of compilers cannot be loaded. fits picks a newer one from that list. */
    private record Compiler(String group, String known, Predicate<String> fits) {
    }

    private static final Map<String, Compiler> COMPILERS = Map.of(
            "java", new Compiler("Java", "openjdk-jdk-22+36", n -> n.startsWith("openjdk")),
            "c", new Compiler("C", "gcc-13.2.0-c", n -> n.startsWith("gcc")),
            "cpp", new Compiler("C++", "gcc-13.2.0", n -> n.startsWith("gcc")),
            "csharp", new Compiler("C#", "mono-6.12.0.199", n -> n.startsWith("mono")),
            "go", new Compiler("Go", "go-1.27.4", n -> true),
            "rust", new Compiler("Rust", "rust-1.100.0", n -> true),
            "php", new Compiler("PHP", "php-8.3.12", n -> true),
            "ruby", new Compiler("Ruby", "ruby-4.0.2", n -> true),
            "typescript", new Compiler("TypeScript", "typescript-5.6.2", n -> true),
            "swift", new Compiler("Swift", "swift-6.0.1", n -> true));

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper json;
    private final String url;

    /** A free service deserves good manners: only a few programs at the same time. */
    private final Semaphore slots = new Semaphore(6);
    private final Map<String, String> newest = new ConcurrentHashMap<>();

    /** Most beginners press Run on the same example, so the last answers are kept and given again. */
    private final Map<RunRequest, RunResult> remembered = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<RunRequest, RunResult> eldest) {
            return size() > 300;
        }
    });

    public RunController(JsonMapper json, @Value("${code2job.runner-url}") String url) {
        this.json = json;
        this.url = url.replaceAll("/+$", "");
    }

    @PostMapping("/api/run")
    public RunResult run(@Valid @RequestBody RunRequest request) {

        Compiler compiler = COMPILERS.get(request.language());
        if (compiler == null) {
            throw new IllegalArgumentException("This language cannot be run here yet.");
        }
        RunResult before = remembered.get(request);
        if (before != null) {
            return before;
        }
        Map<String, String> body = Map.of(
                "compiler", nameOf(compiler),
                "code", request.language().equals("java") ? withoutPublicClasses(request.code()) : request.code(),
                "stdin", request.input() == null ? "" : request.input());
        RunResult askYourself = new RunResult(false, "", "", new Ask(url + "/compile.json", body));
        if (!slots.tryAcquire()) {
            return askYourself;
        }
        try {
            RunResult result = result(send(HttpRequest.newBuilder(URI.create(url + "/compile.json"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))), 75));
            if (result.error().contains("failed to exec pid1")) {
                // The compiler itself is broken over there. The learner did nothing wrong, and it may work again later.
                throw new AiException(HttpStatus.BAD_GATEWAY,
                        "The free compiler cannot start this language at the moment. Your code is fine and still here. Try again later.", null);
            }
            if (!result.error().equals(STOPPED)) {
                remembered.put(request, result);
            }
            return result;
        } catch (Busy e) {
            return askYourself;
        } catch (IOException e) {
            log.warn("The code runner failed: {}", e.toString());
            throw new AiException(HttpStatus.BAD_GATEWAY,
                    "The compiler service did not answer. Your code is still here. Try again in a minute, or practise Python, JavaScript or SQL, which run in your browser.", e);
        } finally {
            slots.release();
        }
    }

    static RunResult result(JsonNode reply) {
        String output = shorten(reply.path("program_output").asString(""));
        String error = (reply.path("compiler_error").asString("") + reply.path("program_error").asString("")).strip();
        boolean ok = reply.path("status").asString("").equals("0") && reply.path("signal").asString("").isEmpty();
        if (!ok && error.isEmpty()) {
            error = STOPPED;
        }
        return new RunResult(ok, output, shorten(error), null);
    }

    /** The service saves the file as prog.java, and Java wants a public class to match its file name. */
    static String withoutPublicClasses(String code) {
        return code.replaceAll("(?m)^(\\s*)public\\s+((?:final\\s+|abstract\\s+)?(?:class|interface|enum|record)\\s)", "$1$2");
    }

    private String nameOf(Compiler wanted) {
        if (newest.isEmpty()) {
            try {
                for (JsonNode item : send(HttpRequest.newBuilder(URI.create(url + "/list.json")), 15)) {
                    String name = item.path("name").asString("");
                    COMPILERS.values().stream()
                            .filter(c -> c.group().equals(item.path("language").asString("")) && !name.contains("head") && c.fits().test(name))
                            .forEach(c -> newest.putIfAbsent(c.group(), name));
                }
            } catch (IOException e) {
                log.warn("The list of compilers could not be loaded: {}", e.toString());
            }
        }
        return newest.getOrDefault(wanted.group(), wanted.known());
    }

    private JsonNode send(HttpRequest.Builder request, int seconds) throws IOException {
        try {
            var reply = http.send(request.timeout(Duration.ofSeconds(seconds)).build(), HttpResponse.BodyHandlers.ofString());
            if (reply.statusCode() == 429) {
                throw new Busy();
            }
            if (reply.statusCode() != 200) {
                throw new IOException("status " + reply.statusCode());
            }
            return json.readTree(reply.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }

    private static String shorten(String text) {
        return text.length() <= MAX_OUTPUT ? text : text.substring(0, MAX_OUTPUT) + "\n... the rest was cut off";
    }
}
