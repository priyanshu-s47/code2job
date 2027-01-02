package com.code2job.code2job.sanitizer;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.code2job.code2job.sanitizer.SanitizerController.Answer;
import com.code2job.code2job.sanitizer.SanitizerController.AttemptFeedback;
import com.code2job.code2job.sanitizer.SanitizerController.AttemptRequest;
import com.code2job.code2job.sanitizer.SanitizerController.QuestionRequest;
import com.code2job.code2job.sanitizer.SanitizerController.ReviewRequest;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class SanitizerService {

    private static final String TUTOR = """
            You are a patient programming teacher reviewing a learner's code, in any programming language.
            Report only what the code shows. If something is a risk and not certain, say so.
            Values shown as ***hidden*** were hardcoded secrets that we masked; report that they were hardcoded.
            Keep code, type names and API names in English.
            """;

    private final AiClient ai;

    public SanitizerService(AiClient ai) {
        this.ai = ai;
    }

    public Review review(ReviewRequest request) {

        String depth = request.deep()
                ? """
                Depth: DEEP. Explain how things work underneath and why, including the trade-offs.
                Cover every method and every important concept."""
                : """
                Depth: EASY. The reader may be in their first year of coding. Use everyday comparisons,
                explain any technical word the first time, and keep each explanation to one or two sentences.""";

        String instructions = TUTOR + depth + """

                - List the exceptions carefully: the ones thrown, the ones caught, and the ones nothing handles.
                  For languages without exceptions, list the runtime errors or panics.
                - Order issues from most to least serious. If the code is fine, return no issues and say so in the summary.
                - Improved code must keep the same behaviour, be complete, and fix the issues you listed.
                - The challenge should be the most useful single fix for the learner to write alone.
                """ + inLanguage(request.explainIn());

        String goal = request.goal() == null || request.goal().isBlank() ? "" : "What I want: " + request.goal() + "\n\n";

        return ai.ask(instructions, goal + "My code, with line numbers:\n" + numbered(request.code()), Review.class);
    }

    public AttemptFeedback check(AttemptRequest request) {

        String instructions = TUTOR + """
                The learner was given a task and wrote their own version. Check it honestly.
                Different solutions are fine if they work. Be encouraging, but never call wrong code correct.
                Do not write the finished solution; help them get there.
                """ + inLanguage(request.explainIn());

        return ai.ask(instructions, """
                Original code:
                %s

                Task: %s

                My version:
                %s
                """.formatted(PrivateDetails.hideSecrets(request.code()), request.task(),
                PrivateDetails.hideSecrets(request.attempt())), AttemptFeedback.class);
    }

    public Answer answer(QuestionRequest request) {

        String instructions = TUTOR + "Answer the learner's question. It is usually about their code. If it is about something else, answer that.\n" + inLanguage(request.explainIn())
                + " If the question itself is in another language or script, answer in that one instead.";

        String before = request.previousQuestion() == null || request.previousQuestion().isBlank() ? ""
                : "\n\nEarlier I asked: " + request.previousQuestion() + "\nYou said: " + request.previousAnswer();

        return ai.ask(instructions,
                "My code, with line numbers:\n" + numbered(request.code()) + before + "\n\nMy question: " + request.question(),
                Answer.class);
    }

    private static String inLanguage(String language) {
        return "Write every explanation in "
                + (language == null || language.isBlank() ? "English" : language.replaceAll("[^\\p{L}\\p{M} ()-]", ""))
                + ", the way people naturally speak it.";
    }

    /** Models are poor at counting lines, so we number them. */
    static String numbered(String code) {
        String[] lines = PrivateDetails.hideSecrets(code).split("\\R", -1);
        return IntStream.range(0, lines.length)
                .mapToObj(i -> (i + 1) + "| " + lines[i])
                .collect(Collectors.joining("\n"));
    }
}
