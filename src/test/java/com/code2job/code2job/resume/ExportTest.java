package com.code2job.code2job.resume;

import com.code2job.code2job.ai.PrivateDetails;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ExportTest {

    @Autowired
    PdfExporter pdf;
    @Autowired
    WordExporter word;

    static final List<String> ORDER = List.of("summary", "skills", "experience", "projects", "education", "extras", "own1");

    static Design design(Design.Layout layout, Design.Header header, PaperFont font) {
        return new Design(layout, header, Design.Heading.line, Design.Skills.rows, Design.Links.address, font, "#1f4e8c",
                10, 1, 16, ORDER, List.of(), Map.of("summary", "About me"));
    }

    static final Design PLAIN = design(Design.Layout.single, Design.Header.left, PaperFont.lato);

    static Resume sample(String name) {
        return new Resume(name, "R&D <Engineer>", "a@example.com", "+91 98765 43210", null, List.of("github.com/a"),
                "Builds tools & fixes bugs.",
                List.of(new Resume.Entry("Intern", "Acme", "Jan 2024 - Present", null, List.of("Cut build time from 9 to 4 minutes", " "))),
                List.of(new Resume.Entry("", "", "", "", null)), null,
                List.of(new Resume.SkillGroup("Languages", "C++, Java")), List.of("Won ₹5,000 at a hackathon")).clean();
    }

    @ParameterizedTest
    @EnumSource(PaperFont.class)
    void pdfHasRealTextInReadingOrder(PaperFont font) {
        var header = Design.Header.values()[font.ordinal()];
        String text = FileText.read("a.pdf", pdf.export(sample("José Álvarez"), List.of(new Section.Custom("own1", "Volunteering", List.of("Teaches maths"))),
                design(Design.Layout.single, header, font)).file());

        assertTrue(text.contains("José Álvarez"), text);
        assertTrue(text.contains("R&D <Engineer>"), text);
        assertTrue(text.contains("Won Rs. 5,000"), text);
        // The order in the file is the order an ATS reads.
        int at = -1;
        for (String part : List.of("José", "R&D", "a@example.com", "github.com/a", "About me", "Skills", "Experience", "Intern", "Jan 2024", "Acme", "Cut build", "Additional", "Volunteering", "Teaches maths")) {
            int next = text.indexOf(part);
            assertTrue(next > at, part + " is out of order in:\n" + text);
            at = next;
        }
        assertTrue(!text.contains("Projects") && !text.contains("Education"), "empty sections must not be printed");
    }

    @ParameterizedTest
    @EnumSource(Design.Header.class)
    void wordFileOpensWithHeadingsAndBullets(Design.Header header) throws Exception {
        byte[] file = word.export(sample("प्रिया शर्मा"), List.of(), design(Design.Layout.single, header, PaperFont.sans));

        try (var doc = new XWPFDocument(new ByteArrayInputStream(file))) {
            var headings = doc.getParagraphs().stream().filter(p -> "Heading1".equals(p.getStyle())).map(p -> p.getText()).toList();
            var bullets = doc.getParagraphs().stream().filter(p -> p.getNumID() != null).map(p -> p.getText()).toList();
            assertEquals(List.of("About me", "Skills", "Experience", "Additional Information"), headings);
            assertTrue(doc.getHyperlinks().length > 0);
            assertEquals(List.of("Cut build time from 9 to 4 minutes", "Won ₹5,000 at a hackathon"), bullets);
        }
        assertTrue(FileText.read("a.docx", file).contains("प्रिया शर्मा"));
    }

    /** The complaint this prevents: a second page that holds one lonely line. */
    @ParameterizedTest
    @ValueSource(ints = {36, 38, 39, 40, 41, 42, 43, 44, 46, 50})
    void aFewLinesNeverSitAloneOnTheLastPage(int points) throws Exception {
        var entries = IntStream.range(0, points / 4).mapToObj(i -> new Resume.Entry("Job " + i, "Company", "2024", "", List.of("First thing I did", "Second thing I did"))).toList();
        var base = sample("Asha");
        var resume = new Resume(base.fullName(), base.headline(), base.email(), base.phone(), "", base.links(), base.summary(), entries, List.of(), List.of(), base.skills(),
                IntStream.range(0, points % 4 + 2).mapToObj(i -> "Extra point " + i).toList());

        var made = pdf.export(resume, List.of(), PLAIN);

        try (var file = org.apache.pdfbox.Loader.loadPDF(made.file())) {
            assertEquals(made.pages(), file.getNumberOfPages());
            var reader = new org.apache.pdfbox.text.PDFTextStripper();
            reader.setStartPage(made.pages());
            long lines = reader.getText(file).lines().filter(l -> !l.isBlank()).count();
            assertTrue(made.pages() == 1 || lines >= 6, points + " points left " + lines + " lines on page " + made.pages());
        }
    }

    @Test
    void sideColumnIsReadAfterTheMainColumn() {
        var d = PLAIN;
        var two = new Design(Design.Layout.sidebar, d.header(), d.heading(), Design.Skills.tags, Design.Links.name, d.font(), d.accent(), 10, 1, 16, ORDER, List.of("skills"), Map.of());
        String text = FileText.read("a.pdf", pdf.export(sample("Asha"), List.of(), two).file());
        assertTrue(text.indexOf("Cut build") < text.indexOf("Skills"), text);
        assertTrue(text.contains("GitHub"), text);
    }

    @Test
    void linksGetANameAnIconAndASafeAddress() {
        assertEquals(new PaperLink("linkedin", "linkedin.com/in/a", "https://www.linkedin.com/in/a/"), PaperLink.of("https://www.linkedin.com/in/a/", Design.Links.address, false));
        assertEquals(new PaperLink("github", "View the code", "https://github.com/a/b"), PaperLink.of("github.com/a/b", Design.Links.name, true));
        assertEquals(new PaperLink("link", "My blog", "https://example.com/x"), PaperLink.of("My blog: example.com/x", Design.Links.address, false));
        assertEquals("", PaperLink.of("javascript:alert(1)", Design.Links.name, false).href());
    }

    /** The PDF maker once put every icon on a line of its own, which pushed the link below it. */
    @Test
    void iconsStayOnTheLineOfTheirText() {
        var resume = new Resume("Asha", "", "a@b.com", "98765", "", null, "", null,
                List.of(new Resume.Entry("App", "Spring Boot", "", "github.com/a/app", null)), null, null, null).clean();
        String text = FileText.read("a.pdf", pdf.export(resume, List.of(), PLAIN).file());
        assertTrue(text.lines().anyMatch(line -> line.contains("Spring Boot") && line.contains("github.com/a/app")), text);
        assertTrue(text.lines().anyMatch(line -> line.contains("a@b.com") && line.contains("98765")), text);
    }

    @Test
    void pdfExplainsLettersItCannotShow() {
        var problem = assertThrows(IllegalArgumentException.class, () -> pdf.export(sample("प्रिया"), List.of(), PLAIN));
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
