package com.code2job.code2job.resume;

import java.util.regex.Pattern;

/** A link as it is printed: which icon, which words, and where a click goes. resume-paper.js does the same in the browser. */
public record PaperLink(String icon, String text, String href) {

    private static final Pattern LINK = Pattern.compile("^(.*?)[\\s:|-]*((?:https?://)?(?:[\\w-]+\\.)+[a-zA-Z]{2,}(?:[/?#]\\S*)?)$");

    static PaperLink of(String raw, Design.Links style, boolean project) {

        var match = LINK.matcher(raw.strip());
        if (!match.matches()) {
            return new PaperLink("link", raw, "");
        }
        String address = match.group(2);
        String href = address.startsWith("http") ? address : "https://" + address;
        String shortAddress = address.replaceFirst("^https?://", "").replaceFirst("^www\\.", "").replaceFirst("/+$", "");
        String host = shortAddress.replaceFirst("[/?#].*$", "").toLowerCase();
        String icon = host.endsWith("linkedin.com") ? "linkedin" : host.endsWith("github.com") ? "github" : "link";

        String text = match.group(1).strip();
        if (text.isEmpty()) {
            text = style == Design.Links.address ? shortAddress
                    : icon.equals("linkedin") ? "LinkedIn"
                    : icon.equals("github") ? (project ? "View the code" : "GitHub")
                    : project ? "Open the project" : host;
        }
        return new PaperLink(icon, text, href);
    }
}
