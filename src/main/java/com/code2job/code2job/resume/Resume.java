package com.code2job.code2job.resume;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

/** One resume. The AI fills it, the editor changes it, and the PDF and Word files are made from it. */
public record Resume(
        @Size(max = 120, message = "The name is too long.") String fullName,
        @JsonPropertyDescription("Target role, for example Java Backend Developer") @Size(max = 160, message = "The headline is too long.") String headline,
        @JsonPropertyDescription("Always empty") @Size(max = 160, message = "The email is too long.") String email,
        @JsonPropertyDescription("Always empty") @Size(max = 60, message = "The phone number is too long.") String phone,
        @JsonPropertyDescription("City and country, if given") @Size(max = 160, message = "The location is too long.") String location,
        @JsonPropertyDescription("Always empty") @Size(max = 8, message = "Keep it to 8 links.") List<@Size(max = 300, message = "A link is too long.") String> links,
        @JsonPropertyDescription("Two to three plain sentences: who they are, what they can do, what they want") @Size(max = 3000, message = "The summary is too long.") String summary,
        @Size(max = 20, message = "Keep it to 20 jobs.") List<@Valid Entry> experience,
        @Size(max = 20, message = "Keep it to 20 projects.") List<@Valid Entry> projects,
        @JsonPropertyDescription("title = degree, place = school, bullets = grade or relevant courses if given") @Size(max = 20, message = "Keep it to 20 education entries.") List<@Valid Entry> education,
        @Size(max = 20, message = "Keep it to 20 skill groups.") List<@Valid SkillGroup> skills,
        @JsonPropertyDescription("Certificates, awards, languages and anything else worth showing") @Size(max = 30, message = "Keep it to 30 extra points.") List<@Size(max = 600, message = "An extra point is too long.") String> extras
) {

    public record Entry(
            @JsonPropertyDescription("Job title, project name or degree") @Size(max = 200, message = "A title is too long.") String title,
            @JsonPropertyDescription("Company, school, or the project's technologies") @Size(max = 300, message = "A company, school or tech line is too long.") String place,
            @JsonPropertyDescription("For example Jan 2024 - Present. Empty if not given") @Size(max = 80, message = "A date is too long.") String dates,
            @JsonPropertyDescription("A token such as [link1] if the text ties that link to this entry, else empty") @Size(max = 300, message = "A link is too long.") String link,
            @JsonPropertyDescription("Start with a verb. What they did, with what, and the result if they gave one") @Size(max = 15, message = "Keep it to 15 bullets per entry.") List<@Size(max = 800, message = "A bullet is too long.") String> bullets) {
    }

    public record SkillGroup(
            @JsonPropertyDescription("For example Languages, Frameworks, Databases, Tools") @Size(max = 80, message = "A skill group name is too long.") String name,
            @JsonPropertyDescription("Comma-separated skills the person mentioned") @Size(max = 600, message = "A skill list is too long.") String items) {
    }

    /** Replaces nulls and blank rows, so the templates never have to check. */
    public Resume clean() {
        return new Resume(text(fullName), text(headline), text(email), text(phone), text(location), texts(links),
                text(summary), entries(experience), entries(projects), entries(education),
                skills == null ? List.of() : skills.stream()
                        .map(s -> new SkillGroup(text(s.name()), text(s.items())))
                        .filter(s -> !s.items().isEmpty()).toList(),
                texts(extras));
    }

    private static List<Entry> entries(List<Entry> list) {
        return list == null ? List.of() : list.stream()
                .map(e -> new Entry(text(e.title()), text(e.place()), text(e.dates()), text(e.link()), texts(e.bullets())))
                .filter(e -> !(e.title() + e.place() + String.join("", e.bullets())).isEmpty()).toList();
    }

    private static List<String> texts(List<String> list) {
        return list == null ? List.of() : list.stream().map(Resume::text).filter(s -> !s.isEmpty()).toList();
    }

    /** Also drops control characters, which are not allowed inside Word and PDF source files. */
    private static String text(String value) {
        return value == null ? "" : value.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").strip();
    }
}
