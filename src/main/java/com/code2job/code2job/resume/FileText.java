package com.code2job.code2job.resume;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Reads the text of an uploaded resume. Files are read in memory and never stored. */
final class FileText {

    private static final int MAX_PAGES = 15;

    private FileText() {
    }

    static String read(String fileName, byte[] content) {

        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String text;
        try {
            if (name.endsWith(".pdf")) {
                try (var pdf = Loader.loadPDF(content)) {
                    var stripper = new PDFTextStripper();
                    stripper.setEndPage(MAX_PAGES);
                    text = stripper.getText(pdf);
                }
            } else if (name.endsWith(".docx")) {
                try (var doc = new XWPFDocument(new ByteArrayInputStream(content)); var words = new XWPFWordExtractor(doc)) {
                    text = words.getText();
                }
            } else if (name.endsWith(".txt")) {
                text = new String(content, StandardCharsets.UTF_8);
            } else {
                throw new IllegalArgumentException("Upload a PDF, Word (.docx) or .txt file.");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("That file could not be opened. It may be damaged or password-protected. Paste the text instead.");
        }
        if (text.isBlank()) {
            throw new IllegalArgumentException("No text found in that file. It is probably a scanned image, which job sites cannot read either. Paste the text instead.");
        }
        return text.strip();
    }
}
