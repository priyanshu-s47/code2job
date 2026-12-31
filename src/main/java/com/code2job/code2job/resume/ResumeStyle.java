package com.code2job.code2job.resume;

/** The three resume looks. All are one column with plain headings, which ATS software reads reliably. */
public enum ResumeStyle {
    modern("Liberation Sans", "Arial"),
    classic("Liberation Serif", "Times New Roman"),
    compact("Liberation Sans", "Arial");

    final String pdfFont;
    final String wordFont;

    ResumeStyle(String pdfFont, String wordFont) {
        this.pdfFont = pdfFont;
        this.wordFont = wordFont;
    }
}
