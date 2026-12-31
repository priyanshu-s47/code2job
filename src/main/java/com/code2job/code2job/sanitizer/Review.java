package com.code2job.code2job.sanitizer;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/** What the code tutor says about a piece of code. */
public record Review(
        @JsonPropertyDescription("Programming language and framework, for example Java, Spring Boot") String language,
        @JsonPropertyDescription("Two or three sentences: what this code does, for someone seeing it for the first time") String summary,
        @JsonPropertyDescription("The building blocks found in the code: classes, methods, libraries, patterns, concepts") List<Part> parts,
        @JsonPropertyDescription("Every exception or runtime error this code throws, catches, or can realistically hit") List<ExceptionNote> exceptions,
        List<Issue> issues,
        @JsonPropertyDescription("The complete improved code, without line numbers") String improvedCode,
        @JsonPropertyDescription("What changed in the improved code and why, one sentence each") List<String> changes,
        Challenge challenge,
        @JsonPropertyDescription("Resume bullets backed by visible code only. No made-up numbers") List<String> resumeBullets
) {

    public record Part(
            @JsonPropertyDescription("Name as it appears in the code") String name,
            @JsonPropertyDescription("Class, method, library, annotation, pattern or concept") String kind,
            @JsonPropertyDescription("What it does here") String meaning) {
    }

    public record ExceptionNote(
            @JsonPropertyDescription("Exact type name, for example NullPointerException") String name,
            @JsonPropertyDescription("thrown = the code throws it, handled = the code catches it, possible = nothing deals with it") Status status,
            @JsonPropertyDescription("Line number from the numbered code, 0 if it is not tied to one line") int line,
            @JsonPropertyDescription("The input or situation that triggers it") String when,
            @JsonPropertyDescription("How to prevent or handle it") String fix) {
    }

    public enum Status { thrown, handled, possible }

    public record Issue(
            String title,
            Category category,
            Severity severity,
            @JsonPropertyDescription("Line number from the numbered code, 0 if it is not tied to one line") int line,
            @JsonPropertyDescription("Why it matters, with a concrete consequence") String why,
            String fix) {
    }

    public enum Category { bug, security, performance, readability }

    public enum Severity { high, medium, low }

    public record Challenge(
            @JsonPropertyDescription("One small, specific change the learner should write on their own. Never contains the answer") String task,
            @JsonPropertyDescription("Two or three hints from gentle to strong. The last may name the exact API but not the full code") List<String> hints) {
    }
}
