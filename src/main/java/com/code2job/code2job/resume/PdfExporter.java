package com.code2job.code2job.resume;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.awt.Font;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;

@Component
public class PdfExporter {

    private final ITemplateEngine templates;
    private final Font coverage;

    public PdfExporter(ITemplateEngine templates) throws Exception {
        this.templates = templates;
        try (InputStream font = font("Sans", "Regular")) {
            this.coverage = Font.createFont(Font.TRUETYPE_FONT, font);
        }
    }

    public byte[] export(Resume resume, ResumeStyle style, String accent) {

        String html = templates.process("export/resume",
                new Context(Locale.ENGLISH, Map.of("r", resume, "style", style.name(), "font", style.pdfFont, "accent", accent)))
                // The font has no rupee sign.
                .replaceAll("₹\\s?", "Rs. ");

        requireSupportedText(resume);

        var out = new ByteArrayOutputStream();
        var builder = new PdfRendererBuilder();
        String family = style == ResumeStyle.classic ? "Serif" : "Sans";
        builder.useFont(() -> font(family, "Regular"), style.pdfFont, 400, FontStyle.NORMAL, true);
        builder.useFont(() -> font(family, "Bold"), style.pdfFont, 700, FontStyle.NORMAL, true);
        builder.withHtmlContent(html, null);
        builder.toStream(out);
        try {
            builder.run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** PDFs are English only. Say so clearly instead of printing boxes for other scripts. */
    private void requireSupportedText(Resume resume) {
        String text = resume.toString().replaceAll("[\\s₹]", " ");
        int bad = coverage.canDisplayUpTo(text);
        if (bad >= 0) {
            throw new IllegalArgumentException("The PDF is in English only and cannot show \"" + Character.toString(text.codePointAt(bad))
                    + "\". Write that part in English, or download the Word file.");
        }
    }

    private static InputStream font(String family, String weight) {
        return PdfExporter.class.getResourceAsStream("/liberation/Liberation" + family + "-" + weight + ".ttf");
    }
}
