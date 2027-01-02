package com.code2job.code2job.web;

import com.code2job.code2job.ai.AiClient;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
            "Portuguese (Português)", "Arabic (العربية)", "Indonesian (Bahasa Indonesia)", "Banglish (Bengali in English letters)",
            "Minglish (Marathi in English letters)", "Tenglish (Telugu in English letters)", "Tanglish (Tamil in English letters)",
            "Gujlish (Gujarati in English letters)", "Spanglish (Spanish mixed with English)");

    /** What to write on the links under a mentor answer. */
    static final Map<String, String> LINK_NAMES = Map.ofEntries(
            Map.entry("/learn", "Find your starting point"), Map.entry("/learn/python", "Start with Python"),
            Map.entry("/learn/java", "Start with Java"), Map.entry("/learn/javascript", "Start with JavaScript"),
            Map.entry("/learn/sql", "Start with SQL"), Map.entry("/learn/cpp", "Start with C++"),
            Map.entry("/dsa", "Learn DSA step by step"), Map.entry("/tutor", "Practise with the code tutor"), Map.entry("/sanitizer", "Check your own code"),
            Map.entry("/roadmap", "Make a weekly plan"), Map.entry("/resume", "Make your resume"),
            Map.entry("/ats", "Compare your resume with a job"), Map.entry("/cover-letter", "Write to a recruiter"),
            Map.entry("/profile", "Write your introduction"), Map.entry("/questions", "See interview questions"),
            Map.entry("/programs", "Practise small programs"), Map.entry("/letters", "Use a ready letter"), Map.entry("/tracker", "Keep a list of your applications"), Map.entry("/interview", "Practise an interview"),
            Map.entry("/mentor", "Ask another question"));

    private final String siteUrl;
    private final JsonMapper json;
    private final Content content;
    private final Words words;
    private final AiClient ai;
    private final String googleCode;
    private final Map<String, String> searchLists = new ConcurrentHashMap<>();

    public PageController(@Value("${code2job.site-url}") String siteUrl, @Value("${code2job.google-site-verification:}") String googleCode, JsonMapper json, Content content, Words words, AiClient ai) {
        this.ai = ai;
        this.googleCode = googleCode;
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.json = json;
        this.content = content;
        this.words = words;
    }

    @ModelAttribute
    void shared(HttpServletRequest request, Model model) {
        model.addAttribute("lang", lang(request));
        model.addAttribute("siteUrl", siteUrl);
        model.addAttribute("ai", ai.ready());
        model.addAttribute("googleCode", googleCode);
        model.addAttribute("languages", LANGUAGES);
        model.addAttribute("guides", content.guides());
        model.addAttribute("answers", content.answers());
        model.addAttribute("topics", content.topics());
        model.addAttribute("dsa", content.dsa());
        model.addAttribute("programs", content.programs());
        model.addAttribute("letters", content.letters());
        model.addAttribute("sites", content.sites());
        model.addAttribute("calculators", SitePage.CALCULATORS);
    }

    private static final Set<String> MONEY = Set.of("in-hand-salary", "salary-hike", "gratuity");
    private static final Set<String> MARKS = Set.of("cgpa-to-percentage", "sgpa-to-cgpa", "percentage", "attendance");

    private static String lang(HttpServletRequest request) {
        return request.getAttribute("lang") instanceof String code ? code : "en";
    }

    @GetMapping({"/", "/learn", "/dsa", "/tutor", "/sanitizer", "/roadmap", "/resume", "/ats", "/cover-letter", "/profile", "/interview", "/mentor",
            "/programs", "/questions", "/letters", "/calculators", "/calculators/{name}", "/tracker"})
    String fixedPage(HttpServletRequest request, Model model) throws IOException {
        SitePage page = SitePage.BY_PATH.get(request.getRequestURI());
        if (page == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (page.path().equals("/resume")) {
            model.addAttribute("icons", new ClassPathResource("static/content/icons.json").getContentAsString(StandardCharsets.UTF_8));
        }
        String calculator = page.template().equals("calculator") ? page.path().substring("/calculators/".length()) : "";
        if (!calculator.isEmpty()) {
            model.addAttribute("counted", content.counted().get(calculator));
        }
        var app = Map.<String, Object>of("@type", "WebApplication", "name", shortTitle(page), "url", siteUrl + page.path(),
                "description", page.description(),
                "applicationCategory", calculator.isEmpty() ? SitePage.LEARN.equals(page.group()) ? "EducationalApplication" : "BusinessApplication"
                        : MONEY.contains(calculator) ? "FinanceApplication" : MARKS.contains(calculator) ? "EducationalApplication" : "UtilitiesApplication",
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
        model.addAttribute("course", content.course(slug));
        return show(page, Map.of("@type", "LearningResource", "name", shortTitle(page), "url", siteUrl + page.path(),
                "description", page.description(), "educationalLevel", "Beginner", "teaches", guide.name() + " programming",
                "learningResourceType", "Lesson", "inLanguage", "en", "isAccessibleForFree", true),
                List.of("Learn to code", guide.name()), model);
    }

    @GetMapping("/learn/{slug}/{name}")
    String courseTopic(@PathVariable String slug, @PathVariable String name, Model model) {
        var guide = find(content.guides(), g -> g.slug().equals(slug));
        var topics = content.course(slug);
        var topic = find(topics, t -> t.slug().equals(name));
        int at = topics.indexOf(topic);
        var page = new SitePage("/learn/" + slug + "/" + name, "course-topic", "", topic.name(), courseTitle(topic, guide),
                describe(model, topic.line(), "Learn it in " + guide.name() + " with a moving example and 15 problems that check your code."),
                topic.doubts().stream().map(d -> new SitePage.Faq(d.get(0), d.get(1))).toList());
        model.addAttribute("guide", guide);
        model.addAttribute("topic", topic);
        model.addAttribute("before", at == 0 ? null : topics.get(at - 1));
        model.addAttribute("after", at == topics.size() - 1 ? null : topics.get(at + 1));
        model.addAttribute("number", at + 1);
        model.addAttribute("count", topics.size());
        // The demo is shown in the chosen language if it has one, otherwise in Python.
        model.addAttribute("demoIn", topic.langs().contains(slug) ? slug : topic.langs().getFirst());
        model.addAttribute("view", inPage(topic.view()));
        return show(page, topic.picture(), lesson(page, topic.name(), "Lesson", guide.name() + " programming"), List.of("Learn to code", guide.name(), topic.name()), model);
    }

    @GetMapping("/learn/{slug}/{name}/{task}")
    String courseProblem(@PathVariable String slug, @PathVariable String name, @PathVariable String task, Model model) throws IOException {
        var guide = find(content.guides(), g -> g.slug().equals(slug));
        var topic = find(content.course(slug), t -> t.slug().equals(name));
        var problem = find(topic.problems(), p -> p.slug().equals(task));
        int at = topic.problems().indexOf(problem);
        boolean sql = slug.equals("sql");
        var page = new SitePage("/learn/" + slug + "/" + name + "/" + task, "course-problem", "", problem.name(), courseTitle(problem, guide),
                describe(model, problem.teaches(), "Practice it in " + guide.name() + ": the page checks your code, gives hints and explains the answer."), List.of());
        model.addAttribute("guide", guide);
        model.addAttribute("topic", topic);
        model.addAttribute("problem", problem);
        model.addAttribute("number", at + 1);
        model.addAttribute("next", at + 1 < topic.problems().size() ? topic.problems().get(at + 1) : null);
        model.addAttribute("others", content.guides().stream().filter(g -> topic.code().containsKey(g.slug())).toList());
        // Our answer in this language, or in the ones we have.
        model.addAttribute("answers", problem.answer().containsKey(slug) ? List.of(slug) : List.copyOf(problem.answer().keySet()));
        Map<String, Object> data = new LinkedHashMap<>(Map.of("course", slug, "topic", name, "slug", task, "tests", problem.tests(), "slips", slips(problem, (String) model.getAttribute("lang")),
                "ordered", Boolean.TRUE.equals(problem.ordered()), "after", problem.after() == null ? "" : problem.after(), "start", problem.start().getOrDefault(slug, guide.starter())));
        if (sql) {
            JsonNode shops = json.readTree(new ClassPathResource("content/course/shops.json").getContentAsByteArray());
            data.put("shops", Map.of("setup", shops.get("setup")));
            data.put("start", problem.start().getOrDefault(slug, "-- Write your query here\n"));
            model.addAttribute("shops", shops.get("tables"));
        }
        model.addAttribute("data", inPage(data));
        String shown = show(page, problem.story(), lesson(page, problem.name(), "Practice problem", guide.name() + " programming"),
                List.of("Learn to code", guide.name(), topic.name(), problem.name()), model);
        if (!problem.answer().containsKey(slug)) {
            // Without an answer of its own this page is a copy for a search engine. It gets the page that has the answers.
            String original = List.copyOf(problem.answer().keySet()).getFirst();
            model.addAttribute("url", siteUrl + "/learn/" + original + "/" + name + "/" + task);
            model.addAttribute("translations", List.of());
        }
        return shown;
    }

    /** What we say about a typical mistake, in the visitor's language, and the output that gives it away. */
    private List<List<Object>> slips(Content.CourseProblem problem, String code) {
        return problem.slips().valueStream().map(s -> List.<Object>of(words.say(code, s.get(0).asString()), s.get(1))).toList();
    }

    /** The text under the title in a search result: what it is, and what you can do here. Already in the visitor's language. */
    private String describe(Model model, String what, String here) {
        String code = (String) model.getAttribute("lang");
        return words.say(code, what).replace("`", "") + " " + words.say(code, here);
    }

    static String courseTitle(Content.CourseTopic topic, Content.Guide guide) {
        return topic.name() + " in " + guide.name() + ", in simple words, with 15 practice problems";
    }

    static String courseTitle(Content.CourseProblem problem, Content.Guide guide) {
        return problem.name() + (problem.name().endsWith("?") ? " " : ": ") + guide.name() + " practice with explanation and solution";
    }

    @GetMapping("/mentor/{slug}")
    String answer(@PathVariable String slug, Model model) {
        var answer = content.answers().stream().filter(a -> a.slug().equals(slug)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String question = words.say((String) model.getAttribute("lang"), answer.question());
        String title = question.length() > 60 ? question : question + " | Code2Job";
        var page = new SitePage("/mentor/" + slug, "answer", "", answer.question(), title, answer.summary(), List.of());
        model.addAttribute("answer", answer);
        model.addAttribute("linkNames", LINK_NAMES);
        model.addAttribute("related", content.answers().stream().filter(a -> a.topic().equals(answer.topic()) && a != answer).limit(4).toList());
        return show(page, answer.summary(), Map.of("@type", "Article", "headline", answer.question(), "description", answer.summary(),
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

    private static String programTitle(Content.Program program) {
        return program.name() + ": program in Python, Java, C, C++";
    }

    @GetMapping("/programs/{slug}")
    String program(@PathVariable String slug, Model model) {
        var program = find(content.programs(), p -> p.slug().equals(slug));
        int at = content.programs().indexOf(program);
        var page = new SitePage("/programs/" + slug, "program", "", program.name(),
                programTitle(program), program.idea(), List.of());
        model.addAttribute("program", program);
        model.addAttribute("nextProgram", content.programs().get((at + 1) % content.programs().size()));
        return show(page, program.idea(), Map.of("@type", "LearningResource", "name", program.name(), "url", siteUrl + page.path(), "description", program.idea(),
                "learningResourceType", "Example", "educationalLevel", "Beginner", "inLanguage", "en", "isAccessibleForFree", true),
                List.of("Coding programs", program.name()), model);
    }

    @GetMapping("/dsa/{slug}")
    String dsaTopic(@PathVariable String slug, Model model) {
        var topics = content.dsa();
        var topic = find(topics, t -> t.slug().equals(slug));
        int at = topics.indexOf(topic);
        var page = new SitePage("/dsa/" + slug, "dsa-topic", "", topic.name(), dsaTitle(topic),
                describe(model, topic.line(), "A moving picture and 15 problems that check your code."),
                topic.doubts().stream().map(d -> new SitePage.Faq(d.get(0), d.get(1))).toList());
        model.addAttribute("topic", topic);
        model.addAttribute("before", at == 0 ? null : topics.get(at - 1));
        model.addAttribute("after", at == topics.size() - 1 ? null : topics.get(at + 1));
        model.addAttribute("number", at + 1);
        model.addAttribute("view", inPage(topic.view()));
        return show(page, topic.picture(), lesson(page, topic.name(), "Lesson", "Data structures and algorithms"), List.of("DSA", topic.name()), model);
    }

    @GetMapping("/dsa/{slug}/{name}")
    String dsaProblem(@PathVariable String slug, @PathVariable String name, Model model) {
        var topic = find(content.dsa(), t -> t.slug().equals(slug));
        var problem = find(topic.problems(), p -> p.slug().equals(name));
        int at = topic.problems().indexOf(problem);
        var page = new SitePage("/dsa/" + slug + "/" + name, "dsa-problem", "", problem.name(), dsaTitle(problem),
                describe(model, problem.teaches(), "The page checks your code, gives hints and explains the answer."), List.of());
        model.addAttribute("topic", topic);
        model.addAttribute("problem", problem);
        model.addAttribute("number", at + 1);
        model.addAttribute("example", IntStream.range(0, problem.params().size())
                .mapToObj(i -> List.of(problem.params().get(i).getFirst(), readable(problem.tests().get(0).get(0).get(i)))).toList());
        model.addAttribute("answer", readable(problem.tests().get(0).get(1)));
        model.addAttribute("next", at + 1 < topic.problems().size() ? topic.problems().get(at + 1) : null);
        model.addAttribute("data", inPage(Map.of("topic", slug, "slug", name, "fn", problem.fn(), "params", problem.params(),
                "returns", problem.returns(), "tests", problem.tests())));
        return show(page, problem.story(), lesson(page, problem.name(), "Practice problem", "Data structures and algorithms"), List.of("DSA", topic.name(), problem.name()), model);
    }

    private static String readable(JsonNode value) {
        return value.toString().replace(",", ", ");
    }

    static String dsaTitle(Content.DsaTopic topic) {
        return topic.name() + " in simple words, with 15 practice problems";
    }

    static String dsaTitle(Content.DsaProblem problem) {
        return problem.name() + (problem.name().endsWith("?") ? " Easy" : ": easy") + " explanation and solution";
    }

    private Map<String, Object> lesson(SitePage page, String name, String type, String subject) {
        return Map.of("@type", "LearningResource", "name", name, "url", siteUrl + page.path(), "description", page.description().replace("`", ""),
                "learningResourceType", type, "educationalLevel", "Beginner", "teaches", subject, "inLanguage", "en", "isAccessibleForFree", true);
    }

    /** Data for our scripts, safe to put between script tags. */
    private String inPage(Object data) {
        return json.writeValueAsString(data).replace("<", "\\u003c");
    }

    @GetMapping("/letters/{slug}")
    String letter(@PathVariable String slug, Model model) {
        var letter = find(content.letters(), l -> l.slug().equals(slug));
        var page = new SitePage("/letters/" + slug, "letter", "", letter.name(), letter.title(), letter.description(), List.of());
        model.addAttribute("letter", letter);
        model.addAttribute("exampleSubject", filled(letter, letter.subject()));
        model.addAttribute("example", List.of(filled(letter, letter.body()).split("\n{2,}")));
        return show(page, Map.of("@type", "WebPage", "name", letter.title(), "url", siteUrl + page.path(), "description", letter.description()),
                List.of("Ready letters", letter.name()), model);
    }

    /** The letter with the examples of its fields, as a reader would see it. letter.js does the same with what the visitor types. */
    static String filled(Content.Letter letter, String text) {
        for (var field : letter.fields()) {
            text = text.replace("?" + field.id() + "|", "").replace("{" + field.id() + "}", field.example());
        }
        return text.replaceAll("\\.\\.(?=\\s|$)", ".");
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
                content.dsa().stream().map(t -> new Entry(t.name(), "/dsa/" + t.slug(), "DSA", "dsa " + t.slug().replace('-', ' ') + " " + t.words())),
                content.dsa().stream().flatMap(t -> t.problems().stream().map(p -> new Entry(p.name(), "/dsa/" + t.slug() + "/" + p.slug(), "DSA practice",
                        p.level() + " " + p.slug().replace('-', ' ') + " " + t.name()))),
                content.guides().stream().flatMap(g -> content.course(g.slug()).stream().map(t -> new Entry(t.name(), "/learn/" + g.slug() + "/" + t.slug(), g.name(),
                        g.slug() + " " + t.slug().replace('-', ' ') + " " + t.words()))),
                // A shared problem is the same in every language, so the search box lists it once, in the first language that has it.
                content.course().stream().flatMap(t -> t.problems().stream().map(p -> new Entry(p.name(), "/learn/" + t.langs().getFirst() + "/" + t.slug() + "/" + p.slug(), "Practice",
                        p.level() + " " + p.slug().replace('-', ' ') + " " + String.join(" ", t.langs())))),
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
                + Stream.of(fixed.flatMap(p -> speakers(p.title(), p.title()).map(language -> address(language, p.path()))),
                        content.answers().stream().flatMap(a -> inEveryLanguage("/mentor/" + a.slug(), a.question(), a.summary())),
                        content.guides().stream().flatMap(g -> Stream.concat(inEveryLanguage("/learn/" + g.slug(), g.title(), g.title()),
                                content.course(g.slug()).stream().flatMap(t -> Stream.concat(
                                        inEveryLanguage("/learn/" + g.slug() + "/" + t.slug(), courseTitle(t, g), t.picture()),
                                        t.problems().stream().filter(p -> p.answer().containsKey(g.slug()))
                                                .flatMap(p -> inEveryLanguage("/learn/" + g.slug() + "/" + t.slug() + "/" + p.slug(), courseTitle(p, g), p.story())))))),
                        content.topics().stream().flatMap(t -> inEveryLanguage("/questions/" + t.slug(), t.title(), t.title())),
                        content.dsa().stream().flatMap(t -> Stream.concat(
                                inEveryLanguage("/dsa/" + t.slug(), dsaTitle(t), t.picture()),
                                t.problems().stream().flatMap(p -> inEveryLanguage("/dsa/" + t.slug() + "/" + p.slug(), dsaTitle(p), p.story())))),
                        content.programs().stream().flatMap(p -> inEveryLanguage("/programs/" + p.slug(), programTitle(p), p.idea())),
                        content.letters().stream().flatMap(l -> inEveryLanguage("/letters/" + l.slug(), l.title(), l.title())),
                        content.sites().stream().flatMap(s -> inEveryLanguage("/profile/" + s.slug(), s.title(), s.title()))).flatMap(urls -> urls)
                .map(url -> "  <url><loc>" + url + "</loc></url>\n").collect(Collectors.joining())
                + "</urlset>\n";
    }

    /** The English address, and one for each language the page is translated into. */
    private Stream<String> inEveryLanguage(String path, String title, String body) {
        return speakers(title, body).map(l -> address(l, path));
    }

    /** A plain-text guide to the site for AI assistants, see llmstxt.org. */
    @ResponseBody
    @GetMapping(value = "/llms.txt", produces = "text/plain;charset=UTF-8")
    String llms() {
        var text = new StringBuilder("# Code2Job\n\n> ").append(SitePage.ALL.getFirst().description()).append("\n\n## Tools\n\n");
        SitePage.ALL.stream().skip(1).forEach(p -> text.append("- [").append(shortTitle(p))
                .append("](").append(siteUrl).append(p.path()).append("): ").append(p.description()).append('\n'));
        text.append("\n## The site in other languages\n\n");
        Words.LANGUAGES.stream().skip(1).forEach(l -> text.append("- [").append(l.explainIn()).append("](").append(address(l, "/")).append(")\n"));
        text.append("\n## Language guides\n\n");
        content.guides().forEach(g -> text.append("- [Learn ").append(g.name()).append("](").append(siteUrl).append("/learn/").append(g.slug())
                .append("): ").append(g.description()).append(" Topics: ")
                .append(content.course(g.slug()).stream().map(Content.CourseTopic::name).collect(Collectors.joining(", "))).append('\n'));
        text.append("\n## Data structures and algorithms, each with 15 practice problems\n\n");
        content.dsa().forEach(t -> text.append("- [").append(t.name()).append("](").append(siteUrl).append("/dsa/").append(t.slug())
                .append("): ").append(t.line()).append('\n'));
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
        return show(page, page.title(), main, trail, model);
    }

    /** body: a sentence from the middle of the page. It tells whether the lesson itself is translated, or only the words around it. */
    private String show(SitePage page, String body, Map<String, Object> main, List<String> trail, Model model) {
        String code = (String) model.getAttribute("lang");
        var language = Words.language(code);
        model.addAttribute("page", page);
        model.addAttribute("heading", words.say(code, page.title()).replace(" | Code2Job", ""));
        // A page whose text is still English belongs to the English address. Otherwise a Tamil search would end at an English lesson.
        var translations = translations(page, body).toList();
        var shown = translations.contains(language) ? language : Words.LANGUAGES.getFirst();
        model.addAttribute("url", address(shown, page.path()));
        model.addAttribute("translations", translations);
        model.addAttribute("near", content.answers().stream().filter(a -> a.links().contains(page.path())).limit(6).toList());
        model.addAttribute("structuredData", structuredData(page, main, trail, shown));
        return page.template();
    }

    private Stream<Words.Language> translations(SitePage page, String body) {
        return speakers(page.template().equals("answer") ? page.menu() : page.title(), body);
    }

    /** The languages that can say the title and the text of a page. */
    private Stream<Words.Language> speakers(String title, String body) {
        return Words.LANGUAGES.stream().filter(l -> words.has(l.code(), title) && words.has(l.code(), body));
    }

    private String address(Words.Language language, String path) {
        return siteUrl + language.prefix() + (path.equals("/") && !language.prefix().isEmpty() ? "" : path);
    }

    private static String shortTitle(SitePage page) {
        return page.title().replace(" | Code2Job", "");
    }

    private String structuredData(SitePage page, Map<String, Object> main, List<String> trail, Words.Language language) {

        String code = language.code();
        List<Map<String, Object>> graph = new ArrayList<>();
        graph.add(Map.of("@type", "WebSite", "@id", siteUrl + "/#website", "name", "Code2Job", "url", siteUrl + "/"));
        graph.add(inLanguage(main, page, language));
        if (!page.faqs().isEmpty()) {
            graph.add(Map.of("@type", "FAQPage", "mainEntity", page.faqs().stream()
                    .map(f -> Map.of("@type", "Question", "name", words.say(code, f.question()),
                            "acceptedAnswer", Map.of("@type", "Answer", "text", words.say(code, f.answer())))).toList()));
        }
        if (!trail.isEmpty()) {
            List<Map<String, Object>> steps = new ArrayList<>();
            steps.add(Map.of("@type", "ListItem", "position", 1, "name", words.say(code, "Home"), "item", address(language, "/")));
            String[] parts = page.path().split("/");
            String path = "";
            for (int i = 0; i < trail.size(); i++) {
                path += "/" + parts[i + 1];
                steps.add(Map.of("@type", "ListItem", "position", i + 2, "name", words.say(code, trail.get(i)), "item", address(language, path)));
            }
            graph.add(Map.of("@type", "BreadcrumbList", "itemListElement", steps));
        }
        return json.writeValueAsString(Map.of("@context", "https://schema.org", "@graph", graph)).replace("<", "\\u003c");
    }

    /** The same facts in the language of the page, for the texts a person could read. */
    private Map<String, Object> inLanguage(Map<?, ?> facts, SitePage page, Words.Language language) {
        Map<String, Object> said = new LinkedHashMap<>();
        facts.forEach((key, value) -> said.put((String) key, switch (value) {
            case Map<?, ?> inner -> inLanguage(inner, page, language);
            case List<?> list -> list.stream().map(item -> item instanceof Map<?, ?> inner ? inLanguage(inner, page, language) : item).toList();
            case String text when key.equals("inLanguage") -> language.tag();
            case String text when text.equals(siteUrl + page.path()) -> address(language, page.path());
            case String text when READABLE.contains(key) -> words.say(language.code(), text);
            default -> value;
        }));
        return said;
    }

    private static final Set<String> READABLE = Set.of("name", "headline", "description", "text");
}
