package com.code2job.code2job.resume;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabJc;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Makes a normal Word file: real headings and real bullet lists, no text boxes or tables, so it is easy to edit. */
@Component
public class WordExporter {

    private static final int PAGE_WIDTH = 11906;
    private static final int PAGE_HEIGHT = 16838;

    public byte[] export(Resume resume, ResumeStyle style, String accent) {
        try (var doc = new XWPFDocument(); var out = new ByteArrayOutputStream()) {
            new Writer(doc, style, accent.substring(1)).write(resume);
            doc.getProperties().getCoreProperties().setTitle(resume.fullName() + " - Resume");
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Writer {

        private final XWPFDocument doc;
        private final ResumeStyle style;
        private final String accent;
        private final double size;
        private final int margin;
        private final BigInteger bullets;

        Writer(XWPFDocument doc, ResumeStyle style, String accent) {
            this.doc = doc;
            this.style = style;
            this.accent = accent;
            this.size = style == ResumeStyle.compact ? 9.5 : 10.5;
            this.margin = style == ResumeStyle.compact ? 800 : 1000;

            var section = doc.getDocument().getBody().addNewSectPr();
            var page = section.addNewPgSz();
            page.setW(BigInteger.valueOf(PAGE_WIDTH));
            page.setH(BigInteger.valueOf(PAGE_HEIGHT));
            var margins = section.addNewPgMar();
            Stream.<java.util.function.Consumer<Object>>of(margins::setTop, margins::setBottom, margins::setLeft, margins::setRight)
                    .forEach(set -> set.accept(BigInteger.valueOf(margin)));

            var styles = doc.createStyles();
            var fonts = styles.getDefaultRunStyle();
            styles.setDefaultFonts(fonts(style.wordFont));
            styles.addStyle(heading("Title", "Title", 0));
            styles.addStyle(heading("Heading1", "heading 1", 1));
            this.bullets = bulletList();
        }

        void write(Resume r) {
            boolean centered = style == ResumeStyle.classic;

            var name = paragraph("Title", 0, 0);
            run(name, r.fullName(), true, style == ResumeStyle.compact ? 19 : 23, centered ? "000000" : accent);
            var lines = new ArrayList<>(List.of(name));

            if (!r.headline().isEmpty()) {
                var headline = paragraph(null, 0, 40);
                run(headline, r.headline(), false, size + 1.5, "333333");
                lines.add(headline);
            }
            String contact = String.join("  |  ", Stream.concat(Stream.of(r.email(), r.phone(), r.location()), r.links().stream())
                    .filter(s -> !s.isEmpty()).toList());
            if (!contact.isEmpty()) {
                var line = paragraph(null, 0, 60);
                run(line, contact, false, size - 0.5, "444444");
                lines.add(line);
            }
            if (centered) {
                lines.forEach(p -> p.setAlignment(ParagraphAlignment.CENTER));
            }

            if (!r.summary().isEmpty()) {
                section("Summary");
                run(paragraph(null, 0, 40), r.summary(), false, size, null);
            }
            if (!r.skills().isEmpty()) {
                section("Skills");
                for (var group : r.skills()) {
                    var line = paragraph(null, 0, 20);
                    if (!group.name().isEmpty()) {
                        run(line, group.name() + ": ", true, size, null);
                    }
                    run(line, group.items(), false, size, null);
                }
            }
            entries("Experience", r.experience());
            entries("Projects", r.projects());
            entries("Education", r.education());
            if (!r.extras().isEmpty()) {
                section("Additional Information");
                r.extras().forEach(this::bullet);
            }
        }

        private void entries(String title, List<Resume.Entry> entries) {
            if (entries.isEmpty()) {
                return;
            }
            section(title);
            for (var entry : entries) {
                var line = paragraph(null, 60, 0);
                line.setKeepNext(true);
                var tab = line.getCTP().getPPr().addNewTabs().addNewTab();
                tab.setVal(STTabJc.RIGHT);
                tab.setPos(BigInteger.valueOf(PAGE_WIDTH - 2L * margin));
                run(line, entry.title(), true, size + 0.5, null);
                if (!entry.dates().isEmpty()) {
                    line.createRun().addTab();
                    run(line, entry.dates(), false, size - 0.5, "555555");
                }
                String place = String.join("  |  ", Stream.of(entry.place(), entry.link()).filter(s -> !s.isEmpty()).toList());
                if (!place.isEmpty()) {
                    run(paragraph(null, 0, 20), place, false, size, "444444");
                }
                entry.bullets().forEach(this::bullet);
            }
        }

        private void section(String title) {
            var p = paragraph("Heading1", 180, 60);
            p.setKeepNext(true);
            run(p, title, true, size + 1.5, accent);
            var line = p.getCTP().getPPr().addNewPBdr().addNewBottom();
            line.setVal(STBorder.SINGLE);
            line.setSz(BigInteger.valueOf(6));
            line.setSpace(BigInteger.ONE);
            line.setColor(accent);
        }

        private void bullet(String text) {
            var p = paragraph(null, 0, 20);
            p.setNumID(bullets);
            run(p, text, false, size, null);
        }

        private XWPFParagraph paragraph(String styleId, int before, int after) {
            var p = doc.createParagraph();
            if (styleId != null) {
                p.setStyle(styleId);
            }
            p.setSpacingBefore(before);
            p.setSpacingAfter(after);
            return p;
        }

        private void run(XWPFParagraph p, String text, boolean bold, double points, String color) {
            XWPFRun run = p.createRun();
            run.setText(text);
            run.setBold(bold);
            run.setFontSize(points);
            if (color != null) {
                run.setColor(color);
            }
        }

        private static org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts fonts(String name) {
            var fonts = org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts.Factory.newInstance();
            fonts.setAscii(name);
            fonts.setHAnsi(name);
            return fonts;
        }

        private static XWPFStyle heading(String id, String name, int level) {
            var ct = CTStyle.Factory.newInstance();
            ct.setStyleId(id);
            ct.setType(STStyleType.PARAGRAPH);
            ct.addNewName().setVal(name);
            ct.addNewQFormat();
            if (level > 0) {
                ct.addNewPPr().addNewOutlineLvl().setVal(BigInteger.valueOf(level - 1L));
            }
            return new XWPFStyle(ct);
        }

        private BigInteger bulletList() {
            var ct = CTAbstractNum.Factory.newInstance();
            ct.setAbstractNumId(BigInteger.ZERO);
            var level = ct.addNewLvl();
            level.setIlvl(BigInteger.ZERO);
            level.addNewStart().setVal(BigInteger.ONE);
            level.addNewNumFmt().setVal(STNumberFormat.BULLET);
            level.addNewLvlText().setVal("•");
            var indent = level.addNewPPr().addNewInd();
            indent.setLeft(BigInteger.valueOf(300));
            indent.setHanging(BigInteger.valueOf(200));
            var numbering = doc.createNumbering();
            return numbering.addNum(numbering.addAbstractNum(new XWPFAbstractNum(ct)));
        }
    }
}
