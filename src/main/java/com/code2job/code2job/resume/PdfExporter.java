package com.code2job.code2job.resume;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.svgsupport.BatikSVGDrawer;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;
import tools.jackson.databind.json.JsonMapper;

import java.awt.Font;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Component
public class PdfExporter {

    public record Pdf(byte[] file, int pages) {
    }

    /** How full the last page is, from 0 to 1. */
    private record Measured(int pages, double lastPageFill) {
    }

    private static final double PAGE_HEIGHT_MM = 297;

    /** A last page with less than this looks like a mistake, so we make the text fit instead. */
    private static final double TOO_EMPTY = 0.22;

    /** Spacing first, then text size, in small steps. */
    private static final double[][] TIGHTER = {{0.9, 1}, {0.8, 0.98}, {0.72, 0.96}, {0.65, 0.93}};
    private static final double[][] WIDER = {{1.12, 1}, {1.25, 1.02}, {1.4, 1.04}};

    private static final Pattern SCALED = Pattern.compile("calc\\(([\\d.]+)pt \\* var\\(--gap\\)\\)");

    private final ITemplateEngine templates;
    private final String css;
    private final Map<String, String> icons;
    private final Map<PaperFont, Font> coverage = new EnumMap<>(PaperFont.class);

    public PdfExporter(ITemplateEngine templates, JsonMapper json) throws Exception {
        this.templates = templates;
        // The @font-face rules are for browsers. Here the fonts are added with useFont.
        this.css = read("static/css/paper.css").replaceFirst("(?s)^.*?/\\* end of fonts \\*/", "");
        this.icons = json.readValue(read("static/content/icons.json"), json.getTypeFactory().constructMapType(Map.class, String.class, String.class));
        for (PaperFont font : PaperFont.values()) {
            try (InputStream file = stream(font.regular)) {
                coverage.put(font, Font.createFont(Font.TRUETYPE_FONT, file));
            }
        }
    }

    /**
     * Makes the PDF, then looks at the last page. If only a few lines landed there, the text is tightened
     * a little until they fit, or opened up so the last page looks meant.
     */
    public Pdf export(Resume resume, List<Section.Custom> custom, Design design) {

        requireSupportedText(resume + " " + custom + " " + design.titles(), design.font());

        byte[] first = render(resume, custom, design);
        Measured size = measure(first, design);
        if (size.pages() == 1 || size.lastPageFill() >= TOO_EMPTY) {
            return new Pdf(first, size.pages());
        }
        for (double[] step : TIGHTER) {
            byte[] file = render(resume, custom, design.tighter(step[0], step[1]));
            if (measure(file, design).pages() < size.pages()) {
                return new Pdf(file, size.pages() - 1);
            }
        }
        for (double[] step : WIDER) {
            byte[] file = render(resume, custom, design.tighter(step[0], step[1]));
            Measured wider = measure(file, design);
            if (wider.pages() == size.pages() && wider.lastPageFill() >= TOO_EMPTY) {
                return new Pdf(file, size.pages());
            }
        }
        return new Pdf(first, size.pages());
    }

    private byte[] render(Resume resume, List<Section.Custom> custom, Design design) {

        Function<String, PaperLink> projectLink = raw -> PaperLink.of(raw, design.links(), true);
        var main = design.order().stream().filter(id -> !design.side().contains(id)).toList();

        var model = Map.<String, Object>of(
                "r", resume, "d", design, "css", css(design), "icons", icons, "linkMaker", projectLink,
                "contact", contact(resume, design),
                "main", Section.of(resume, custom, design, main),
                "side", Section.of(resume, custom, design, design.side().stream().filter(design.order()::contains).toList()),
                "iconSize", Math.round(design.size() * 1.25),
                "headColor", design.header() == Design.Header.band ? "#ffffff" : design.accent());

        String html = templates.process("export/resume", new Context(Locale.ENGLISH, model))
                // Not every font has a rupee sign.
                .replaceAll("₹\\s?", "Rs. ");

        var out = new ByteArrayOutputStream();
        var builder = new PdfRendererBuilder();
        for (PaperFont font : design.font() == PaperFont.sans ? List.of(PaperFont.sans) : List.of(design.font(), PaperFont.sans)) {
            builder.useFont(() -> stream(font.regular), font.family, 400, FontStyle.NORMAL, true);
            builder.useFont(() -> stream(font.bold), font.family, 700, FontStyle.NORMAL, true);
        }
        builder.useSVGDrawer(new BatikSVGDrawer());
        builder.withHtmlContent(html, null);
        builder.toStream(out);
        try {
            builder.run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    static List<PaperLink> contact(Resume r, Design design) {
        return Stream.concat(
                Stream.of(new PaperLink("mail", r.email(), "mailto:" + r.email()),
                        new PaperLink("phone", r.phone(), "tel:" + r.phone().replaceAll("[^+\\d]", "")),
                        new PaperLink("pin", r.location(), "")).filter(l -> !l.text().isEmpty()),
                r.links().stream().map(raw -> PaperLink.of(raw, design.links(), false))).toList();
    }

    /** Fills in the values that a browser would take from var(--...) and calc(). */
    private String css(Design d) {
        String sized = SCALED.matcher(css).replaceAll(m ->
                String.format(Locale.ROOT, "%.2fpt", Double.parseDouble(m.group(1)) * d.spacing()));
        return sized
                .replace("var(--font)", "'" + d.font().family + "', 'Liberation Sans'")
                .replace("var(--size)", String.format(Locale.ROOT, "%.2fpt", d.size()))
                .replace("var(--line)", String.format(Locale.ROOT, "%.3f", 1.2 + 0.2 * d.spacing()))
                .replace("var(--accent)", d.accent())
                .replace("var(--tint)", tint(d.accent()));
    }

    /** The accent colour, mostly white. */
    static String tint(String accent) {
        int rgb = Integer.parseInt(accent.substring(1), 16);
        int[] parts = {rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255};
        for (int i = 0; i < 3; i++) {
            parts[i] = (int) Math.round(255 - (255 - parts[i]) * 0.1);
        }
        return "#%02x%02x%02x".formatted(parts[0], parts[1], parts[2]);
    }

    private static Measured measure(byte[] file, Design design) {
        try (var pdf = Loader.loadPDF(file)) {
            double[] lowest = {0};
            var reader = new PDFTextStripper() {
                @Override
                protected void processTextPosition(TextPosition text) {
                    lowest[0] = Math.max(lowest[0], text.getYDirAdj());
                }
            };
            reader.setStartPage(pdf.getNumberOfPages());
            reader.getText(pdf);
            double margin = design.margin() / PAGE_HEIGHT_MM;
            double bottom = lowest[0] / pdf.getPage(0).getMediaBox().getHeight();
            return new Measured(pdf.getNumberOfPages(), (bottom - margin) / (1 - 2 * margin));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** PDFs hold Latin letters only. Say so clearly instead of printing boxes for other scripts. */
    private void requireSupportedText(String source, PaperFont font) {
        String text = source.replaceAll("[\\s₹\\p{Cf}]", " ");
        text.codePoints().filter(c -> !coverage.get(font).canDisplay(c) && !coverage.get(PaperFont.sans).canDisplay(c)).findFirst()
                .ifPresent(bad -> {
                    throw new IllegalArgumentException("The PDF is in English only and cannot show \"" + Character.toString(bad)
                            + "\". Write that part in English, or download the Word file.");
                });
    }

    private static InputStream stream(String path) {
        return PdfExporter.class.getResourceAsStream(path);
    }

    private static String read(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
