package com.code2job.code2job.learn;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.code2job.code2job.web.Words;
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

import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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

    /** course is dsa or a programming language. topic and problem are the names in the address. We know their text, so the browser doesn't send it. */
    public record TopicExplainRequest(
            @Size(max = 20) String course,
            @NotBlank(message = "Choose a topic.") @Size(max = 60) String topic,
            @Size(max = 80) String problem,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record TopicHelpRequest(
            @NotNull(message = "Choose what you need.") Help help,
            @Size(max = 20) String course,
            @NotBlank(message = "Choose a topic.") @Size(max = 60) String topic,
            @Size(max = 80) String problem,
            @Size(max = 20) String language,
            @Size(max = 12_000, message = "Keep the code under 12,000 characters here.") String code,
            @Size(max = 3000, message = "The output is too long.") String output,
            @Size(max = 600, message = "Keep the question under 600 characters.") String question,
            @Size(max = 40, message = "Pick a language from the list.") String explainIn) {
    }

    public record MentorRequest(
            @NotBlank(message = "Type your question first.") @Size(max = 1500, message = "Keep the question under 1,500 characters.") String question,
            @Size(max = 1500) String previousQuestion,
            @Size(max = 3000) String previousAnswer,
            @Size(max = 200) String page) {
    }

    public enum Tool { resume, ats, letters, interview, linkedin, roadmap, learn, tutor, checker, none }

    public record MentorAnswer(
            @JsonPropertyDescription("The answer itself, in the first sentence. Then what helps to understand it. Under 180 words, plain text, short paragraphs") String answer,
            @JsonPropertyDescription("Code or a worked calculation, only if it helps. Otherwise empty") String example,
            @JsonPropertyDescription("2 to 5 steps in order, each one sentence, only if there is something to do. Otherwise empty") List<String> steps,
            @JsonPropertyDescription("Only for advice about learning or work: the first thing to do today. Otherwise empty") String today,
            @JsonPropertyDescription("none, unless the question is about coding, a resume, a job or an interview. Then the page on this site that helps") Tool tool) {
    }

    private static final String DSA = """
            The person is a beginner and knows only what comes before this topic. Explain every technical word the first time.
            Use one everyday comparison and very small numbers.
            """;

    private static final String TUTOR = """
            You are a patient tutor sitting next to a beginner who is practising %s.
            Never write the full solution. Help them see the next step on their own.
            Write in %s, the way people naturally speak it. If my question is in another language or script, answer in that one instead.
            Keep code and technical names in English.
            """;

    private final AiClient ai;
    private final Content content;
    private final KnownAnswers known;

    private final Words words;
    private final Wikipedia wikipedia;

    public LearnController(AiClient ai, Content content, KnownAnswers known, Words words, Wikipedia wikipedia) {
        this.wikipedia = wikipedia;
        this.words = words;
        this.ai = ai;
        this.content = content;
        this.known = known;
    }

    /** An answer we already wrote, or nothing. The tutor and the mentor ask here before they ask the AI. */
    @GetMapping("/known")
    public ResponseEntity<KnownAnswers.Found> known(@RequestParam String q, @RequestParam(required = false) String topic,
                                                    @RequestParam(defaultValue = "en") String lang) {
        var sum = Sums.solve(q);
        if (sum.isPresent()) {
            return ResponseEntity.ok(new KnownAnswers.Found(q.strip(), sum.get(), null, "/calculators"));
        }
        String spoken = Words.languageOf(q, lang);
        var ours = known.find(q, topic);
        return ours.map(f -> say(spoken, f))
                // The AI understands every question. So we go first only if this is exactly our question and we have the answer in that language.
                .filter(f -> !ai.ready() || (KnownAnswers.same(q, f.question()) || KnownAnswers.same(q, ours.get().question()))
                        && (spoken.equals("en") || !ours.get().answer().equals(f.answer())))
                .map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    /** The Wikipedia article about it, then up to three answers of ours that come close. The pages show them when no AI answers. */
    @GetMapping("/known/near")
    public List<KnownAnswers.Found> near(@RequestParam String q, @RequestParam(required = false) String topic,
                                         @RequestParam(defaultValue = "en") String lang) {
        String spoken = Words.languageOf(q, lang);
        return Stream.concat(wikipedia.find(PrivateDetails.removeFrom(q).text(), Words.wikipediaOf(spoken)).stream(),
                known.near(q, topic).stream().map(f -> say(spoken, f))).toList();
    }

    private KnownAnswers.Found say(String lang, KnownAnswers.Found f) {
        return new KnownAnswers.Found(words.say(lang, f.question()), sayAll(lang, f.answer()), f.code(), f.path());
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

    @PostMapping("/topic/explain")
    public TutorAnswer explainTopic(@Valid @RequestBody TopicExplainRequest r) {
        return ai.askShared(TUTOR.formatted(subject(r.course()), spoken(r.explainIn())) + DSA
                + (r.problem() == null ? "Explain this topic from zero." : "Explain what this problem asks and walk through the example. Don't say how to solve it."),
                about(r.course(), r.topic(), r.problem()), TutorAnswer.class);
    }

    @PostMapping("/topic/help")
    public TutorAnswer helpTopic(@Valid @RequestBody TopicHelpRequest r) {
        String want = switch (r.help()) {
            case error -> "Explain what went wrong in the output, which line causes it, and how to think about fixing it.";
            case hint -> "Look at the code and give one small hint for the next step. If the idea is right, say so first.";
            case question -> "Answer the question.";
        };
        String code = r.code() == null || r.code().isBlank() ? "" : "\nMy " + orNone(r.language()) + " code:\n" + PrivateDetails.hideSecrets(r.code())
                + "\nOutput: " + orNone(r.output());
        return ai.ask(TUTOR.formatted(subject(r.course()), spoken(r.explainIn())) + DSA + want,
                about(r.course(), r.topic(), r.problem()) + code + (r.help() == Help.question ? "\nMy question: " + safe(orNone(r.question())) : ""), TutorAnswer.class);
    }

    private String subject(String course) {
        return content.guides().stream().filter(g -> g.slug().equals(course)).map(Content.Guide::name).findFirst().orElse("data structures and algorithms");
    }

    private String about(String course, String topicSlug, String problemSlug) {
        if (course != null && !course.isBlank() && !course.equals("dsa")) {
            return aboutLesson(course, topicSlug, problemSlug);
        }
        var topic = content.dsa().stream().filter(t -> t.slug().equals(topicSlug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That topic does not exist."));
        String text = "Topic: " + topic.name() + ". " + topic.line() + "\n";
        if (problemSlug == null || problemSlug.isBlank()) {
            return text + String.join(" ", topic.idea()) + "\nExample:\n" + topic.code();
        }
        var problem = topic.problems().stream().filter(p -> p.slug().equals(problemSlug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That problem does not exist."));
        return text + "Problem: " + problem.story() + "\nFunction: " + problem.fn() + problem.params() + "\nExample, arguments then answer: " + problem.tests().get(0)
                + "\n" + problem.because() + "\nThe way we teach it: " + String.join(" ", problem.plan());
    }

    private String aboutLesson(String language, String topicSlug, String problemSlug) {
        var topic = content.course(language).stream().filter(t -> t.slug().equals(topicSlug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That topic does not exist."));
        String text = "Topic: " + topic.name() + ". " + topic.line() + "\n";
        if (problemSlug == null || problemSlug.isBlank()) {
            return text + String.join(" ", topic.idea()) + "\nExample:\n" + topic.code().get(language);
        }
        var problem = topic.problems().stream().filter(p -> p.slug().equals(problemSlug)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That problem does not exist."));
        return text + "Problem: " + problem.story() + "\nExample: " + problem.tests().get(0) + "\n" + problem.because()
                + "\nThe way we teach it: " + String.join(" ", problem.plan());
    }

    /** An answer can be several sentences of ours put together, each with its own translation. */
    private String sayAll(String lang, String text) {
        return text.lines().map(line -> words.say(lang, line)).collect(Collectors.joining("\n"));
    }

    @PostMapping("/mentor/ask")
    public MentorAnswer ask(@Valid @RequestBody MentorRequest r) {
        String before = r.previousQuestion() == null || r.previousQuestion().isBlank() ? ""
                : "Earlier I asked: " + safe(r.previousQuestion()) + "\nYou said: " + safe(orNone(r.previousAnswer())) + "\n\n";
        String instructions = ANYTHING.formatted(LocalDate.now());
        String asked = before + (r.page() == null || r.page().isBlank() ? "" : "I am on the page: " + safe(r.page()) + "\n") + "My question: " + safe(r.question());
        // "What is gravity?" is asked by many. Questions about somebody's own life are not shared.
        boolean shared = before.isEmpty() && r.question().length() < 150 && safe(r.question()).equals(r.question()) && !OWN.matcher(r.question()).find();
        String lang = Words.languageOf(r.question(), "en");
        String letters = Words.lettersOf(r.question(), lang);
        // "Tanglish (Tamil in English letters)" tells a model more than "the language of my question".
        String tongue = "Roman".equals(letters) || lang.equals("spanglish") ? Words.language(lang).explainIn() : "the language of my question";
        String input = asked + (letters == null && !lang.equals("spanglish") ? "" : "\n(Write all of the answer in " + tongue
                + (letters == null ? "" : ", in " + letters + " letters") + ".)");
        Supplier<String> notes = () -> {
            String found = shared ? wikipedia.notes(r.question(), Words.wikipediaOf(lang)) : "";
            return found.isEmpty() ? "" : "\n\n(Background for you, from Wikipedia today. I did not write it and can't see it. Use only what fits my question and never mention it:\n" + found + ")";
        };
        MentorAnswer answer = answer(instructions, input, notes, shared);
        if (Words.writtenIn(letters, answer.answer())) {
            return answer;
        }
        // A model that slipped into English gets one more chance. An answer nobody can read is no answer.
        return answer(instructions, input + "\nImportant: your last answer was in the wrong letters. Use only " + letters + " letters, except for code and names.", notes, shared);
    }

    private MentorAnswer answer(String instructions, String input, Supplier<String> notes, boolean shared) {
        return shared ? ai.askShared(instructions, input, notes, MentorAnswer.class) : ai.ask(instructions, input, MentorAnswer.class);
    }

    private static final Pattern OWN = Pattern.compile("(?iu)\\b(i|i'm|me|my|main|mera|meri|mere|mujhe|hum|humara|yo|mi)\\b|मैं|मेर|मुझे|मला|माझ|আমি|আমার|నేను|నా|நான்|என்|હું|માર");

    private static final String ANYTHING = """
            People ask you anything: code, school and college subjects, science, maths, history, language, exams, jobs, everyday life.
            Here the person's message is a question for you, and you answer it from your own knowledge.
            - Answer the question that was asked, directly and correctly, whatever the subject. Never say that it is not your subject and never answer a different question.
            - Write every field in exactly the language and script of the question: Hindi in Devanagari for Hindi, Roman letters for Hinglish, Tanglish and the like, Tamil for Tamil, and so on for every language.
            - If the question is unclear, answer the most likely meaning and say in one sentence which meaning you took.
            - Solve maths carefully and check the result before you write it.
            - If you are not sure, say so. Never guess a name, number, date, link or quote.
            - Today is %s. Mention the date only when it matters. News, prices, office holders, results and exam dates may have changed since you learned them. Say that in one sentence and name the official place to check.
            - Health, law and money: general information, and who to see for a real decision.
            - Learning and jobs: be honest about time and effort. Never promise a job or a salary.
            - If they sound very low or unsafe, be kind, and tell them to talk to someone they trust or a local helpline today.
            - Say no in one kind sentence only to something that would hurt people.
            """;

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
