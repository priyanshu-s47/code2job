package com.code2job.code2job.learn;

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

    @Test
    void noAddressIsUsedTwice() {
        for (List<String> slugs : List.of(
                content.topics().stream().map(Content.Topic::slug).toList(),
                content.programs().stream().map(Content.Program::slug).toList(),
                content.letters().stream().map(Content.Letter::slug).toList(),
                content.sites().stream().map(Content.Site::slug).toList(),
                content.answers().stream().map(Content.Answer::slug).toList())) {
            assertEquals(slugs.size(), new HashSet<>(slugs).size(), slugs.toString());
        }
    }

    @Test
    void commonQuestionsAreAnsweredWithoutAi() {
        var known = new KnownAnswers(content);
        for (String question : List.of("What is a constructor?", "polymorphism kya hai", "difference between list and tuple", "what is deadlock")) {
            assertTrue(known.find(question, "").isPresent(), question);
        }
        // These are about the visitor's own code or life. A ready answer would be wrong.
        for (String question : List.of("why does my loop stop", "what happens in line 9", "explain my code", "")) {
            assertTrue(known.find(question, "").isEmpty(), question);
        }
    }
}
