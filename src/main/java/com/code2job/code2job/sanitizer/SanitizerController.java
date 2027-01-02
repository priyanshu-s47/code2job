package com.code2job.code2job.sanitizer;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sanitizer")
public class SanitizerController {

    static final String TOO_LONG = "That is more than 30,000 characters. Send one class or function at a time.";

    public record ReviewRequest(
            @NotBlank(message = "Write or paste some code first.") @Size(max = 30_000, message = TOO_LONG) String code,
            @Size(max = 1000, message = "Keep the note under 1,000 characters.") String goal,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn,
            boolean deep) {
    }

    public record AttemptRequest(
            @NotBlank(message = "The original code is missing.") @Size(max = 30_000, message = TOO_LONG) String code,
            @NotBlank(message = "The task is missing.") @Size(max = 2000, message = "The task is too long.") String task,
            @NotBlank(message = "Write your version first.") @Size(max = 30_000, message = TOO_LONG) String attempt,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record AttemptFeedback(
            @JsonPropertyDescription("True only if the attempt really completes the task and still works") boolean solved,
            @JsonPropertyDescription("One or two sentences spoken to the learner") String verdict,
            List<String> goodPoints,
            @JsonPropertyDescription("What is still wrong or missing") List<String> toFix,
            @JsonPropertyDescription("The next hint. Empty if solved. Never the full answer") String nextHint) {
    }

    public record QuestionRequest(
            @NotBlank(message = "The code is missing.") @Size(max = 30_000, message = TOO_LONG) String code,
            @NotBlank(message = "Type a question first.") @Size(max = 1000, message = "Keep the question under 1,000 characters.") String question,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn,
            @Size(max = 1000) String previousQuestion,
            @Size(max = 2000) String previousAnswer) {
    }

    public record Answer(
            @JsonPropertyDescription("Under 150 words unless they ask for every line. Plain text, short paragraphs") String answer,
            @JsonPropertyDescription("Code only if it helps. Complete code if they ask to change, shorten, comment or translate theirs") String example) {
    }

    private final SanitizerService service;

    public SanitizerController(SanitizerService service) {
        this.service = service;
    }

    @PostMapping("/analyze")
    public Review analyze(@Valid @RequestBody ReviewRequest request) {
        return service.review(request);
    }

    @PostMapping("/check")
    public AttemptFeedback check(@Valid @RequestBody AttemptRequest request) {
        return service.check(request);
    }

    @PostMapping("/ask")
    public Answer ask(@Valid @RequestBody QuestionRequest request) {
        return service.answer(request);
    }
}
