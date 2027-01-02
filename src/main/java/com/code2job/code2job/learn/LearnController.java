package com.code2job.code2job.learn;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The code tutor and the mentor. Our own lessons and answers come first; the AI is asked only for what they do not cover. */
@RestController
@RequestMapping("/api")
public class LearnController {

    public enum Help { error, hint, question }

    public record ExplainRequest(
            @NotBlank(message = "Choose a lesson.") @Size(max = 40) String lesson,
            @NotBlank(message = "Choose a programming language.") @Size(max = 20) String language,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record TutorRequest(
            @NotNull(message = "Choose what you need.") Help help,
            @NotBlank(message = "Choose a programming language.") @Size(max = 20) String language,
            @Size(max = 600, message = "The task is too long.") String task,
            @NotBlank(message = "Write some code first.") @Size(max = 12_000, message = "Keep the code under 12,000 characters here. The code checker takes longer files.") String code,
            @Size(max = 3000, message = "The output is too long.") String output,
            @Size(max = 600, message = "Keep the question under 600 characters.") String question,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record TutorAnswer(
            @JsonPropertyDescription("Under 110 words, plain text, short paragraphs") String answer,
            @JsonPropertyDescription("Up to 6 lines of code that show the idea, or empty. Never the solution to the task") String example,
            @JsonPropertyDescription("The one thing to do next, one sentence") String next) {
    }

    public record MentorRequest(
            @NotBlank(message = "Type your question first.") @Size(max = 1500, message = "Keep the question under 1,500 characters.") String question,
            @Size(max = 1500) String previousQuestion,
            @Size(max = 3000) String previousAnswer) {
    }

    public enum Tool { resume, ats, letters, interview, linkedin, roadmap, learn, tutor, checker, none }

    public record MentorAnswer(
            @JsonPropertyDescription("Speak to the person directly. Under 120 words") String answer,
            @JsonPropertyDescription("2 to 5 concrete steps in order, each one sentence. Empty for small talk") List<String> steps,
            @JsonPropertyDescription("The first thing they can do today in under 30 minutes") String today,
            @JsonPropertyDescription("The page on this site that helps most") Tool tool) {
    }

    private static final String TUTOR = """
            You are a patient tutor sitting next to a beginner who is practising %s.
            Never write the full solution. Help them see the next step on their own.
            Write in %s, the way people naturally speak it. Keep code and technical names in English.
            """;

    private final AiClient ai;
    private final Content content;
    private final KnownAnswers known;

    public LearnController(AiClient ai, Content content, KnownAnswers known) {
        this.ai = ai;
        this.content = content;
        this.known = known;
    }

    /** An answer we already wrote, or nothing. The tutor and the mentor ask here before they ask the AI. */
    @GetMapping("/known")
    public ResponseEntity<KnownAnswers.Found> known(@RequestParam String q, @RequestParam(required = false) String topic) {
        return known.find(q, topic).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    /** One explanation per lesson, language and spoken language, shared by everyone. */
    @PostMapping("/tutor/explain")
    public TutorAnswer explain(@Valid @RequestBody ExplainRequest r) {
        var lesson = content.lessons().stream().filter(l -> l.id().equals(r.lesson())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That lesson does not exist."));
        String example = lesson.example().get(r.language());
        if (example == null) {
            throw new IllegalArgumentException("That lesson does not exist in this language.");
        }
        return ai.askShared(TUTOR.formatted(r.language(), spoken(r.explainIn()))
                        + "Explain this lesson with one everyday comparison, then walk through the example.",
                "Lesson: " + lesson.title() + "\n" + lesson.idea() + "\nExample:\n" + example, TutorAnswer.class);
    }

    @PostMapping("/tutor/help")
    public TutorAnswer help(@Valid @RequestBody TutorRequest r) {
        String want = switch (r.help()) {
            case error -> "Explain what the output or error means, which line causes it, and how to think about fixing it.";
            case hint -> "Give one small hint for the next step. If the code is already right, say so.";
            case question -> "Answer the question about this code.";
        };
        return ai.ask(TUTOR.formatted(r.language(), spoken(r.explainIn())) + want,
                "Task: " + orNone(r.task()) + "\nMy code:\n" + PrivateDetails.hideSecrets(r.code())
                        + "\nOutput: " + orNone(r.output()) + (r.help() == Help.question ? "\nMy question: " + orNone(r.question()) : ""),
                TutorAnswer.class);
    }

    @PostMapping("/mentor/ask")
    public MentorAnswer ask(@Valid @RequestBody MentorRequest r) {
        String before = r.previousQuestion() == null || r.previousQuestion().isBlank() ? ""
                : "Earlier I asked: " + safe(r.previousQuestion()) + "\nYou said: " + safe(orNone(r.previousAnswer())) + "\n\n";
        return ai.ask("""
                You are a career and coding mentor for students, career changers and working people.
                Answer in the same language and script the person wrote in, including mixed ones like Hinglish.
                Be honest about time and effort. Never promise a job or a salary, and never invent links, courses or statistics.
                If they sound very low or unsafe, be kind, and tell them to talk to someone they trust or a local helpline today.
                If the question has nothing to do with learning, work or studies, say in one line what you can help with.
                """, before + "My question: " + safe(r.question()), MentorAnswer.class);
    }

    private static String spoken(String language) {
        return language == null || language.isBlank() ? "English" : language.replaceAll("[^\\p{L}\\p{M} ()-]", "");
    }

    private static String safe(String text) {
        return PrivateDetails.removeFrom(text).text();
    }

    private static String orNone(String text) {
        return text == null || text.isBlank() ? "none" : text;
    }
}
