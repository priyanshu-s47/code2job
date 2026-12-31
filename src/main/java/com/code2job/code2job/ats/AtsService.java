package com.code2job.code2job.ats;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The AI reads the job description and lists what it asks for. The matching and the
 * score are plain code, so the same resume always gets the same score for the same keywords.
 */
@Service
public class AtsService {

    public record Keyword(
            @JsonPropertyDescription("Skill, tool, qualification or domain term, as the job description writes it") String term,
            @JsonPropertyDescription("True if the job requires it, false if it is a bonus") boolean required,
            @JsonPropertyDescription("Other common spellings, for example JS for JavaScript") List<String> aliases) {
    }

    public record JobAnalysis(
            String jobTitle,
            @JsonPropertyDescription("8 to 20 concrete keywords a recruiter would search for. No filler such as 'hard-working'") List<Keyword> keywords,
            @JsonPropertyDescription("3 to 6 specific edits to this resume for this job, each one sentence") List<String> suggestions) {
    }

    public record Check(String label, boolean ok, String tip) {
    }

    public record Report(String jobTitle, int score, List<Keyword> matched, List<Keyword> missing,
                         List<Check> checks, List<String> suggestions) {
    }

    private static final String INSTRUCTIONS = """
            Compare a resume with a job description.
            Take the keywords from the job description only.
            Never tell the person to claim a skill they do not have. If a skill is missing, suggest showing
            related experience, or learning it.
            """;

    private final AiClient ai;

    public AtsService(AiClient ai) {
        this.ai = ai;
    }

    public Report compare(String resume, String jobDescription) {
        var details = PrivateDetails.removeFrom(resume);
        var analysis = ai.ask(INSTRUCTIONS,
                "JOB DESCRIPTION:\n" + PrivateDetails.removeFrom(jobDescription).text() + "\n\nRESUME:\n" + details.text(),
                JobAnalysis.class);
        return report(resume, details, analysis);
    }

    static Report report(String resume, PrivateDetails details, JobAnalysis analysis) {

        List<Keyword> keywords = orEmpty(analysis.keywords());
        List<Keyword> matched = keywords.stream().filter(k -> mentions(resume, k)).toList();
        List<Keyword> missing = keywords.stream().filter(k -> !mentions(resume, k)).toList();

        int total = weight(keywords);
        int score = total == 0 ? 0 : Math.round(100f * weight(matched) / total);

        return new Report(analysis.jobTitle(), score, matched, missing, checks(resume, details), orEmpty(analysis.suggestions()));
    }

    private static int weight(List<Keyword> keywords) {
        return keywords.stream().mapToInt(k -> k.required() ? 2 : 1).sum();
    }

    static boolean mentions(String resume, Keyword keyword) {
        return Stream.concat(Stream.of(keyword.term()), orEmpty(keyword.aliases()).stream())
                .filter(term -> term != null && !term.isBlank())
                .anyMatch(term -> containsTerm(resume, term.trim()));
    }

    /** Whole terms only: "Java" is not in "JavaScript", and "C" is not in "C++" or "C#". */
    static boolean containsTerm(String text, String term) {
        String pattern = "(?<![\\p{L}\\p{N}])"
                + String.join("\\s+", Stream.of(term.split("\\s+")).map(Pattern::quote).toList())
                + "(?![\\p{L}\\p{N}+#])";
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
    }

    private static List<Check> checks(String resume, PrivateDetails details) {
        int words = resume.trim().split("\\s+").length;
        return List.of(
                new Check("Email address", !details.email().isEmpty(), "Add an email address as normal text, not inside an image."),
                new Check("Phone number", !details.phone().isEmpty(), "Add a phone number with the country code."),
                new Check("Standard section names",
                        containsTerm(resume, "Education") && (containsTerm(resume, "Experience") || containsTerm(resume, "Projects")),
                        "Use plain headings such as Experience, Projects, Education and Skills."),
                new Check("Good length", words >= 150 && words <= 900,
                        words < 150 ? "It has only " + words + " words. Add detail about what you did."
                                : "It has " + words + " words. Cut it to one or two pages."),
                new Check("Results with numbers",
                        Pattern.compile("\\d+\\s?%|[₹$€£]\\s?\\d|\\b\\d+\\+?\\s+(?:users|people|students|customers|clients|projects|members|hours|days|orders|requests)",
                                Pattern.CASE_INSENSITIVE).matcher(resume).find(),
                        "Where you know a real number, add it: users, time saved, team size."));
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
