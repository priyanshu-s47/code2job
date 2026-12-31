package com.code2job.code2job.web;

import com.openai.core.http.Headers;
import com.openai.errors.UnexpectedStatusCodeException;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

@SpringBootTest(properties = {"spring.ai.openai.api-key=test", "code2job.site-url=https://site.test/",
        "code2job.ai.models=first,second", "code2job.requests-per-minute=1000"})
@AutoConfigureMockMvc
class SiteTest {

    @Autowired
    MockMvc web;
    @Autowired
    JsonMapper json;
    @MockitoBean
    ChatModel model;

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
        send("/api/resume/pdf", "{\"resume\": {}, \"style\": \"modern\", \"accent\": \"#2447d8\"}")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.message").value("Add your name before you download."));
        send("/api/resume/pdf", "{\"resume\": {\"fullName\": \"A\"}, \"style\": \"modern\", \"accent\": \"red;} body{\"}")
                .andExpect(status().isBadRequest());
        send("/api/letter", "{\"type\": \"poem\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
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
