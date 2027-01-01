package com.code2job.code2job.resume;

import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Objects;

/** One block of the printed resume. PDF and Word both print this list, so they always agree. */
public record Section(String title, String text, List<Resume.SkillGroup> skills, List<Resume.Entry> entries, List<String> bullets) {

    /** A section the visitor added, such as "Volunteering". */
    public record Custom(@Size(max = 40) String id,
                         @Size(max = 80, message = "A section title is too long.") String title,
                         @Size(max = 30, message = "Keep it to 30 points per section.") List<@Size(max = 800, message = "A point is too long.") String> items) {
    }

    static List<Section> of(Resume r, List<Custom> custom, Design design, List<String> ids) {
        return ids.stream().distinct().map(id -> one(r, custom, design, id)).filter(Objects::nonNull).toList();
    }

    private static Section one(Resume r, List<Custom> custom, Design design, String id) {
        String title = design.titles().getOrDefault(id, "").strip();
        return switch (id) {
            case "summary" -> r.summary().isEmpty() ? null : new Section(or(title, "Summary"), r.summary(), List.of(), List.of(), List.of());
            case "skills" -> r.skills().isEmpty() ? null : new Section(or(title, "Skills"), "", r.skills(), List.of(), List.of());
            case "experience" -> entries(or(title, "Experience"), r.experience());
            case "projects" -> entries(or(title, "Projects"), r.projects());
            case "education" -> entries(or(title, "Education"), r.education());
            case "extras" -> bullets(or(title, "Additional Information"), r.extras());
            default -> custom.stream().filter(c -> id.equals(c.id())).findFirst()
                    .map(c -> bullets(or(c.title(), "More"), Resume.texts(c.items()))).orElse(null);
        };
    }

    private static Section entries(String title, List<Resume.Entry> entries) {
        return entries.isEmpty() ? null : new Section(title, "", List.of(), entries, List.of());
    }

    private static Section bullets(String title, List<String> items) {
        return items.isEmpty() ? null : new Section(title, "", List.of(), List.of(), items);
    }

    private static String or(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }
}
