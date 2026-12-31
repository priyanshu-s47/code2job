package com.code2job.code2job.ats;

import com.code2job.code2job.ai.PrivateDetails;
import com.code2job.code2job.ats.AtsService.JobAnalysis;
import com.code2job.code2job.ats.AtsService.Keyword;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtsServiceTest {

    @Test
    void matchesWholeTermsOnly() {
        assertFalse(AtsService.containsTerm("I know JavaScript", "Java"));
        assertFalse(AtsService.containsTerm("I know C++ and C#", "C"));
        assertTrue(AtsService.containsTerm("I know C++ and C#.", "C++"));
        assertTrue(AtsService.containsTerm("Used node.js, daily", "Node.js"));
        assertTrue(AtsService.containsTerm("Spring\n  Boot APIs", "spring boot"));
    }

    @Test
    void requiredKeywordsCountDouble() {
        var analysis = new JobAnalysis("Dev", List.of(
                new Keyword("Java", true, List.of()),
                new Keyword("Kubernetes", false, List.of("K8s")),
                new Keyword("Docker", true, null)), null);
        String resume = "Java and k8s";

        var report = AtsService.report(resume, PrivateDetails.removeFrom(resume), analysis);

        assertEquals(60, report.score());
        assertEquals(List.of("Docker"), report.missing().stream().map(Keyword::term).toList());
        assertEquals(List.of(), report.suggestions());
    }

    @Test
    void noKeywordsMeansZeroNotACrash() {
        assertEquals(0, AtsService.report("x", PrivateDetails.removeFrom("x"), new JobAnalysis("", null, null)).score());
    }
}
