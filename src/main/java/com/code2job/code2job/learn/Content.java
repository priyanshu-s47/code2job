package com.code2job.code2job.learn;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    /** How a calculator counts, in words, and a table to look a number up. */
    public record Counted(List<String> how, List<String> head, List<List<String>> rows, String note) {
    }

    public record Part(String name, String ask, int limit) {
    }

    /** What one job site or network wants to know about you. */
    public record Site(String slug, String name, String title, String why, List<Part> parts, List<String> checklist) {
    }

    /** view is what the moving picture on the page draws: the steps of demo, recorded once when the topic was written. */
    public record DsaTopic(String slug, String name, String group, String words, String line, String picture, List<String> idea,
                           List<String> clues, List<List<String>> demo, JsonNode view, List<List<String>> cost, String java,
                           List<List<String>> mistakes, List<List<String>> doubts, List<DsaProblem> problems) {

        /** The demo as one program. */
        public String code() {
            return demo.stream().map(List::getFirst).collect(Collectors.joining("\n"));
        }
    }

    /** level is easy, medium or hard. tests are pairs of arguments and the one right answer. */
    public record DsaProblem(String slug, String level, String name, String teaches, String story, String fn, List<List<String>> params,
                             String returns, JsonNode tests, String because, String think, List<String> hints, List<String> plan,
                             String python, String java, String why, String cost) {
    }

    /**
     * One topic of a programming language. Topics such as loops are shared: langs are the languages with answers,
     * and code has an example for every language that teaches the topic. {lang} in notes, code and demo is the address name of a language.
     */
    public record CourseTopic(String slug, List<String> langs, String name, String group, String words, String line, String picture,
                              List<String> idea, List<List<String>> mistakes, List<List<String>> doubts, Map<String, List<String>> notes,
                              Map<String, String> code, String prints, List<Map<String, String>> demo, JsonNode view, List<CourseProblem> problems) {
    }

    /**
     * tests are pairs of input and output, in SQL the right rows for each of our two shops. start is what the learner finds in the editor.
     * slips are typical mistakes: what to say, and what such a program prints for each test. So we can name the mistake without any AI.
     */
    public record CourseProblem(String slug, String level, String name, String teaches, String story, String because, String think,
                                List<String> hints, List<String> plan, String why, JsonNode tests, Map<String, String> answer,
                                Map<String, String> start, JsonNode slips, Boolean ordered, String after) {
    }

    private final List<Guide> guides;
    private final List<Lesson> lessons;
    private final List<Answer> answers;
    private final List<Topic> topics;
    private final List<Program> programs;
    private final List<Letter> letters;
    private final Map<String, Counted> counted;
    private final List<Site> sites;
    private final List<DsaTopic> dsa;
    private final List<CourseTopic> course;

    public Content(JsonMapper json) throws IOException {
        guides = List.of(read(json, "content/guides.json", Guide[].class));
        lessons = List.of(read(json, "static/content/lessons.json", Lesson[].class));
        answers = List.of(read(json, "content/answers.json", Answer[].class));
        topics = List.of(read(json, "content/questions.json", Topic[].class));
        programs = List.of(read(json, "content/programs.json", Program[].class));
        letters = List.of(read(json, "content/letters.json", Letter[].class));
        counted = json.readValue(new ClassPathResource("content/calculators.json").getContentAsByteArray(), new TypeReference<Map<String, Counted>>() { });
        sites = List.of(read(json, "content/profiles.json", Site[].class));
        List<DsaTopic> found = new ArrayList<>();
        for (String slug : read(json, "content/dsa/order.json", String[].class)) {
            found.add(read(json, "content/dsa/" + slug + ".json", DsaTopic.class));
        }
        dsa = List.copyOf(found);
        List<CourseTopic> lessons = new ArrayList<>();
        for (String file : read(json, "content/course/order.json", String[].class)) {
            lessons.add(read(json, "content/course/" + file + ".json", CourseTopic.class));
        }
        course = List.copyOf(lessons);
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

    /** By the last part of the address, such as "gratuity". */
    public Map<String, Counted> counted() {
        return counted;
    }

    public List<Letter> letters() {
        return letters;
    }

    public List<Site> sites() {
        return sites;
    }

    public List<DsaTopic> dsa() {
        return dsa;
    }

    public List<CourseTopic> course() {
        return course;
    }

    /** The topics of one programming language, in learning order. */
    public List<CourseTopic> course(String language) {
        return course.stream().filter(t -> t.code().containsKey(language)).toList();
    }

    private static <T> T read(JsonMapper json, String path, Class<T> type) throws IOException {
        try (InputStream file = new ClassPathResource(path).getInputStream()) {
            return json.readValue(file, type);
        }
    }
}
