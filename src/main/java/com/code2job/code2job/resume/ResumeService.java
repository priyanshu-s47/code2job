package com.code2job.code2job.resume;

import com.code2job.code2job.ai.AiClient;
import com.code2job.code2job.ai.PrivateDetails;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ResumeService {

    public record Draft(
            Resume resume,
            @JsonPropertyDescription("Up to 5 short questions about real details that would make this resume stronger") List<String> questions) {
    }

    public record Suggestions(@JsonPropertyDescription("Exactly 3 different rewrites") List<String> options) {
    }

    private static final String WRITING = """
            You write resumes that people and applicant tracking systems both read easily.
            Use strong plain verbs. Do not use: passionate, results-driven, dynamic, leveraged, spearheaded, cutting-edge.
            Do not add a tool because it usually goes with another one. Do not present a project as a job.
            """;

    private final AiClient ai;

    public ResumeService(AiClient ai) {
        this.ai = ai;
    }

    public Draft draft(String notes, String targetRole) {

        var details = PrivateDetails.removeFrom(notes);

        Draft draft = ai.ask(WRITING + """
                Turn the person's rough notes or old resume into a complete resume in English.
                The notes can be messy, in any language, or incomplete. Keep every real fact.
                Leave a section empty if they gave nothing for it, and ask about it in questions.
                Do not ask for contact details; [email], [phone] and [link1] are already saved.
                """, "Role I want: " + (targetRole == null || targetRole.isBlank() ? "not decided" : targetRole)
                + "\n\nMY NOTES:\n" + details.text(), Draft.class);

        if (draft.resume() == null) {
            throw new IllegalArgumentException("There was not enough to work with. Add a few lines about your studies, projects or work.");
        }
        return new Draft(restore(draft.resume().clean(), details), draft.questions() == null ? List.of() : draft.questions());
    }

    public Suggestions improve(String text, String targetRole) {
        return ai.ask(WRITING + """
                Rewrite this one piece of a resume in English, in 3 ways: shorter, clearer, and more specific to the role.
                Keep the same facts. If a number would help and none was given, do not add one.
                """, "Role: " + (targetRole == null ? "" : targetRole) + "\nText: " + PrivateDetails.removeFrom(text).text(),
                Suggestions.class);
    }

    /** Puts back the contact details that were never sent to the AI. */
    static Resume restore(Resume r, PrivateDetails details) {
        List<String> unused = new ArrayList<>(details.links());
        return new Resume(r.fullName(), r.headline(), details.email(), details.phone(), r.location(), unused, r.summary(),
                restore(r.experience(), details, unused), restore(r.projects(), details, unused),
                restore(r.education(), details, unused), r.skills(), r.extras());
    }

    private static List<Resume.Entry> restore(List<Resume.Entry> entries, PrivateDetails details, List<String> unused) {
        return entries.stream().map(e -> {
            String link = "";
            for (int i = 0; i < details.links().size(); i++) {
                if (e.link().contains("[link" + (i + 1) + "]")) {
                    link = details.links().get(i);
                    unused.remove(link);
                }
            }
            return new Resume.Entry(e.title(), e.place(), e.dates(), link, e.bullets());
        }).toList();
    }
}
