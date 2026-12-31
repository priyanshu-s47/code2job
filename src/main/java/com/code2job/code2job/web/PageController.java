package com.code2job.code2job.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The pages people see, plus the files search engines and AI assistants read. */
@Controller
public class PageController {

    static final List<String> LANGUAGES = List.of("English", "Hindi (हिन्दी)", "Hinglish", "Bengali (বাংলা)",
            "Marathi (मराठी)", "Telugu (తెలుగు)", "Tamil (தமிழ்)", "Gujarati (ગુજરાતી)", "Kannada (ಕನ್ನಡ)",
            "Malayalam (മലയാളം)", "Punjabi (ਪੰਜਾਬੀ)", "Urdu (اردو)", "Spanish (Español)", "French (Français)",
            "Portuguese (Português)", "Arabic (العربية)", "Indonesian (Bahasa Indonesia)");

    private final String siteUrl;
    private final JsonMapper json;

    public PageController(@Value("${code2job.site-url}") String siteUrl, JsonMapper json) {
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.json = json;
    }

    @GetMapping("/")
    String home(Model model) {
        return page("/", model);
    }

    @GetMapping("/resume")
    String resume(Model model) {
        return page("/resume", model);
    }

    @GetMapping("/sanitizer")
    String sanitizer(Model model) {
        return page("/sanitizer", model);
    }

    @GetMapping("/ats")
    String ats(Model model) {
        return page("/ats", model);
    }

    @GetMapping("/cover-letter")
    String coverLetter(Model model) {
        return page("/cover-letter", model);
    }

    @GetMapping("/interview")
    String interview(Model model) {
        return page("/interview", model);
    }

    @GetMapping("/profile")
    String profile(Model model) {
        return page("/profile", model);
    }

    @GetMapping("/roadmap")
    String roadmap(Model model) {
        return page("/roadmap", model);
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
                + SitePage.ALL.stream().map(p -> "  <url><loc>" + siteUrl + p.path() + "</loc></url>\n").collect(Collectors.joining())
                + "</urlset>\n";
    }

    /** A plain-text guide to the site for AI assistants, see llmstxt.org. */
    @ResponseBody
    @GetMapping(value = "/llms.txt", produces = "text/plain;charset=UTF-8")
    String llms() {
        var text = new StringBuilder("# Code2Job\n\n> ").append(SitePage.ALL.getFirst().description()).append("\n\n## Tools\n\n");
        SitePage.ALL.stream().skip(1).forEach(p -> text.append("- [").append(p.title().replace(" | Code2Job", ""))
                .append("](").append(siteUrl).append(p.path()).append("): ").append(p.description()).append('\n'));
        text.append("\n## Questions and answers\n");
        SitePage.ALL.forEach(p -> p.faqs().forEach(f -> text.append("\n### ").append(f.question()).append("\n\n").append(f.answer()).append('\n')));
        return text.toString();
    }

    private String page(String path, Model model) {
        SitePage page = SitePage.ALL.stream().filter(p -> p.path().equals(path)).findFirst().orElseThrow();
        model.addAttribute("page", page);
        model.addAttribute("url", siteUrl + path);
        model.addAttribute("siteUrl", siteUrl);
        model.addAttribute("structuredData", structuredData(page));
        model.addAttribute("languages", LANGUAGES);
        return page.template();
    }

    private String structuredData(SitePage page) {

        List<Map<String, Object>> graph = new ArrayList<>();
        graph.add(Map.of("@type", "WebSite", "@id", siteUrl + "/#website", "name", "Code2Job", "url", siteUrl + "/"));
        graph.add(Map.of("@type", "WebApplication", "name", page.title().replace(" | Code2Job", ""),
                "url", siteUrl + page.path(), "description", page.description(),
                "applicationCategory", page.path().equals("/sanitizer") ? "DeveloperApplication" : "BusinessApplication",
                "operatingSystem", "Any", "isAccessibleForFree", true,
                "offers", Map.of("@type", "Offer", "price", "0", "priceCurrency", "USD")));
        graph.add(Map.of("@type", "FAQPage", "mainEntity", page.faqs().stream()
                .map(f -> Map.of("@type", "Question", "name", f.question(),
                        "acceptedAnswer", Map.of("@type", "Answer", "text", f.answer()))).toList()));
        if (!page.path().equals("/")) {
            graph.add(Map.of("@type", "BreadcrumbList", "itemListElement", List.of(
                    Map.of("@type", "ListItem", "position", 1, "name", "Home", "item", siteUrl + "/"),
                    Map.of("@type", "ListItem", "position", 2, "name", page.menu(), "item", siteUrl + page.path()))));
        }
        return json.writeValueAsString(Map.of("@context", "https://schema.org", "@graph", graph)).replace("<", "\\u003c");
    }
}
