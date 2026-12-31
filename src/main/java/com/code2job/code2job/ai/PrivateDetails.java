package com.code2job.code2job.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Takes contact details out of a text before it goes to the AI. Free AI services may
 * keep or learn from what they receive, so those details never leave our server.
 */
public record PrivateDetails(String text, String email, String phone, List<String> links) {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final Pattern LINK = Pattern.compile(
            "(?i)\\b(?:https?://|www\\.)[^\\s<>\"|,]+|\\b(?:linkedin|github)\\.com/[^\\s<>\"|,]+");
    private static final Pattern PHONE = Pattern.compile("(?<![\\w.])\\+?\\(?\\d[\\d ().-]{8,17}\\d(?!\\w)");
    private static final Pattern SECRET = Pattern.compile(
            "(?i)((?:password|passwd|pwd|secret|token|api[_.-]?key|access[_.-]?key)\\w*[\"']?\\s*[:=]\\s*)([\"'])[^\"'\\n]+\\2");

    public static PrivateDetails removeFrom(String source) {

        String email = "";
        var emails = EMAIL.matcher(source);
        if (emails.find()) {
            email = emails.group();
        }
        String text = emails.reset().replaceAll("[email]");

        // Links become [link1], [link2]... so the AI can still say which project one belongs to.
        List<String> links = new ArrayList<>();
        text = LINK.matcher(text).replaceAll(match -> {
            links.add(match.group().replaceAll("[.);]+$", ""));
            return "[link" + links.size() + "]";
        });

        String[] phone = {""};
        text = PHONE.matcher(text).replaceAll(match -> {
            long digits = match.group().chars().filter(Character::isDigit).count();
            if (digits < 10 || digits > 13) {
                return java.util.regex.Matcher.quoteReplacement(match.group());
            }
            if (phone[0].isEmpty()) {
                phone[0] = match.group().trim();
            }
            return "[phone]";
        });

        return new PrivateDetails(text, email, phone[0], links);
    }

    /** Hides hardcoded passwords and keys in pasted code. The variable name stays, so the problem is still visible. */
    public static String hideSecrets(String code) {
        return SECRET.matcher(code).replaceAll("$1$2***hidden***$2");
    }
}
