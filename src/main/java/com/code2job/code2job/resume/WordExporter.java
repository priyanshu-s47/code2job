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

    public byte[] export(Resume resume, List<Section.Custom> custom, Design design) {
        try (var doc = new XWPFDocument(); var out = new ByteArrayOutputStream()) {
            new Writer(doc, design).write(resume, custom);
            doc.getProperties().getCoreProperties().setTitle(resume.fullName() + " - Resume");
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Writer {

        private final XWPFDocument doc;
        private final Design design;
        private final String accent;
        private final double size;
        private final int margin;
        private final BigInteger bullets;

        Writer(XWPFDocument doc, Design design) {
            this.doc = doc;
            this.design = design;
            this.accent = design.accent().substring(1);
            this.size = Math.round(design.size() * 2) / 2.0;
            this.margin = (int) Math.round(design.margin() * 56.7);

            var section = doc.getDocument().getBody().addNewSectPr();
            var page = section.addNewPgSz();
            page.setW(BigInteger.valueOf(PAGE_WIDTH));
            page.setH(BigInteger.valueOf(PAGE_HEIGHT));
            var margins = section.addNewPgMar();
            Stream.<java.util.function.Consumer<Object>>of(margins::setTop, margins::setBottom, margins::setLeft, margins::setRight)
                    .forEach(set -> set.accept(BigInteger.valueOf(margin)));

            var styles = doc.createStyles();
            var fonts = styles.getDefaultRunStyle();
            styles.setDefaultFonts(fonts(design.font().wordName));
            styles.addStyle(heading("Title", "Title", 0));
            styles.addStyle(heading("Heading1", "heading 1", 1));
            this.bullets = bulletList();
        }

        void write(Resume r, List<Section.Custom> custom) {
            boolean centered = design.header() == Design.Header.center;

            var name = paragraph("Title", 0, 0);
            run(name, r.fullName(), true, Math.round(size * 2.3), accent);
            var lines = new ArrayList<>(List.of(name));

            if (!r.headline().isEmpty()) {
                var headline = paragraph(null, 0, 40);
                run(headline, r.headline(), false, size + 1.5, "333333");
                lines.add(headline);
            }
            var contact = PdfExporter.contact(r, design);
            if (!contact.isEmpty()) {
                var line = paragraph(null, 0, 60);
                for (int i = 0; i < contact.size(); i++) {
                    if (i > 0) {
                        run(line, "  |  ", false, size - 0.5, "999999");
                    }
                    var item = contact.get(i);
                    // Spaces that do not break keep "My blog" or a phone number on one line.
                    link(line, new PaperLink(item.icon(), item.text().replace(' ', '\u00A0'), item.href()), size - 0.5);
                }
                lines.add(line);
            }
            if (centered) {
                lines.forEach(p -> p.setAlignment(ParagraphAlignment.CENTER));
            }

            // A side column becomes normal sections here, because columns are hard to edit in Word.
            for (var section : Section.of(r, custom, design, design.order())) {
                section(section.title());
                if (!section.text().isEmpty()) {
                    run(paragraph(null, 0, 40), section.text(), false, size, null);
                }
                for (var group : section.skills()) {
                    var line = paragraph(null, 0, 20);
                    if (!group.name().isEmpty()) {
                        run(line, group.name() + ": ", true, size, null);
                    }
                    run(line, group.items(), false, size, null);
                }
                entries(section.entries());
                section.bullets().forEach(this::bullet);
            }
        }

        private void entries(List<Resume.Entry> entries) {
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
                if (!entry.place().isEmpty() || !entry.link().isEmpty()) {
                    var below = paragraph(null, 0, 20);
                    below.setKeepNext(!entry.bullets().isEmpty());
                    run(below, entry.place(), false, size, "444444");
                    if (!entry.link().isEmpty()) {
                        run(below, entry.place().isEmpty() ? "" : "   ", false, size, null);
                        link(below, PaperLink.of(entry.link(), design.links(), true), size);
                    }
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

        private void link(XWPFParagraph p, PaperLink link, double points) {
            if (link.href().isEmpty()) {
                run(p, link.text(), false, points, "444444");
                return;
            }
            var run = p.createHyperlinkRun(link.href());
            run.setText(link.text());
            run.setFontSize(points);
            run.setColor(link.href().startsWith("http") ? accent : "444444");
        }

        private XWPFParagraph paragraph(String styleId, int before, int after) {
            var p = doc.createParagraph();
            if (styleId != null) {
                p.setStyle(styleId);
            }
            p.setSpacingBefore((int) (before * design.spacing()));
            p.setSpacingAfter((int) (after * design.spacing()));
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
