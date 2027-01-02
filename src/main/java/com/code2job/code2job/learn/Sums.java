package com.code2job.code2job.learn;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "17% of 2450 kitna hota hai" and "12 + 5 x 3". A computer never gets these wrong, an AI sometimes does.
 * Numbers need no translation, so this works in every language. Anything that is more than a sum is left to the others.
 */
final class Sums {

    private static final String NUMBER = "(\\d+(?:\\.\\d+)?)";
    private static final String PERCENT = "\\s*(?:%|percent|per cent|pratishat|प्रतिशत|टक्के|শতাংশ|శాతం|சதவீதம்|ટકા|por ciento)\\s*";
    private static final Pattern PART_OF = Pattern.compile(NUMBER + PERCENT + "(?:of|ka|का|de|ভাগ)?\\s*" + NUMBER);
    private static final Pattern OF_PART = Pattern.compile(NUMBER + "\\s*(?:ka|का|का कितना|चे|এর|లో|இல்|ના|નો)\\s*" + NUMBER + PERCENT);
    private static final Pattern SUM = Pattern.compile("[-(]*\\d[\\d\\s.+\\-*/^()]*[+\\-*/^][\\d\\s.+\\-*/^()]*[\\d)]");

    /** Words that only ask for the result. With any other word it is a story, a date or a name, not a sum. */
    private static final Pattern ASKING = Pattern.compile("(?iu)[?？=।.,!:\\s]|\\b(what|whats|what's|is|the|answer|to|of|calculate|solve|how much|equals|find|value|"
            + "kitna|kitne|kitni|hota|hote|hoga|hai|hain|kya|batao|bata|nikalo|karo|solve|cuánto|cuanto|es|son|calcula)\\b"
            + "|कितना|कितने|कितनी|होता|होते|होगा|है|हैं|क्या|बताओ|निकालो|किती|आहे|होतात|কত|হয়|ఎంత|எவ்வளவு|என்ன|કેટલા|કેટલું|થાય|છે");
    private static final Pattern AMOUNT = Pattern.compile("(?iu)=|calculate|solve|how much|equals|kitn|cu[aá]nto|calcula|कितन|किती|কত|ఎంత|எவ்வளவு|કેટલ");

    private final String text;
    private int at;

    private Sums(String text) {
        this.text = text;
    }

    /** The sum with its result, or nothing when the question is not a sum. */
    static Optional<String> solve(String question) {
        if (question.length() > 120) {
            return Optional.empty();
        }
        String q = plain(question);
        for (Pattern percent : new Pattern[]{PART_OF, OF_PART}) {
            Matcher m = percent.matcher(q);
            if (m.find() && onlyAsks(q, m)) {
                String part = m.group(percent == PART_OF ? 1 : 2), whole = m.group(percent == PART_OF ? 2 : 1);
                return result(whole + " * " + part + " / 100");
            }
        }
        Matcher m = SUM.matcher(q);
        if (!m.find() || !onlyAsks(q, m)) {
            return Optional.empty();
        }
        // "What is 24/7?" and "9-11" are not sums. "24/7 kitna hota hai" is.
        boolean name = m.group().matches("\\d+([-/]\\d+)+");
        return name && !AMOUNT.matcher(q).find() ? Optional.empty() : result(m.group());
    }

    private static boolean onlyAsks(String q, Matcher sum) {
        return ASKING.matcher(q.substring(0, sum.start()) + " " + q.substring(sum.end())).replaceAll("").isBlank();
    }

    /** ५ and ௫ become 5, × becomes *, and 1,00,000 becomes 100000. */
    private static String plain(String question) {
        var out = new StringBuilder();
        question.toLowerCase().codePoints().forEach(c -> out.appendCodePoint(Character.isDigit(c) ? '0' + Character.digit(c, 10) : c));
        return out.toString().replaceAll("(?<=\\d),(?=\\d)", "").replace('×', '*').replace('÷', '/').replace('−', '-').replace("**", "^")
                .replaceAll("(?<=[\\d)])\\s*x\\s*(?=[\\d(])", " * ");
    }

    private static Optional<String> result(String sum) {
        try {
            var reader = new Sums(sum.replaceAll("\\s+", ""));
            BigDecimal value = reader.add();
            if (reader.at < reader.text.length() || value.abs().compareTo(new BigDecimal("1e24")) > 0) {
                return Optional.empty();
            }
            BigDecimal shown = value.setScale(6, RoundingMode.HALF_UP);
            String nice = shown.signum() == 0 ? "0" : shown.stripTrailingZeros().toPlainString();
            String written = reader.text.replaceAll("(?<=[\\d)])([+\\-*/^])", " $1 ").replace("*", "×").replace("/", "÷").replace(" ^ ", "^");
            return shown.signum() == 0 && value.signum() != 0 ? Optional.empty() : Optional.of(written + (shown.compareTo(value) == 0 ? " = " : " ≈ ") + nice);
        } catch (ArithmeticException | IllegalArgumentException notASum) {
            return Optional.empty();
        }
    }

    /* Each step handles the signs that bind weaker than the next one: + and -, then * and /, then ^. */

    private BigDecimal add() {
        BigDecimal value = multiply();
        while (next("+-")) {
            value = text.charAt(at++) == '+' ? value.add(multiply()) : value.subtract(multiply());
        }
        return value;
    }

    private BigDecimal multiply() {
        BigDecimal value = sign();
        while (next("*/")) {
            value = text.charAt(at++) == '*' ? value.multiply(sign(), MathContext.DECIMAL128) : value.divide(sign(), MathContext.DECIMAL128);
        }
        return value;
    }

    private BigDecimal sign() {
        if (next("-")) {
            at++;
            return sign().negate();
        }
        BigDecimal value = number();
        if (next("^")) {
            at++;
            int power = sign().intValueExact();
            if (power < 0 || power > 200) {
                throw new ArithmeticException("too big");
            }
            return value.pow(power, MathContext.DECIMAL128);
        }
        return value;
    }

    private BigDecimal number() {
        if (next("(")) {
            at++;
            BigDecimal inside = add();
            if (!next(")")) {
                throw new IllegalArgumentException("open bracket");
            }
            at++;
            return inside;
        }
        int from = at;
        while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '.')) {
            at++;
        }
        return new BigDecimal(text.substring(from, at));
    }

    private boolean next(String signs) {
        return at < text.length() && signs.indexOf(text.charAt(at)) >= 0;
    }
}
