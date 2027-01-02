package com.code2job.code2job.learn;

import com.code2job.code2job.web.Words;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Our own content is typed by hand, so these tests catch typing mistakes. */
class ContentTest {

    private final Content content = new Content(new JsonMapper());

    ContentTest() throws IOException {
    }

    @Test
    void everyFieldOfALetterExists() {
        for (var letter : content.letters()) {
            Set<String> fields = new HashSet<>();
            letter.fields().forEach(f -> assertTrue(fields.add(f.id()), letter.slug() + " has " + f.id() + " twice"));
            var used = Pattern.compile("\\{(\\w+)}|(?m)^\\?(\\w+)\\|").matcher(letter.subject() + "\n" + letter.body());
            Set<String> inText = new HashSet<>();
            while (used.find()) {
                inText.add(used.group(1) != null ? used.group(1) : used.group(2));
            }
            assertEquals(fields, inText, letter.slug());
        }
    }

    @Test
    void everyProgramIsCompleteInFiveLanguages() {
        for (var program : content.programs()) {
            assertEquals(Set.of("python", "java", "javascript", "c", "cpp"), program.code().keySet(), program.slug());
            assertFalse(program.output().isBlank() || program.steps().isEmpty(), program.slug());
        }
    }

    /** The answers themselves are run by src/test/dsa/check.js. */
    @Test
    void everyDsaTopicHasFiveProblemsOfEachLevel() {
        assertEquals(27, content.dsa().size());
        for (var topic : content.dsa()) {
            assertEquals(List.of("easy", "easy", "easy", "easy", "easy", "medium", "medium", "medium", "medium", "medium", "hard", "hard", "hard", "hard", "hard"),
                    topic.problems().stream().map(Content.DsaProblem::level).toList(), topic.slug());
            assertEquals(15, topic.problems().stream().map(Content.DsaProblem::slug).distinct().count(), topic.slug());
            topic.view().get("steps").forEach(step -> assertTrue(step.get(0).asInt() < topic.demo().size(), topic.slug()));
            topic.view().get("draw").forEach(name -> assertTrue(topic.code().contains(name.asString()), topic.slug() + " never has " + name));
            for (var problem : topic.problems()) {
                assertTrue(problem.python().contains("def " + problem.fn() + "("), problem.slug());
                assertTrue(problem.java().contains(" " + problem.fn() + "("), problem.slug());
                problem.tests().forEach(test -> assertEquals(problem.params().size(), test.get(0).size(), problem.slug()));
            }
        }
    }

    /** The answers themselves are run by src/test/course/check.js. */
    @Test
    void everyCourseTopicHasFiveProblemsOfEachLevel() {
        assertEquals(34, content.course().size());
        var guides = content.guides().stream().map(Content.Guide::slug).toList();
        for (String language : guides) {
            assertTrue(content.course(language).size() >= 8, language);
        }
        for (var topic : content.course()) {
            assertEquals(List.of("easy", "easy", "easy", "easy", "easy", "medium", "medium", "medium", "medium", "medium", "hard", "hard", "hard", "hard", "hard"),
                    topic.problems().stream().map(Content.CourseProblem::level).toList(), topic.slug());
            assertEquals(15, topic.problems().stream().map(Content.CourseProblem::slug).distinct().count(), topic.slug());
            assertEquals(topic.code().keySet(), topic.notes().keySet(), topic.slug());
            topic.view().get("steps").forEach(step -> assertTrue(topic.langs().contains("sql") || step.get(0).asInt() < topic.demo().size(), topic.slug()));
            for (var problem : topic.problems()) {
                assertEquals(Set.copyOf(topic.langs()), problem.answer().keySet(), problem.slug());
                assertEquals(3, problem.hints().size(), problem.slug());
                assertTrue(problem.slips().size() >= 2 && problem.tests().size() >= 2, problem.slug());
                // A typical mistake must be told apart from the right answer by what the program prints.
                problem.slips().forEach(slip -> assertEquals(problem.tests().size(), slip.get(1).size(), problem.slug()));
            }
        }
    }

    @Test
    void noAddressIsUsedTwice() {
        for (List<String> slugs : List.of(
                content.dsa().stream().map(Content.DsaTopic::slug).toList(),
                content.topics().stream().map(Content.Topic::slug).toList(),
                content.programs().stream().map(Content.Program::slug).toList(),
                content.letters().stream().map(Content.Letter::slug).toList(),
                content.sites().stream().map(Content.Site::slug).toList(),
                content.answers().stream().map(Content.Answer::slug).toList())) {
            assertEquals(slugs.size(), new HashSet<>(slugs).size(), slugs.toString());
        }
    }

    @Test
    void commonQuestionsAreAnsweredWithoutAi() throws IOException {
        var known = new KnownAnswers(content, new Words(new JsonMapper()));
        for (String question : List.of("What is a constructor?", "polymorphism kya hai", "difference between list and tuple", "what is deadlock",
                "stack kya hai", "what is a sliding window", "time complexity of binary search")) {
            assertTrue(known.find(question, "").isPresent(), question);
        }
        assertEquals("/dsa/queue", known.find("what is a queue?", "dsa/queue").orElseThrow().path());
        // Without an AI the closest answers are shown. Questions in Hinglish find them too.
        for (String question : List.of("what is an infinite loop", "loop kabhi khatam nahi ho raha")) {
            assertEquals("A `while` loop that never ends.", known.near(question, "learn/java/loops").getFirst().question(), question);
        }
        assertTrue(known.near("zzzz", "").isEmpty());
        // These are about the visitor's own code or life. A ready answer would be wrong.
        for (String question : List.of("why does my loop stop", "what happens in line 9", "explain my code", "")) {
            assertTrue(known.find(question, "").isEmpty(), question);
        }
    }
}
