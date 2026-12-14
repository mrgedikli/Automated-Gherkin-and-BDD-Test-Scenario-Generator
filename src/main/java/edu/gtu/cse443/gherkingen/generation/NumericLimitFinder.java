package edu.gtu.cse443.gherkingen.generation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the numeric limit of a clause (FR-29). A number is a limit only next to a comparison
 * ("more than 5"), in a range ("between 8 and 64") or before a unit ("three times"), so that
 * names such as "page 2" are left alone. Text in quotes is never read.
 */
final class NumericLimitFinder {
    /** How the condition compares a value with the limit; the argument is value compared to limit. */
    enum Relation {
        MORE(c -> c > 0), LESS(c -> c < 0), AT_LEAST(c -> c >= 0), AT_MOST(c -> c <= 0), EXACTLY(c -> c == 0),
        BETWEEN(c -> false);

        private final IntPredicate test;

        Relation(IntPredicate test) {
            this.test = test;
        }
    }

    /**
     * The text from start to end is what a concrete value replaces; lead is kept in front of it. The text
     * from dropStart to dropEnd ("or fewer") goes away. Signed limits may have values below zero.
     */
    record NumericLimit(int start, int end, String lead, int dropStart, int dropEnd, BigDecimal low,
                        BigDecimal high, Relation relation, String column, boolean signed) {
        /** The condition with the limit replaced by the given value or placeholder. */
        String replaced(String text, String value) {
            return text.substring(0, start) + lead + value + text.substring(end, dropStart)
                    + text.substring(dropEnd);
        }

        boolean holds(BigDecimal value) {
            return relation == Relation.BETWEEN
                    ? value.compareTo(low) >= 0 && value.compareTo(high) <= 0
                    : relation.test.test(value.compareTo(low));
        }

        /** The values just below, at and just above each limit; counts are never negative. */
        List<BigDecimal> values() {
            List<BigDecimal> values = new ArrayList<>();
            for (BigDecimal limit : relation == Relation.BETWEEN ? List.of(low, high) : List.of(low)) {
                BigDecimal step = BigDecimal.ONE.movePointLeft(Math.max(0, limit.scale()));
                for (BigDecimal value : List.of(limit.subtract(step), limit, limit.add(step))) {
                    if ((signed || value.signum() >= 0)
                            && values.stream().noneMatch(v -> v.compareTo(value) == 0)) {
                        values.add(value);
                    }
                }
            }
            values.sort(null);
            return values;
        }
    }

    private static final List<String> WORDS = List.of("zero", "one", "two", "three", "four", "five", "six",
            "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
            "seventeen", "eighteen", "nineteen", "twenty");
    private static final List<String> TENS = List.of("thirty", "forty", "fifty", "sixty", "seventy", "eighty",
            "ninety", "hundred", "thousand");
    private static final List<Integer> TEN_VALUES = List.of(30, 40, 50, 60, 70, 80, 90, 100, 1000);

    private static final String WORD = "(?:" + String.join("|", WORDS) + "|" + String.join("|", TENS) + ")";
    // "twenty five", "twenty-five", "one hundred and five"
    private static final String SPELLED = WORD
            + "(?:(?:[\\s-]+|(?<=hundred|thousand)\\s+and\\s+)" + WORD + ")*";
    private static final String NUMBER = "((?:(?:-|−|minus\\s+|negative\\s+))?"
            + "(?:\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?|" + SPELLED + "))(?![\\w-]|\\.\\d)";
    private static final String COUNTABLE = "times?|attempts?|items?|users?|requests?|entries|entry|records?|"
            + "files?|results?|characters?|digits?|words?|failures?|errors?|messages?|products?";
    private static final String MEASURE = "milliseconds?|seconds?|minutes?|hours?|days?|weeks?|months?|years?|"
            + "bytes?|kb|mb|gb|percent|%|degrees?|celsius|fahrenheit|°[cf]?";
    private static final String ADJECTIVE = "(?:\\s+(?:failed|consecutive|invalid|wrong|unsuccessful|successive|"
            + "different|new|unread|selected))?(?:\\s+|(?=[%°]))";
    private static final String UNIT = "(?=" + ADJECTIVE + "(" + COUNTABLE + "|" + MEASURE + ")(?!\\w))";
    /** Quantities that can fall below zero. */
    private static final Pattern BELOW_ZERO = Pattern.compile(
            "(?i)\\b(?:temperatures?|degrees?|celsius|fahrenheit|balance|altitude|elevation|offset)\\b|°");

    private static final Pattern BETWEEN = Pattern.compile(
            "(?i)\\bbetween\\s+" + NUMBER + "\\s+and\\s+" + NUMBER);
    // Group 1 is a verb that becomes "is", group 2 the comparison, group 3 the number.
    private static final Pattern COMPARED = Pattern.compile("(?i)(?<![\\w-])(?:"
            + "(exceeds?|reaches|reach|(?:drops?|falls?|rises?|goes)(?=\\s))\\s*(?:the\\s+limit\\s+of\\s+)?)?"
            + "((?:less|fewer|more|greater)\\s+than\\s+or\\s+equal\\s+to|equal\\s+to|"
            + "(?:no|not)\\s+(?:more|less|fewer)\\s+than|(?:more|greater|longer|larger|older|higher|less|fewer|"
            + "shorter|smaller|younger|lower)\\s+than|at\\s+least|at\\s+most|(?:a\\s+)?(?:minimum|maximum)\\s+of|"
            + "up\\s+to|exactly|within|over|above|below|under)?\\s*(?<![\\w.])" + NUMBER);
    // Group 1 is a unit that stays, group 2 the words that go, group 3 the direction.
    private static final Pattern SUFFIX = Pattern.compile("(?i)^((?:" + ADJECTIVE + "(?:" + COUNTABLE + "|"
            + MEASURE + ")(?!\\w))?)(\\s+or\\s+(more|above|greater|higher|longer|larger|older|over|fewer|less|below|"
            + "lower|shorter|smaller|younger|under)\\b(?!\\s+than\\b))");
    private static final Pattern AFTER_A_NOUN = Pattern.compile("(?i)\\ban?\\s+\\w+\\s+$");
    private static final Pattern FOLLOWED_BY_UNIT = Pattern.compile("(?i)^" + UNIT);

    Optional<NumericLimit> find(String text) {
        String visible = hideQuotes(text);
        boolean belowZero = BELOW_ZERO.matcher(visible).find();
        Matcher range = BETWEEN.matcher(visible);
        if (range.find()) {
            BigDecimal first = number(range.group(1));
            BigDecimal second = number(range.group(2));
            String column = column(visible.substring(range.end()));
            return Optional.of(new NumericLimit(range.start(), range.end(), "", range.end(), range.end(),
                    first.min(second), first.max(second), Relation.BETWEEN, column,
                    signed(column, belowZero, first.min(second))));
        }
        Matcher match = COMPARED.matcher(visible);
        while (match.find()) {
            String verb = match.group(1);
            String comparison = match.group(2) == null ? null
                    : match.group(2).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            String rest = visible.substring(match.end(3));
            Matcher suffix = SUFFIX.matcher(rest);
            boolean hasSuffix = suffix.find();
            if (verb == null && comparison == null && !hasSuffix && !FOLLOWED_BY_UNIT.matcher(rest).find()) {
                continue;
            }
            Relation relation = hasSuffix ? relationAfter(suffix.group(3)) : relation(verb, comparison);
            int end = match.end(3);
            int dropStart = hasSuffix ? end + suffix.start(2) : end;
            int dropEnd = hasSuffix ? end + suffix.end(2) : end;
            int start = verb != null ? match.start(1) : comparison != null ? match.start(2) : match.start(3);
            String lead = verb != null ? (verb.endsWith("s") ? "is " : "are ")
                    : "within".equals(comparison) ? "after "
                    // "a file larger than 5 MB" becomes "a file of 5 MB".
                    : comparison != null && AFTER_A_NOUN.matcher(visible.substring(0, start)).find() ? "of " : "";
            BigDecimal limit = number(match.group(3));
            String column = column(rest);
            return Optional.of(new NumericLimit(start, end, lead, dropStart, dropEnd, limit, limit, relation,
                    column, signed(column, belowZero, limit)));
        }
        return Optional.empty();
    }

    private boolean signed(String column, boolean belowZero, BigDecimal lowest) {
        return !column.equals("count") && (belowZero || lowest.signum() < 0);
    }

    private Relation relationAfter(String word) {
        return switch (word.toLowerCase(Locale.ROOT)) {
            case "fewer", "less", "below", "lower", "shorter", "smaller", "younger", "under" -> Relation.AT_MOST;
            default -> Relation.AT_LEAST;
        };
    }

    private Relation relation(String verb, String comparison) {
        if (comparison == null) {
            return verb != null && verb.toLowerCase(Locale.ROOT).startsWith("exceed")
                    ? Relation.MORE : Relation.AT_LEAST;
        }
        return switch (comparison) {
            case "more than", "greater than", "longer than", "larger than", "older than", "higher than",
                 "over", "above" -> Relation.MORE;
            case "less than", "fewer than", "shorter than", "smaller than", "younger than", "lower than",
                 "below", "under" -> Relation.LESS;
            case "at most", "maximum of", "a maximum of", "up to", "within", "no more than", "not more than",
                 "less than or equal to", "fewer than or equal to" -> Relation.AT_MOST;
            case "exactly", "equal to" -> Relation.EXACTLY;
            default -> Relation.AT_LEAST;
        };
    }

    private String column(String rest) {
        Matcher unit = Pattern.compile("(?i)^(?:\\s+\\w+)??(?:\\s+)(" + COUNTABLE + ")\\b").matcher(rest);
        return unit.find() ? "count" : "value";
    }

    private BigDecimal number(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        Matcher sign = Pattern.compile("^(?:-|−|minus\\s+|negative\\s+)").matcher(lower);
        boolean negative = sign.find();
        String digits = negative ? lower.substring(sign.end()) : lower;
        BigDecimal value = Character.isDigit(digits.charAt(0))
                ? new BigDecimal(digits.replace(",", "")) : BigDecimal.valueOf(spelled(digits));
        return negative ? value.negate() : value;
    }

    private long spelled(String words) {
        long thousands = 0;
        long current = 0;
        for (String word : words.split("[\\s-]+")) {
            if (word.equals("hundred")) {
                current = Math.max(1, current) * 100;
            } else if (word.equals("thousand")) {
                thousands += Math.max(1, current) * 1000;
                current = 0;
            } else if (WORDS.contains(word)) {
                current += WORDS.indexOf(word);
            } else if (TENS.contains(word)) {
                current += TEN_VALUES.get(TENS.indexOf(word));
            }
        }
        return thousands + current;
    }

    private String hideQuotes(String text) {
        StringBuilder visible = new StringBuilder(text);
        boolean quoted = false;
        for (int i = 0; i < visible.length(); i++) {
            if (visible.charAt(i) == '"') quoted = !quoted;
            else if (quoted) visible.setCharAt(i, '_');
        }
        return visible.toString();
    }
}
