package com.code2job.code2job.career;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.code2job.code2job.learn.Content;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/** Letters, interview practice, profiles and learning plan: one prompt and one typed answer each. */
@RestController
@RequestMapping("/api")
public class CareerController {

    private static final String LONG = "That text is too long. Keep it under 20,000 characters.";
    private static final String ROLE = "Tell us which role you want.";
    private static final String BACKGROUND = "Tell us about yourself or paste your resume.";

    public enum LetterType {
        cover_letter("a cover letter of 180 to 260 words"),
        recruiter_email("a first email to a recruiter, under 120 words"),
        linkedin_message("a LinkedIn connection note, under 280 characters, with an empty subject"),
        referral_request("a message asking an employee for a referral, under 110 words, that is easy to say no to"),
        follow_up("a polite follow-up after an application or interview, under 90 words");

        private final String description;

        LetterType(String description) {
            this.description = description;
        }
    }

    public record LetterRequest(
            @NotNull(message = "Choose what you want to write.") LetterType type,
            @NotBlank(message = BACKGROUND) @Size(max = 20_000, message = LONG) String background,
            @NotBlank(message = "Paste the job description, or describe the job in a line.") @Size(max = 20_000, message = LONG) String job,
            @Size(max = 40, message = "Pick a tone from the list.") String tone) {
    }

    public record Letter(String subject, String body,
                         @JsonPropertyDescription("Up to 3 things only the person can add or check before sending") List<String> beforeSending) {
    }

    public record InterviewRequest(
            @NotBlank(message = ROLE) @Size(max = 200, message = "Keep the role short.") String role,
            @Size(max = 60, message = "Pick a level from the list.") String level,
            @Size(max = 20_000, message = LONG) String background) {
    }

    public record InterviewQuestion(
            String question,
            @JsonPropertyDescription("One of: About you, Technical, Situation, Project") String kind,
            @JsonPropertyDescription("What the interviewer wants to find out") String whyTheyAsk,
            @JsonPropertyDescription("How to structure an answer, without answering it") String hint) {
    }

    public record InterviewSet(@JsonPropertyDescription("Exactly 8 questions, easy to hard") List<InterviewQuestion> questions) {
    }

    public record AnswerRequest(
            @NotBlank(message = ROLE) @Size(max = 200, message = "Keep the role short.") String role,
            @NotBlank(message = "The question is missing.") @Size(max = 1000, message = "The question is too long.") String question,
            @NotBlank(message = "Type your answer first.") @Size(max = 6000, message = "Keep the answer under 6,000 characters.") String answer,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record AnswerFeedback(
            @JsonPropertyDescription("1 = needs a rewrite, 5 = ready for the interview") int rating,
            List<String> worked,
            List<String> improve,
            @JsonPropertyDescription("Their own answer, better told, in English. Put [square brackets] where a real detail is missing") String strongerAnswer) {
    }

    public record ProfileRequest(
            @NotBlank(message = BACKGROUND) @Size(max = 20_000, message = LONG) String background,
            @NotBlank(message = ROLE) @Size(max = 200, message = "Keep the role short.") String role,
            @Size(max = 30, message = "Choose a site from the list.") String site) {
    }

    public record ProfileText(@JsonPropertyDescription("The part name exactly as asked") String name, String text) {
    }

    public record Profile(
            @JsonPropertyDescription("One for each part, in the same order") List<ProfileText> parts,
            @JsonPropertyDescription("2 to 4 specific improvements only this person can make") List<String> tips) {
    }

    public record RoadmapRequest(
            @NotBlank(message = "Tell us what you already know.") @Size(max = 20_000, message = LONG) String current,
            @NotBlank(message = ROLE) @Size(max = 200, message = "Keep the role short.") String role,
            @Min(value = 2, message = "Plan at least 2 weeks.") @Max(value = 16, message = "Plan at most 16 weeks.") int weeks,
            @Min(value = 1, message = "Plan at least 1 hour a week.") @Max(value = 60, message = "Plan at most 60 hours a week.") int hoursPerWeek,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record Week(int week, String focus, List<String> learn,
                       @JsonPropertyDescription("Something small to build or do that proves the skill") String build) {
    }

    public record Roadmap(
            @JsonPropertyDescription("An honest view of whether this time is enough, two sentences") String summary,
            List<String> alreadyHave,
            @JsonPropertyDescription("Missing skills, most important first") List<String> gaps,
            List<Week> plan) {
    }

    private final AiClient ai;
    private final Content content;

    public CareerController(AiClient ai, Content content) {
        this.ai = ai;
        this.content = content;
    }

    @PostMapping("/letter")
    public Letter letter(@Valid @RequestBody LetterRequest r) {
        return ai.ask("""
                Write %s. Tone: %s.
                Connect two or three real things from the person's background to what the job needs.
                Start with something specific, never "I am writing to apply" or "I hope this finds you well".
                If the company or contact name is unknown, write [company] or [name].
                """.formatted(r.type().description, blankTo(r.tone(), "friendly and professional")),
                "ABOUT ME:\n" + safe(r.background()) + "\n\nTHE JOB:\n" + safe(r.job()), Letter.class);
    }

    @PostMapping("/interview/questions")
    public InterviewSet questions(@Valid @RequestBody InterviewRequest r) {
        return ai.ask("""
                Prepare interview questions that are really asked for this role and level.
                If the person shared their background, make at least three questions about their own projects or work.
                """,
                "Role: " + r.role() + "\nLevel: " + blankTo(r.level(), "Fresher")
                        + "\n\nMY BACKGROUND:\n" + safe(blankTo(r.background(), "not shared")), InterviewSet.class);
    }

    @PostMapping("/interview/feedback")
    public AnswerFeedback feedback(@Valid @RequestBody AnswerRequest r) {
        return ai.ask("""
                You are a kind but honest interviewer. Give feedback on the answer.
                If a technical answer is wrong, say clearly what is wrong.
                Write the feedback in %s.
                """.formatted(blankTo(r.explainIn(), "English")),
                "Role: " + r.role() + "\nQuestion: " + r.question() + "\n\nMy answer:\n" + safe(r.answer()), AnswerFeedback.class);
    }

    @PostMapping("/profile")
    public Profile profile(@Valid @RequestBody ProfileRequest r) {
        var site = content.sites().stream().filter(s -> s.slug().equals(r.site())).findFirst().orElse(content.sites().getFirst());
        String parts = site.parts().stream().map(p -> "- " + p.name() + " (under " + p.limit() + " characters): " + p.ask())
                .collect(Collectors.joining("\n"));
        return ai.ask("Write this person's profile for " + site.name() + ", in English. Write these parts:\n" + parts,
                "Role I want: " + r.role() + "\n\nABOUT ME:\n" + safe(r.background()), Profile.class);
    }

    @PostMapping("/roadmap")
    public Roadmap roadmap(@Valid @RequestBody RoadmapRequest r) {
        return ai.ask("""
                Make a week-by-week learning plan to become ready for this role, with exactly %d weeks.
                Fit it to %d hours a week. Skip what they already know. Be honest if the time is too short.
                Do not give links or invent course names; name topics they can search for.
                Write in %s and keep technical terms in English.
                """.formatted(r.weeks(), r.hoursPerWeek(), blankTo(r.explainIn(), "English")),
                "Role I want: " + r.role() + "\n\nWHAT I KNOW NOW:\n" + safe(r.current()), Roadmap.class);
    }

    public record ConnectionTest(String message) {
    }

    @GetMapping("/ai/test")
    public ConnectionTest test() {
        return ai.ask("Set message to exactly: Code2Job AI connection successful.", "Test", ConnectionTest.class);
    }

    private static String safe(String text) {
        return PrivateDetails.removeFrom(text).text();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
