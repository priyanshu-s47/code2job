package com.code2job.code2job.resume;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * How a resume looks. A template is only a saved Design, so "make your own template"
 * and "pick one of ours" are the same thing. The presets are in static/js/resume-designs.js.
 */
public record Design(
        @NotNull Layout layout,
        @NotNull Header header,
        @NotNull Heading heading,
        @NotNull Skills skills,
        @NotNull Links links,
        @NotNull PaperFont font,
        @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Choose a colour from the list.") String accent,
        @DecimalMin(value = "8", message = "The text is too small.") @DecimalMax(value = "13", message = "The text is too big.") double size,
        @DecimalMin(value = "0.5", message = "The spacing is too tight.") @DecimalMax(value = "1.8", message = "The spacing is too wide.") double spacing,
        @Min(value = 8, message = "The margin is too small.") @Max(value = 30, message = "The margin is too wide.") int margin,
        @NotNull @Size(max = 20, message = "Too many sections.") List<@Size(max = 40) String> order,
        @Size(max = 20, message = "Too many sections.") List<@Size(max = 40) String> side,
        @Size(max = 20, message = "Too many section titles.") Map<@Size(max = 40) String, @Size(max = 80, message = "A section title is too long.") String> titles
) {

    public enum Layout { single, sidebar }

    public enum Header { left, center, split, band }

    public enum Heading { line, plain, bar, box }

    public enum Skills { rows, tags }

    public enum Links { address, name }

    public Design {
        side = side == null || layout != Layout.sidebar ? List.of() : side;
        titles = titles == null ? Map.of() : titles;
    }

    Design tighter(double spacingBy, double sizeBy) {
        return new Design(layout, header, heading, skills, links, font, accent,
                Math.max(Math.min(size, 9), size * sizeBy), Math.max(0.5, spacing * spacingBy), margin, order, side, titles);
    }
}
