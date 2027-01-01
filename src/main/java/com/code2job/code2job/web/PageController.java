package com.code2job.code2job.web;

import com.code2job.code2job.learn.Content;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
            Map.entry("/profile", "Write your introduction"), Map.entry("/interview", "Practise an interview"),
            Map.entry("/mentor", "Ask another question"));

    private final String siteUrl;
    private final JsonMapper json;
    private final Content content;

    public PageController(@Value("${code2job.site-url}") String siteUrl, JsonMapper json, Content content) {
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.json = json;
        this.content = content;
    }

    @ModelAttribute
    void shared(Model model) {
        model.addAttribute("siteUrl", siteUrl);
        model.addAttribute("languages", LANGUAGES);
        model.addAttribute("guides", content.guides());
        model.addAttribute("answers", content.answers());
    }

    @GetMapping({"/", "/learn", "/tutor", "/sanitizer", "/roadmap", "/resume", "/ats", "/cover-letter", "/profile", "/interview", "/mentor"})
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
                "applicationCategory", SitePage.LEARN.equals(page.group()) ? "EducationalApplication" : "BusinessApplication",
                "operatingSystem", "Any", "isAccessibleForFree", true,
                "offers", Map.of("@type", "Offer", "price", "0", "priceCurrency", "USD"));
        return show(page, app, page.path().equals("/") ? List.of() : List.of(page.menu()), model);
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
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                + Stream.of(SitePage.ALL.stream().map(SitePage::path),
                        content.guides().stream().map(g -> "/learn/" + g.slug()),
                        content.answers().stream().map(a -> "/mentor/" + a.slug())).flatMap(paths -> paths)
                .map(path -> "  <url><loc>" + siteUrl + path + "</loc></url>\n").collect(Collectors.joining())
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
        text.append("\n## Mentor answers\n\n");
        content.answers().forEach(a -> text.append("- [").append(a.question()).append("](").append(siteUrl).append("/mentor/").append(a.slug())
                .append("): ").append(a.summary()).append('\n'));
        text.append("\n## Questions and answers\n");
        SitePage.ALL.forEach(p -> p.faqs().forEach(f -> text.append("\n### ").append(f.question()).append("\n\n").append(f.answer()).append('\n')));
        return text.toString();
    }

    private String show(SitePage page, Map<String, Object> main, List<String> trail, Model model) {
        model.addAttribute("page", page);
        model.addAttribute("url", siteUrl + page.path());
        model.addAttribute("structuredData", structuredData(page, main, trail));
        return page.template();
    }

    private static String shortTitle(SitePage page) {
        return page.title().replace(" | Code2Job", "");
    }

    private String structuredData(SitePage page, Map<String, Object> main, List<String> trail) {

        List<Map<String, Object>> graph = new ArrayList<>();
        graph.add(Map.of("@type", "WebSite", "@id", siteUrl + "/#website", "name", "Code2Job", "url", siteUrl + "/"));
        graph.add(main);
        if (!page.faqs().isEmpty()) {
            graph.add(Map.of("@type", "FAQPage", "mainEntity", page.faqs().stream()
                    .map(f -> Map.of("@type", "Question", "name", f.question(),
                            "acceptedAnswer", Map.of("@type", "Answer", "text", f.answer()))).toList()));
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
