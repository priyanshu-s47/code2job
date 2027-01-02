package com.code2job.code2job.learn;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/** Everything we wrote ourselves: lessons, guides, answers, programs, letters. It costs no AI and loads instantly. */
@Component
public class Content {

    /** more is a free place to read on, as name and address. */
    public record Guide(String slug, String name, String title, String description, String intro, List<String> goodFor,
                        List<String> projects, List<List<String>> mistakes, List<List<String>> faqs, String starter, List<String> more) {
    }

    /** example holds one short program per language. tests are pairs of input and expected output. */
    public record Lesson(String id, String title, String idea, String task, List<List<String>> tests,
                         List<String> hints, Map<String, String> example) {
    }

    public record Answer(String slug, String topic, String question, String summary, List<String> steps, String note,
                         List<String> links, String words) {
    }

    public record Question(String q, String a, String code) {
    }

    /** Interview questions for one subject. */
    public record Topic(String slug, String name, String group, String title, String description, String words, List<Question> questions) {
    }

    public record Program(String slug, String name, String words, String level, String idea, List<String> steps, String next,
                          String output, Map<String, String> code) {
    }

    public record Field(String id, String label, String example) {
    }

    /** A ready letter. {name} in the text is a field. A line that starts with ?cover| is left out when cover is empty. */
    public record Letter(String slug, String name, String group, String title, String description, String words,
                         List<Field> fields, String subject, String body, List<String> tips) {
    }

    public record Part(String name, String ask, int limit) {
    }

    /** What one job site or network wants to know about you. */
    public record Site(String slug, String name, String title, String why, List<Part> parts, List<String> checklist) {
    }

    private final List<Guide> guides;
    private final List<Lesson> lessons;
    private final List<Answer> answers;
    private final List<Topic> topics;
    private final List<Program> programs;
    private final List<Letter> letters;
    private final List<Site> sites;

    public Content(JsonMapper json) throws IOException {
        guides = List.of(read(json, "content/guides.json", Guide[].class));
        lessons = List.of(read(json, "static/content/lessons.json", Lesson[].class));
        answers = List.of(read(json, "content/answers.json", Answer[].class));
        topics = List.of(read(json, "content/questions.json", Topic[].class));
        programs = List.of(read(json, "content/programs.json", Program[].class));
        letters = List.of(read(json, "content/letters.json", Letter[].class));
        sites = List.of(read(json, "content/profiles.json", Site[].class));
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

    public List<Topic> topics() {
        return topics;
    }

    public List<Program> programs() {
        return programs;
    }

    public List<Letter> letters() {
        return letters;
    }

    public List<Site> sites() {
        return sites;
    }

    private static <T> T read(JsonMapper json, String path, Class<T> type) throws IOException {
        try (InputStream file = new ClassPathResource(path).getInputStream()) {
            return json.readValue(file, type);
        }
    }
}
