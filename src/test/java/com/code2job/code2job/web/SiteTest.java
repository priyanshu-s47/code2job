package com.code2job.code2job.web;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.AiSettings;
import com.code2job.code2job.ai.ChatModels;
import com.code2job.code2job.learn.Content;
import com.openai.core.http.Headers;
import com.openai.errors.UnexpectedStatusCodeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"code2job.site-url=https://site.test/", "code2job.requests-per-minute=1000", "code2job.wikipedia-url=", "code2job.google-site-verification=",
        "code2job.ai.provider=", "code2job.ai.models=", "code2job.ai.services[0].name=one", "code2job.ai.services[0].url=http://nowhere.test", "code2job.ai.services[0].key=test",
        "code2job.ai.services[0].models=first", "code2job.ai.services[1].name=two", "code2job.ai.services[1].url=http://nowhere.test", "code2job.ai.services[1].key=test",
        "code2job.ai.services[1].models=second"})
@AutoConfigureMockMvc(print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE) // Printing a failed page would print the whole course with it.
class SiteTest {

    private static final String DESIGN = """
            {"layout": "single", "header": "left", "heading": "line", "skills": "rows", "links": "address", "font": "lato", "accent": "#1f4e8c",
             "size": 10, "spacing": 1, "margin": 16, "order": ["summary"]}""";

    @Autowired
    Content content;
    @Autowired
    MockMvc web;
    @Autowired
    JsonMapper json;
    @MockitoBean
    ChatModel model;

    /** Every AI service opens the same fake model. */
    @TestConfiguration
    static class FakeAi {
        @Bean
        @Primary
        ChatModels fakeModels(ChatModel model) {
            return new ChatModels() {
                @Override
                public ChatModel open(AiSettings.Service service, Duration timeout) {
                    return model;
                }
            };
        }
    }

    /** A used-up limit is remembered for two minutes. The next test starts fresh. */
    @BeforeEach
    void everyModelIsAwake() {
        ((Map<?, ?>) ReflectionTestUtils.getField(ai, "resting")).clear();
    }

    @Autowired
    AiClient ai;

    static Stream<SitePage> pages() {
        return SitePage.ALL.stream();
    }

    @ParameterizedTest
    @MethodSource("pages")
    void everyPageIsReadyForSearchEngines(SitePage page) throws Exception {
        String html = web.perform(get(page.path())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertTrue(html.contains("<link rel=\"canonical\" href=\"https://site.test" + page.path() + "\">"), html);
        assertEquals(1, html.split("<h1").length - 1, page.path());
        assertTrue(page.title().length() <= 80, page.title());
        assertTrue(page.description().length() <= 220, page.description());

        String data = html.split("<script type=\"application/ld\\+json\">")[1].split("</script>")[0];
        var graph = json.readTree(data).get("@graph");
        assertEquals(page.faqs().size(), graph.get(2).get("mainEntity").size());
    }

    @Test
    void crawlerFilesListEveryPage() throws Exception {
        web.perform(get("/robots.txt")).andExpect(content().string(containsString("Sitemap: https://site.test/sitemap.xml")));
        String sitemap = web.perform(get("/sitemap.xml")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String llms = web.perform(get("/llms.txt")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        SitePage.ALL.forEach(p -> assertTrue(sitemap.contains("<loc>https://site.test" + p.path() + "</loc>")));
        SitePage.ALL.stream().skip(1).forEach(p -> assertTrue(llms.contains("https://site.test" + p.path())));
    }

    @Test
    void contactDetailsNeverReachTheAi() throws Exception {
        answer("""
                {"resume": {"fullName": "Priya", "projects": [{"title": "App", "link": "[link1]"}]}, "questions": ["How many users?"]}""");

        send("/api/resume/draft", """
                {"notes": "Priya priya@example.com 9876543210 made app github.com/priya/app", "targetRole": "Dev"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resume.email").value("priya@example.com"))
                .andExpect(jsonPath("$.resume.phone").value("9876543210"))
                .andExpect(jsonPath("$.resume.projects[0].link").value("github.com/priya/app"));

        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(sent.capture());
        String prompt = sent.getValue().getContents();
        assertFalse(prompt.contains("priya@example.com") || prompt.contains("9876543210") || prompt.contains("github.com/priya"), prompt);
    }

    @Test
    void codeWithBracesIsReviewedAndNumbered() throws Exception {
        answer("""
                ```json
                {"language": "Java", "summary": "s", "exceptions": [{"name": "NullPointerException", "status": "possible", "line": 2, "when": "w", "fix": "f"}],
                 "issues": [{"title": "t", "category": "bug", "severity": "High", "why": "w", "fix": "f"}]}
                ```""");

        send("/api/sanitizer/analyze", """
                {"code": "void a() {\\n  String token = \\"abc\\";\\n}", "explainIn": "Hindi (हिन्दी)", "deep": true}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exceptions[0].status").value("possible"))
                .andExpect(jsonPath("$.issues[0].severity").value("high"));

        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(sent.capture());
        String prompt = sent.getValue().getContents();
        assertTrue(prompt.contains("1| void a() {\n2|   String token = \"***hidden***\";\n3| }"), prompt);
        assertTrue(prompt.contains("Hindi (हिन्दी)"), prompt);
    }

    @Test
    void secondModelTakesOverWhenTheFirstIsOutOfQuota() throws Exception {
        when(model.call(any(Prompt.class)))
                .thenThrow(refused(429))
                .thenReturn(reply("{\"answer\": \"Because.\", \"example\": \"\"}"));

        send("/api/sanitizer/ask", "{\"code\": \"x\", \"question\": \"why?\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Because."));

        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model, times(2)).call(sent.capture());
        assertEquals(List.of("first", "second"), sent.getAllValues().stream().map(p -> p.getOptions().getModel()).toList());
    }

    @Test
    void aUsedUpModelRestsAndAStrictOneGetsAPlainRequest() throws Exception {
        when(model.call(any(Prompt.class)))
                .thenThrow(refused(429)).thenThrow(refused(400)).thenReturn(reply("{\"answer\": \"Jupiter\"}")).thenReturn(reply("{\"answer\": \"Mercury\"}"));
        send("/api/mentor/ask", "{\"question\": \"Which planet is the biggest?\"}").andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Jupiter"));
        send("/api/mentor/ask", "{\"question\": \"Which planet is the smallest?\"}").andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Mercury"));
        // The same question again costs nothing.
        send("/api/mentor/ask", "{\"question\": \"Which planet is the biggest?\"}").andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Jupiter"));
        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model, times(4)).call(sent.capture());
        assertEquals(List.of("first", "second", "second", "second"), sent.getAllValues().stream().map(p -> p.getOptions().getModel()).toList());
        String rules = sent.getAllValues().getFirst().getContents();
        assertTrue(rules.contains("whatever the subject") && rules.contains("exactly the language"), rules);
    }

    @Test
    void ownAnswersComeInTheLanguageOfTheQuestionOrNotAtAll() {
        assertEquals("hinglish", Words.languageOf("loop kya hota hai", "en"));
        assertEquals("hi", Words.languageOf("लूप क्या है", "en"));
        assertEquals("mr", Words.languageOf("लूप म्हणजे काय", "mr"));
        assertEquals("ta", Words.languageOf("loop என்றால் என்ன", "en"));
        assertEquals("en", Words.languageOf("what is a loop", "hi"));
        assertEquals("es", Words.languageOf("¿qué es un bucle?", "en"));
        assertEquals("gu", Words.languageOf("loop", "gu"));
        assertEquals("mr", Words.languageOf("शिवाजी महाराज कोण होते", "en"));
        assertEquals("fr", Words.languageOf("Pourquoi le ciel est-il bleu ?", "en"));
        assertEquals("ar", Words.languageOf("كم عدد الكواكب", "en"));
        assertEquals("ur", Words.languageOf("یہ کیا ہے", "en"));
    }

    @Test
    void sumsAreCalculatedAndNotGuessed() throws Exception {
        for (var sum : Map.of("17% of 2450 kitna hota hai", "2450 × 17 ÷ 100 = 416.5", "१२ + ५ × ३ कितना है", "12 + 5 × 3 = 27", "(3+4)*2", "(3 + 4) × 2 = 14",
                "1,00,000 / 7 = ?", "100000 ÷ 7 ≈ 14285.714286", "24/7 kitna hota hai", "24 ÷ 7 ≈ 3.428571", "2^10", "2^10 = 1024").entrySet()) {
            web.perform(get("/api/known").param("q", sum.getKey())).andExpect(status().isOk()).andExpect(jsonPath("$.answer").value(sum.getValue()));
        }
        for (String other : List.of("what is 24/7", "5/0", "I am 25-30 years old", "I had 5 + 3 apples and ate 2", "9^999")) {
            web.perform(get("/api/known").param("q", other)).andExpect(status().isNoContent());
        }
    }

    @Test
    void withAnAiOwnAnswersComeOnlyForExactlyOurQuestion() throws Exception {
        web.perform(get("/api/known").param("q", "what is a constructor")).andExpect(status().isOk());
        web.perform(get("/api/known").param("q", "Is a constructor inherited?")).andExpect(status().isNoContent());
        web.perform(get("/api/known").param("q", "Why do I need a constructor?")).andExpect(status().isNoContent());
    }

    @Test
    void anAnswerInTheWrongLettersIsAskedForAgain() throws Exception {
        when(model.call(any(Prompt.class))).thenReturn(reply("{\"answer\": \"Madurai is in Tamil Nadu.\"}")).thenReturn(reply("{\"answer\": \"மதுரை தமிழ்நாட்டில் உள்ளது.\"}"));
        send("/api/mentor/ask", "{\"question\": \"மதுரை எங்கே உள்ளது?\"}").andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("மதுரை தமிழ்நாட்டில் உள்ளது."));
        verify(model, times(2)).call(any(Prompt.class));

        assertEquals("Roman", Words.lettersOf("chai kaise banate hain", "hinglish"));
        assertEquals("Devanagari", Words.lettersOf("loop क्या है", "hi"));
        assertNull(Words.lettersOf("Pourquoi le ciel est bleu", "fr"));
        assertTrue(Words.writtenIn("Roman", "Pani ko ubalo."));
        assertFalse(Words.writtenIn("Roman", "पानी को उबालो।"));
        assertTrue(Words.writtenIn("Devanagari", "HashMap एक टेबल है जिसमें key और value रहते हैं।"));
        assertFalse(Words.writtenIn("Bengali", "মানক বায়ুমণ্ডلیয় চাপে পানি ফোটে।"));
        assertTrue(Words.writtenIn(null, "Parce que."));
    }

    @Test
    void aiProblemsAreExplainedToTheVisitor() throws Exception {
        when(model.call(any(Prompt.class))).thenThrow(refused(429));
        send("/api/roadmap", "{\"current\": \"Java\", \"role\": \"Dev\", \"weeks\": 4, \"hoursPerWeek\": 5}")
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.message", containsString("Wait a minute")));

        org.mockito.Mockito.reset(model);
        when(model.call(any(Prompt.class))).thenThrow(refused(402));
        send("/api/profile", "{\"background\": \"Java\", \"role\": \"Dev\"}")
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.message", containsString("credits")));

        answer("this is not json");
        send("/api/profile", "{\"background\": \"Java\", \"role\": \"Dev\"}")
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.message", containsString("Try again")));
    }

    @Test
    void missingInputIsExplained() throws Exception {
        send("/api/sanitizer/analyze", "{\"code\": \" \"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Write or paste some code first."));
        send("/api/resume/pdf", "{\"resume\": {}, \"design\": " + DESIGN + "}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.message").value("Add your name before you download."));
        send("/api/resume/pdf", "{\"resume\": {\"fullName\": \"A\"}, \"design\": " + DESIGN.replace("#1f4e8c", "red;} body{") + "}")
                .andExpect(status().isBadRequest());
        send("/api/letter", "{\"type\": \"poem\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
    }

    @Test
    void languageGuidesAndMentorAnswersAreRealPages() throws Exception {
        String sitemap = web.perform(get("/sitemap.xml")).andReturn().getResponse().getContentAsString();
        for (var guide : content.guides()) {
            String html = web.perform(get("/learn/" + guide.slug())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertEquals(1, html.split("<h1").length - 1, guide.slug());
            assertTrue(html.split("href=\"/learn/" + guide.slug() + "/").length > 5, guide.slug());
            assertTrue(guide.title().length() <= 70 && guide.description().length() <= 170, guide.slug());
            assertTrue(sitemap.contains("https://site.test/learn/" + guide.slug()));
        }
        for (var answer : content.answers()) {
            String html = web.perform(get("/mentor/" + answer.slug())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertEquals(1, html.split("<h1").length - 1, answer.slug());
            assertTrue(sitemap.contains("https://site.test/mentor/" + answer.slug()));
            for (String link : answer.links()) {
                assertTrue(PageController.LINK_NAMES.containsKey(link), link);
                web.perform(get(link)).andExpect(status().isOk());
            }
        }
        web.perform(get("/learn/cobol")).andExpect(status().isNotFound());
        web.perform(get("/mentor/nothing")).andExpect(status().isNotFound());
    }

    @Test
    void lessonExplanationsAreAskedOnceAndShared() throws Exception {
        answer("{\"answer\": \"A loop repeats.\", \"example\": \"\", \"next\": \"Try it.\"}");
        for (int i = 0; i < 3; i++) {
            send("/api/tutor/explain", "{\"lesson\": \"loops\", \"language\": \"python\", \"explainIn\": \"Hindi (हिन्दी)\"}")
                    .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("A loop repeats."));
        }
        verify(model, times(1)).call(any(Prompt.class));
        send("/api/tutor/explain", "{\"lesson\": \"join\", \"language\": \"java\"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void calculatorsAndLettersCanBeFoundAndRead() throws Exception {
        for (SitePage page : SitePage.CALCULATORS) {
            var counted = content.counted().get(page.path().substring("/calculators/".length()));
            for (var row : counted.rows()) {
                assertEquals(counted.head().size(), row.size(), page.path());
            }
            web.perform(get(page.path())).andExpect(status().isOk()).andExpect(content().string(containsString("<form class=\"panel\"")))
                    .andExpect(content().string(containsString(page.path().endsWith("/experience") ? "id=\"jobs\"" : "class=\"field\""))).andExpect(content().string(containsString("How it is counted")));
        }
        for (var letter : content.letters()) {
            String example = PageController.filled(letter, letter.subject() + "\n" + letter.body());
            assertFalse(example.contains("{") || example.contains("|"), example);
        }
        String sitemap = web.perform(get("/sitemap.xml")).andReturn().getResponse().getContentAsString();
        assertTrue(sitemap.contains("https://site.test/hi/letters/resignation-letter<") && sitemap.contains("https://site.test/es/calculators/gratuity<"));
        web.perform(get("/hi/calculators/gratuity"))
                .andExpect(content().string(containsString("hreflang=\"x-default\" href=\"https://site.test/calculators/gratuity\"")))
                .andExpect(content().string(containsString("\"item\":\"https://site.test/hi/calculators/gratuity\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("google-site-verification"))));
    }

    @Test
    void dsaPagesTeachAndPractise() throws Exception {
        web.perform(get("/dsa/stack")).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/dsa/stack/valid-brackets\"")))
                .andExpect(content().string(containsString("</html>")));
        String problem = web.perform(get("/dsa/sliding-window/max-sum-of-k")).andExpect(status().isOk())
                .andExpect(content().string(containsString("</html>"))).andReturn().getResponse().getContentAsString();
        assertTrue(problem.contains("<code>k</code> overs"), problem);
        web.perform(get("/dsa/stack/nope")).andExpect(status().isNotFound());
    }

    @Test
    void coursePagesTeachAndPractise() throws Exception {
        for (var guide : content.guides()) {
            for (String path : List.of("/learn/" + guide.slug(), "/learn/" + guide.slug() + "/" + content.course(guide.slug()).getFirst().slug(),
                    "/learn/" + guide.slug() + "/" + content.course(guide.slug()).getLast().slug() + "/" + content.course(guide.slug()).getLast().problems().getFirst().slug())) {
                web.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(containsString("</html>")));
            }
        }
        web.perform(get("/learn/java/loops")).andExpect(content().string(containsString("<title>Loops in Java, in simple words, with 15 practice problems")));
        web.perform(get("/hinglish/learn/java/loops")).andExpect(content().string(containsString("lang=\"hi-Latn\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("in simple words, with 15"))));
        // A page that only repeats another one names the original, so search engines show the one with the answer.
        web.perform(get("/learn/rust/loops/how-many-passed")).andExpect(content().string(containsString("rel=\"canonical\" href=\"https://site.test/learn/python/loops/how-many-passed\"")));
        web.perform(get("/learn/java/select")).andExpect(status().isNotFound());
        web.perform(get("/learn/sql/group/nope")).andExpect(status().isNotFound());
        web.perform(get("/api/known/near").param("q", "what is an infinite loop").param("topic", "learn/java/loops"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].path").value("/learn/java/loops"));
    }

    @Test
    void dsaHelpKnowsTheProblemAndTheCode() throws Exception {
        answer("{\"answer\": \"Look at the top.\", \"example\": \"\", \"next\": \"Try it.\"}");
        send("/api/topic/help", """
                {"help": "question", "topic": "stack", "problem": "valid-brackets", "language": "Python", "code": "def f(s): pass", "question": "Kahan se shuru karu?", "explainIn": "Hinglish"}""")
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Look at the top."));
        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(sent.capture());
        String prompt = sent.getValue().getContents();
        assertTrue(prompt.contains("Problem: ") && prompt.contains("def f(s): pass") && prompt.contains("Kahan se shuru karu?") && prompt.contains("Hinglish"), prompt);
        send("/api/topic/explain", "{\"topic\": \"nope\"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void mentorGetsTheQuestionWithoutContactDetails() throws Exception {
        answer("{\"answer\": \"Haan, ho sakta hai.\", \"steps\": [\"Ek\"], \"today\": \"Likho\", \"tool\": \"learn\"}");
        send("/api/mentor/ask", "{\"question\": \"main Ravi 9876543210, coding seekh sakta hoon?\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.tool").value("learn"));
        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(sent.capture());
        String prompt = sent.getValue().getContents();
        assertFalse(prompt.contains("9876543210"), prompt);
        assertTrue(prompt.contains("tool: \"resume\"|\"ats\""), prompt);
        assertFalse(prompt.contains("$schema"), "the long JSON schema must not be sent as text");
    }

    @Test
    void typedCodeRunsUnderItsOwnRules() throws Exception {
        String page = web.perform(get("/tutor")).andReturn().getResponse().getHeader("Content-Security-Policy");
        String worker = web.perform(get("/runner/javascript.js")).andExpect(status().isOk()).andReturn().getResponse().getHeader("Content-Security-Policy");
        // The tutor asks for the file by its fingerprinted name, so the rules are checked on that one.
        String tutor = web.perform(get("/tutor")).andReturn().getResponse().getContentAsString();
        var framePath = java.util.regex.Pattern.compile("data-page=\"([^\"]+)\"").matcher(tutor);
        assertTrue(framePath.find());
        String frame = web.perform(get(framePath.group(1))).andExpect(status().isOk()).andReturn().getResponse().getHeader("Content-Security-Policy");
        assertFalse(page.contains("unsafe-eval"), page);
        assertTrue(worker.contains("default-src 'none'") && !worker.contains("connect-src 'self'"), worker);
        assertTrue(frame.startsWith("sandbox allow-scripts;") && !frame.contains("allow-same-origin"), frame);
        send("/api/run", "{\"language\": \"cobol\", \"code\": \"x\"}").andExpect(status().isUnprocessableContent());
    }

    @ParameterizedTest
    @MethodSource("com.code2job.code2job.web.WordsTest#languages")
    void everyLanguageHasItsOwnPages(Words.Language language) throws Exception {
        for (String path : List.of("", "/sanitizer", "/questions/java", "/calculators/in-hand-salary", "/letters/resignation-letter")) {
            String html = web.perform(get(language.prefix() + path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertTrue(html.contains("<html lang=\"" + language.tag() + "\""), path);
            assertTrue(html.contains("href=\"" + language.prefix() + "/letters\""), "links must stay in the language");
            assertFalse(html.contains("Skip to content"), path);
        }
        String home = web.perform(get(language.prefix())).andReturn().getResponse().getContentAsString();
        assertTrue(home.contains("<link rel=\"canonical\" href=\"https://site.test" + language.prefix() + "\">"), "canonical");
        assertTrue(home.contains("hreflang=\"hi-Latn\" href=\"https://site.test/hinglish\""), "hreflang");
        web.perform(get(language.prefix() + "/words.js")).andExpect(status().isOk()).andExpect(content().string(containsString("C2J_WORDS")));
        web.perform(get(language.prefix() + "/nope")).andExpect(status().isNotFound());
    }

    @Test
    void onlyPagesThatAreReallyTranslatedAreOfferedToGoogle() throws Exception {
        String sitemap = web.perform(get("/sitemap.xml")).andReturn().getResponse().getContentAsString();
        for (Words.Language language : Words.LANGUAGES) {
            if (language.prefix().isEmpty()) continue;
            for (String path : List.of("/learn", "/learn/java", "/programs/prime-number", "/mentor/how-to-start-learning-coding", "/letters/resignation-letter")) {
                String url = "https://site.test" + language.prefix() + path;
                assertTrue(sitemap.contains("<loc>" + url + "</loc>"), url);
                web.perform(get(language.prefix() + path)).andExpect(content().string(containsString("rel=\"canonical\" href=\"" + url + "\"")));
            }
        }
        // The lesson itself is English there, so Google is sent to the English page.
        assertFalse(sitemap.contains("https://site.test/ta/learn/java/loops<"));
        web.perform(get("/ta/learn/java/loops")).andExpect(content().string(containsString("rel=\"canonical\" href=\"https://site.test/learn/java/loops\"")));
        web.perform(get("/ur/mentor/how-to-start-learning-coding")).andExpect(content().string(containsString("dir=\"rtl\"")));
    }

    @Test
    void everythingInTheSearchOpens() throws Exception {
        var found = json.readTree(web.perform(get("/search.json")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(found.size() > 250, "only " + found.size());
        var paths = new java.util.TreeSet<String>();
        found.forEach(e -> e.forEach(v -> {
            if (v.isString() && v.stringValue().startsWith("/")) {
                paths.add(v.stringValue().split("#")[0]);
            }
        }));
        assertTrue(paths.size() > 80, paths.toString());
        for (String path : paths) {
            web.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    void knownQuestionsNeverReachTheAi() throws Exception {
        web.perform(get("/api/known").param("q", "What is a constructor?")).andExpect(status().isOk()).andExpect(jsonPath("$.answer").exists());
        web.perform(get("/api/known").param("q", "why does my loop stop")).andExpect(status().isNoContent());
        org.mockito.Mockito.verifyNoInteractions(model);
    }

    @Test
    void profileAsksForThePartsOfTheChosenSite() throws Exception {
        answer("{\"parts\": [{\"name\": \"Resume headline\", \"text\": \"Java developer\"}], \"tips\": [\"t\"]}");
        send("/api/profile", "{\"background\": \"Java\", \"role\": \"Dev\", \"site\": \"naukri\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.parts[0].text").value("Java developer"));
        var sent = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(sent.capture());
        var naukri = content.sites().stream().filter(s -> s.slug().equals("naukri")).findFirst().orElseThrow();
        naukri.parts().forEach(p -> assertTrue(sent.getValue().getContents().contains(p.name()), p.name()));
    }

    private void answer(String text) {
        org.mockito.Mockito.reset(model);
        when(model.call(any(Prompt.class))).thenReturn(reply(text));
    }

    private static RuntimeException refused(int code) {
        return new RuntimeException(UnexpectedStatusCodeException.builder()
                .statusCode(code).headers(Headers.builder().build()).build());
    }

    private static ChatResponse reply(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private ResultActions send(String path, String body) throws Exception {
        return web.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
