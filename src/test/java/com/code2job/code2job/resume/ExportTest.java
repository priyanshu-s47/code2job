package com.code2job.code2job.resume;

import com.code2job.code2job.ai.PrivateDetails;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ExportTest {

    @Autowired
    PdfExporter pdf;
    @Autowired
    WordExporter word;

    static Resume sample(String name) {
        return new Resume(name, "R&D <Engineer>", "a@example.com", "+91 98765 43210", null, List.of("github.com/a"),
                "Builds tools & fixes bugs.",
                List.of(new Resume.Entry("Intern", "Acme", "Jan 2024 - Present", null, List.of("Cut build time from 9 to 4 minutes", " "))),
                List.of(new Resume.Entry("", "", "", "", null)), null,
                List.of(new Resume.SkillGroup("Languages", "C++, Java")), List.of("Won ₹5,000 at a hackathon")).clean();
    }

    @ParameterizedTest
    @EnumSource(ResumeStyle.class)
    void pdfHasRealTextInReadingOrder(ResumeStyle style) {
        String text = FileText.read("a.pdf", pdf.export(sample("José Álvarez"), style, "#2447d8"));

        assertTrue(text.contains("José Álvarez"), text);
        assertTrue(text.contains("R&D <Engineer>"), text);
        assertTrue(text.contains("Won Rs. 5,000"), text);
        // The order in the file is the order an ATS reads.
        int at = -1;
        for (String part : List.of("José", "R&D", "a@example.com", "Summary", "Skills", "Experience", "Intern", "Jan 2024", "Acme", "Cut build", "Additional")) {
            int next = text.indexOf(part);
            assertTrue(next > at, part + " is out of order in:\n" + text);
            at = next;
        }
        assertTrue(!text.contains("Projects") && !text.contains("Education"), "empty sections must not be printed");
    }

    @ParameterizedTest
    @EnumSource(ResumeStyle.class)
    void wordFileOpensWithHeadingsAndBullets(ResumeStyle style) throws Exception {
        byte[] file = word.export(sample("प्रिया शर्मा"), style, "#2447d8");

        try (var doc = new XWPFDocument(new ByteArrayInputStream(file))) {
            var headings = doc.getParagraphs().stream().filter(p -> "Heading1".equals(p.getStyle())).map(p -> p.getText()).toList();
            var bullets = doc.getParagraphs().stream().filter(p -> p.getNumID() != null).map(p -> p.getText()).toList();
            assertEquals(List.of("Summary", "Skills", "Experience", "Additional Information"), headings);
            assertEquals(List.of("Cut build time from 9 to 4 minutes", "Won ₹5,000 at a hackathon"), bullets);
        }
        assertTrue(FileText.read("a.docx", file).contains("प्रिया शर्मा"));
    }

    @Test
    void pdfExplainsLettersItCannotShow() {
        var problem = assertThrows(IllegalArgumentException.class, () -> pdf.export(sample("प्रिया"), ResumeStyle.modern, "#2447d8"));
        assertTrue(problem.getMessage().contains("Word"));
    }

    @Test
    void brokenUploadsGetAClearMessage() {
        assertThrows(IllegalArgumentException.class, () -> FileText.read("a.pdf", "not a pdf".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> FileText.read("a.exe", new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> FileText.read("a.txt", " ".getBytes()));
    }

    @Test
    void contactDetailsAndProjectLinksComeBack() {
        var details = PrivateDetails.removeFrom("a@b.com linkedin.com/in/a and github.com/a/app");
        var fromAi = new Resume("A", "", "", "", "", null, "", null,
                List.of(new Resume.Entry("App", "", "", "[link2]", null)), null, null, null).clean();

        var resume = ResumeService.restore(fromAi, details);

        assertEquals("a@b.com", resume.email());
        assertEquals(List.of("linkedin.com/in/a"), resume.links());
        assertEquals("github.com/a/app", resume.projects().getFirst().link());
    }
}
