package com.code2job.code2job.learn;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/** The lessons, language guides and mentor answers we wrote ourselves. They cost no AI and load instantly. */
@Component
public class Content {

    public record Guide(String slug, String name, String title, String description, String intro, List<String> goodFor,
                        List<String> projects, List<List<String>> mistakes, List<List<String>> faqs, String starter) {
    }

    /** example holds one short program per language. tests are pairs of input and expected output. */
    public record Lesson(String id, String title, String idea, String task, List<List<String>> tests,
                         List<String> hints, Map<String, String> example) {
    }

    public record Answer(String slug, String topic, String question, String summary, List<String> steps, String note,
                         List<String> links, String words) {
    }

    private final List<Guide> guides;
    private final List<Lesson> lessons;
    private final List<Answer> answers;

    public Content(JsonMapper json) throws IOException {
        guides = List.of(read(json, "content/guides.json", Guide[].class));
        lessons = List.of(read(json, "static/content/lessons.json", Lesson[].class));
        answers = List.of(read(json, "content/answers.json", Answer[].class));
    }

    public List<Guide> guides() {
        return guides;
    }

    public List<Lesson> lessons() {
        return lessons;
    }

    public List<Answer> answers() {
        return answers;
    }

    private static <T> T read(JsonMapper json, String path, Class<T> type) throws IOException {
        try (InputStream file = new ClassPathResource(path).getInputStream()) {
            return json.readValue(file, type);
        }
    }
}
