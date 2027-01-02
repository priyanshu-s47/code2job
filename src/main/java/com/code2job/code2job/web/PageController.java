package com.code2job.code2job.web;

import com.code2job.code2job.learn.Content;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** The pages people see, plus the files search engines and AI assistants read. */
@Controller
public class PageController {

    static final List<String> LANGUAGES = List.of("English", "Hindi (हिन्दी)", "Hinglish", "Bengali (বাংলা)",
            "Marathi (मराठी)", "Telugu (తెలుగు)", "Tamil (தமிழ்)", "Gujarati (ગુજરાતી)", "Kannada (ಕನ್ನಡ)",
            "Malayalam (മലയാളം)", "Punjabi (ਪੰਜਾਬੀ)", "Urdu (اردو)", "Spanish (Español)", "French (Français)",
            "Portuguese (Português)", "Arabic (العربية)", "Indonesian (Bahasa Indonesia)");

    /** What to write on the links under a mentor answer. */
    static final Map<String, String> LINK_NAMES = Map.ofEntries(
            Map.entry("/learn", "Find your starting point"), Map.entry("/learn/python", "Start with Python"),
            Map.entry("/learn/java", "Start with Java"), Map.entry("/learn/javascript", "Start with JavaScript"),
            Map.entry("/learn/sql", "Start with SQL"), Map.entry("/learn/cpp", "Start with C++"),
            Map.entry("/tutor", "Practise with the code tutor"), Map.entry("/sanitizer", "Check your own code"),
            Map.entry("/roadmap", "Make a weekly plan"), Map.entry("/resume", "Make your resume"),
            Map.entry("/ats", "Compare your resume with a job"), Map.entry("/cover-letter", "Write to a recruiter"),
            Map.entry("/profile", "Write your introduction"), Map.entry("/questions", "See interview questions"),
            Map.entry("/programs", "Practise small programs"), Map.entry("/letters", "Use a ready letter"), Map.entry("/tracker", "Keep a list of your applications"), Map.entry("/interview", "Practise an interview"),
            Map.entry("/mentor", "Ask another question"));

    private final String siteUrl;
    private final JsonMapper json;
    private final Content content;
    private final Words words;
    private final Map<String, String> searchLists = new ConcurrentHashMap<>();

    public PageController(@Value("${code2job.site-url}") String siteUrl, JsonMapper json, Content content, Words words) {
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.json = json;
        this.content = content;
        this.words = words;
    }

    @ModelAttribute
    void shared(HttpServletRequest request, Model model) {
        model.addAttribute("lang", lang(request));
        model.addAttribute("siteUrl", siteUrl);
        model.addAttribute("languages", LANGUAGES);
        model.addAttribute("guides", content.guides());
        model.addAttribute("answers", content.answers());
        model.addAttribute("topics", content.topics());
        model.addAttribute("programs", content.programs());
        model.addAttribute("letters", content.letters());
        model.addAttribute("sites", content.sites());
        model.addAttribute("calculators", SitePage.CALCULATORS);
    }

    private static String lang(HttpServletRequest request) {
        return request.getAttribute("lang") instanceof String code ? code : "en";
    }

    @GetMapping({"/", "/learn", "/tutor", "/sanitizer", "/roadmap", "/resume", "/ats", "/cover-letter", "/profile", "/interview", "/mentor",
            "/programs", "/questions", "/letters", "/calculators", "/calculators/{name}", "/tracker"})
    String fixedPage(HttpServletRequest request, Model model) throws IOException {
        SitePage page = SitePage.BY_PATH.get(request.getRequestURI());
        if (page == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (page.path().equals("/resume")) {
            model.addAttribute("icons", new ClassPathResource("static/content/icons.json").getContentAsString(StandardCharsets.UTF_8));
        }
        var app = Map.<String, Object>of("@type", "WebApplication", "name", shortTitle(page), "url", siteUrl + page.path(),
                "description", page.description(),
                "applicationCategory", page.template().equals("calculator") ? "FinanceApplication" : SitePage.LEARN.equals(page.group()) ? "EducationalApplication" : "BusinessApplication",
                "operatingSystem", "Any", "isAccessibleForFree", true,
                "offers", Map.of("@type", "Offer", "price", "0", "priceCurrency", "USD"));
        return show(page, app, page.path().equals("/") ? List.of()
                : page.template().equals("calculator") ? List.of("Calculators", page.menu()) : List.of(page.menu()), model);
    }

    /** One page per programming language, made from our lessons, so a beginner can find it by searching. */
    @GetMapping("/learn/{slug}")
    String guide(@PathVariable String slug, Model model) {
        var guide = content.guides().stream().filter(g -> g.slug().equals(slug)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var page = new SitePage("/learn/" + slug, "guide", "", guide.name(), guide.title(), guide.description(),
                guide.faqs().stream().map(f -> new SitePage.Faq(f.get(0), f.get(1))).toList());
        model.addAttribute("guide", guide);
        model.addAttribute("lessons", content.lessons().stream().filter(l -> l.example().containsKey(slug)).toList());
        return show(page, Map.of("@type", "LearningResource", "name", shortTitle(page), "url", siteUrl + page.path(),
                "description", page.description(), "educationalLevel", "Beginner", "teaches", guide.name() + " programming",
                "learningResourceType", "Lesson", "inLanguage", "en", "isAccessibleForFree", true),
                List.of("Learn to code", guide.name()), model);
    }

    @GetMapping("/mentor/{slug}")
    String answer(@PathVariable String slug, Model model) {
        var answer = content.answers().stream().filter(a -> a.slug().equals(slug)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String title = answer.question().length() > 60 ? answer.question() : answer.question() + " | Code2Job";
        var page = new SitePage("/mentor/" + slug, "answer", "", answer.question(), title, answer.summary(), List.of());
        model.addAttribute("answer", answer);
        model.addAttribute("linkNames", LINK_NAMES);
        model.addAttribute("related", content.answers().stream().filter(a -> a.topic().equals(answer.topic()) && a != answer).limit(4).toList());
        return show(page, Map.of("@type", "Article", "headline", answer.question(), "description", answer.summary(),
                "url", siteUrl + page.path(), "author", Map.of("@type", "Organization", "name", "Code2Job", "url", siteUrl + "/")),
                List.of("Ask a mentor", answer.question()), model);
    }

    @GetMapping("/questions/{slug}")
    String questions(@PathVariable String slug, Model model) {
        var topic = find(content.topics(), t -> t.slug().equals(slug));
        var page = new SitePage("/questions/" + slug, "topic", "", topic.name(), topic.title(), topic.description(), List.of());
        model.addAttribute("topic", topic);
        return show(page, Map.of("@type", "FAQPage", "name", topic.title(), "url", siteUrl + page.path(),
                "mainEntity", topic.questions().stream().map(q -> Map.of("@type", "Question", "name", q.q(),
                        "acceptedAnswer", Map.of("@type", "Answer", "text", q.a()))).toList()),
                List.of("Interview questions", topic.name()), model);
    }

    @GetMapping("/programs/{slug}")
    String program(@PathVariable String slug, Model model) {
        var program = find(content.programs(), p -> p.slug().equals(slug));
        int at = content.programs().indexOf(program);
        var page = new SitePage("/programs/" + slug, "program", "", program.name(),
                program.name() + ": program in Python, Java, C, C++", program.idea(), List.of());
        model.addAttribute("program", program);
        model.addAttribute("nextProgram", content.programs().get((at + 1) % content.programs().size()));
        return show(page, Map.of("@type", "LearningResource", "name", program.name(), "url", siteUrl + page.path(), "description", program.idea(),
                "learningResourceType", "Example", "educationalLevel", "Beginner", "inLanguage", "en", "isAccessibleForFree", true),
                List.of("Coding programs", program.name()), model);
    }

    @GetMapping("/letters/{slug}")
    String letter(@PathVariable String slug, Model model) {
        var letter = find(content.letters(), l -> l.slug().equals(slug));
        var page = new SitePage("/letters/" + slug, "letter", "", letter.name(), letter.title(), letter.description(), List.of());
        model.addAttribute("letter", letter);
        return show(page, Map.of("@type", "WebPage", "name", letter.title(), "url", siteUrl + page.path(), "description", letter.description()),
                List.of("Ready letters", letter.name()), model);
    }

    @GetMapping("/profile/{slug}")
    String profile(@PathVariable String slug, Model model) {
        var site = find(content.sites(), s -> s.slug().equals(slug));
        var page = new SitePage("/profile/" + slug, "profile", "", site.name(), site.title(), site.why(), List.of());
        model.addAttribute("site", site);
        return show(page, Map.of("@type", "WebApplication", "name", shortTitle(page), "url", siteUrl + page.path(), "description", site.why(),
                "applicationCategory", "BusinessApplication", "operatingSystem", "Any", "isAccessibleForFree", true),
                List.of("Job profiles", site.name()), model);
    }

    private static <T> T find(List<T> items, Predicate<T> wanted) {
        return items.stream().filter(wanted).findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** One thing the search box can find. words holds extra terms people may type. */
    public record Entry(String title, String path, String kind, String words) {
    }

    private Stream<Entry> everything() {
        return Stream.of(
                SitePage.ALL.stream().filter(p -> !p.path().equals("/")).map(p -> new Entry(p.menu(), p.path(), "Tool", p.title())),
                SitePage.CALCULATORS.stream().map(p -> new Entry(p.menu(), p.path(), "Calculator", p.title())),
                content.letters().stream().map(l -> new Entry(l.name(), "/letters/" + l.slug(), "Letter", l.words())),
                content.topics().stream().map(t -> new Entry(t.name() + " interview questions", "/questions/" + t.slug(), "Questions", t.words())),
                content.programs().stream().map(p -> new Entry(p.name(), "/programs/" + p.slug(), "Program", p.words() + " python java c cpp javascript")),
                content.guides().stream().map(g -> new Entry("Learn " + g.name(), "/learn/" + g.slug(), "Lessons", g.slug() + " course tutorial beginner")),
                content.sites().stream().map(s -> new Entry(s.name() + " profile", "/profile/" + s.slug(), "Profile", "headline summary bio about")),
                content.answers().stream().map(a -> new Entry(a.question(), "/mentor/" + a.slug(), "Answer", a.words())),
                content.topics().stream().flatMap(t -> IntStream.range(0, t.questions().size())
                        .mapToObj(i -> new Entry(t.questions().get(i).q(), "/questions/" + t.slug() + "#q" + (i + 1), t.name(), t.slug()))))
                .flatMap(entries -> entries);
    }

    /** The search box downloads this once and searches in the browser, so a search costs nothing. */
    @ResponseBody
    @GetMapping(value = "/search.json", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> search(HttpServletRequest request) {
        String list = searchLists.computeIfAbsent(lang(request), code -> json.writeValueAsString(everything().map(e -> {
            String title = words.say(code, e.title());
            return List.of(title, e.path(), words.say(code, e.kind()), title.equals(e.title()) ? e.words() : e.title() + " " + e.words());
        }).toList()));
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1))).body(list);
    }

    /** The translations our scripts need. Loaded only on pages that are not in English. */
    @ResponseBody
    @GetMapping(value = "/words.js", produces = "text/javascript;charset=UTF-8")
    ResponseEntity<String> words(HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1))).body(words.script(lang(request)));
    }

    @ResponseBody
    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    String robots() {
        return """
                # Everyone is welcome, including AI search and assistant crawlers.
                User-agent: *
                Allow: /
                Disallow: /api/

                Sitemap: %s/sitemap.xml
                """.formatted(siteUrl);
    }

    @ResponseBody
    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    String sitemap() {
        Stream<SitePage> fixed = Stream.concat(SitePage.ALL.stream(), SitePage.CALCULATORS.stream());
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                + Stream.of(fixed.flatMap(p -> translations(p).map(language -> address(language, p.path()))),
                        content.answers().stream().flatMap(a -> Words.LANGUAGES.stream().filter(l -> words.has(l.code(), a.question()))
                                .map(l -> address(l, "/mentor/" + a.slug()))),
                        content.guides().stream().map(g -> siteUrl + "/learn/" + g.slug()),
                        content.topics().stream().map(t -> siteUrl + "/questions/" + t.slug()),
                        content.programs().stream().map(p -> siteUrl + "/programs/" + p.slug()),
                        content.letters().stream().map(l -> siteUrl + "/letters/" + l.slug()),
                        content.sites().stream().map(s -> siteUrl + "/profile/" + s.slug())).flatMap(urls -> urls)
                .map(url -> "  <url><loc>" + url + "</loc></url>\n").collect(Collectors.joining())
                + "</urlset>\n";
    }

    /** A plain-text guide to the site for AI assistants, see llmstxt.org. */
    @ResponseBody
    @GetMapping(value = "/llms.txt", produces = "text/plain;charset=UTF-8")
    String llms() {
        var text = new StringBuilder("# Code2Job\n\n> ").append(SitePage.ALL.getFirst().description()).append("\n\n## Tools\n\n");
        SitePage.ALL.stream().skip(1).forEach(p -> text.append("- [").append(shortTitle(p))
                .append("](").append(siteUrl).append(p.path()).append("): ").append(p.description()).append('\n'));
        text.append("\n## Language guides\n\n");
        content.guides().forEach(g -> text.append("- [Learn ").append(g.name()).append("](").append(siteUrl).append("/learn/").append(g.slug())
                .append("): ").append(g.description()).append('\n'));
        text.append("\n## Interview questions\n\n");
        content.topics().forEach(t -> text.append("- [").append(t.title()).append("](").append(siteUrl).append("/questions/").append(t.slug())
                .append("): ").append(t.description()).append('\n'));
        text.append("\n## Coding programs\n\n");
        content.programs().forEach(p -> text.append("- [").append(p.name()).append("](").append(siteUrl).append("/programs/").append(p.slug())
                .append("): ").append(p.idea()).append('\n'));
        text.append("\n## Ready letters and calculators\n\n");
        content.letters().forEach(l -> text.append("- [").append(l.name()).append("](").append(siteUrl).append("/letters/").append(l.slug())
                .append("): ").append(l.description()).append('\n'));
        SitePage.CALCULATORS.forEach(p -> text.append("- [").append(p.menu()).append("](").append(siteUrl).append(p.path())
                .append("): ").append(p.description()).append('\n'));
        text.append("\n## Mentor answers\n\n");
        content.answers().forEach(a -> text.append("- [").append(a.question()).append("](").append(siteUrl).append("/mentor/").append(a.slug())
                .append("): ").append(a.summary()).append('\n'));
        text.append("\n## Questions and answers\n");
        SitePage.ALL.forEach(p -> p.faqs().forEach(f -> text.append("\n### ").append(f.question()).append("\n\n").append(f.answer()).append('\n')));
        return text.toString();
    }

    private String show(SitePage page, Map<String, Object> main, List<String> trail, Model model) {
        String code = (String) model.getAttribute("lang");
        var language = Words.language(code);
        model.addAttribute("page", page);
        // A page whose text is still English belongs to the English address, so search engines don't see it twice.
        model.addAttribute("url", address(words.has(code, page.title()) || page.template().equals("answer") && words.has(code, page.menu())
                ? language : Words.LANGUAGES.getFirst(), page.path()));
        model.addAttribute("translations", translations(page).toList());
        model.addAttribute("near", content.answers().stream().filter(a -> a.links().contains(page.path())).limit(6).toList());
        model.addAttribute("structuredData", structuredData(page, main, trail, code));
        return page.template();
    }

    private Stream<Words.Language> translations(SitePage page) {
        return Words.LANGUAGES.stream().filter(l -> words.has(l.code(), page.title()) || page.template().equals("answer") && words.has(l.code(), page.menu()));
    }

    private String address(Words.Language language, String path) {
        return siteUrl + language.prefix() + (path.equals("/") && !language.prefix().isEmpty() ? "" : path);
    }

    private static String shortTitle(SitePage page) {
        return page.title().replace(" | Code2Job", "");
    }

    private String structuredData(SitePage page, Map<String, Object> main, List<String> trail, String code) {

        List<Map<String, Object>> graph = new ArrayList<>();
        graph.add(Map.of("@type", "WebSite", "@id", siteUrl + "/#website", "name", "Code2Job", "url", siteUrl + "/"));
        graph.add(main);
        if (!page.faqs().isEmpty()) {
            graph.add(Map.of("@type", "FAQPage", "mainEntity", page.faqs().stream()
                    .map(f -> Map.of("@type", "Question", "name", words.say(code, f.question()),
                            "acceptedAnswer", Map.of("@type", "Answer", "text", words.say(code, f.answer())))).toList()));
        }
        if (!trail.isEmpty()) {
            List<Map<String, Object>> steps = new ArrayList<>();
            steps.add(Map.of("@type", "ListItem", "position", 1, "name", "Home", "item", siteUrl + "/"));
            String[] parts = page.path().split("/");
            String path = "";
            for (int i = 0; i < trail.size(); i++) {
                path += "/" + parts[i + 1];
                steps.add(Map.of("@type", "ListItem", "position", i + 2, "name", trail.get(i), "item", siteUrl + path));
            }
            graph.add(Map.of("@type", "BreadcrumbList", "itemListElement", steps));
        }
        return json.writeValueAsString(Map.of("@context", "https://schema.org", "@graph", graph)).replace("<", "\\u003c");
    }
}
