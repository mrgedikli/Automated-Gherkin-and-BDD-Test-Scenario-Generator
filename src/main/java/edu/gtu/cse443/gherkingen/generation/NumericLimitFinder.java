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

    /** The text from start to end is what a concrete value replaces; lead is kept in front of it. */
    record NumericLimit(int start, int end, String lead, BigDecimal low, BigDecimal high,
                        Relation relation, String column) {
        boolean holds(BigDecimal value) {
            return relation == Relation.BETWEEN
                    ? value.compareTo(low) >= 0 && value.compareTo(high) <= 0
                    : relation.test.test(value.compareTo(low));
        }

        /** The values just below, at and just above each limit; negative counts are left out. */
        List<BigDecimal> values() {
            List<BigDecimal> values = new ArrayList<>();
            for (BigDecimal limit : relation == Relation.BETWEEN ? List.of(low, high) : List.of(low)) {
                BigDecimal step = BigDecimal.ONE.movePointLeft(Math.max(0, limit.scale()));
                for (BigDecimal value : List.of(limit.subtract(step), limit, limit.add(step))) {
                    if (value.signum() >= 0 && values.stream().noneMatch(v -> v.compareTo(value) == 0)) {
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

    private static final String NUMBER = "(\\d{1,3}(?:,\\d{3})+|\\d+(?:\\.\\d+)?|"
            + String.join("|", WORDS) + "|" + String.join("|", TENS) + ")(?![\\w-]|\\.\\d)";
    private static final String COUNTABLE = "times?|attempts?|items?|users?|requests?|entries|entry|records?|"
            + "files?|results?|characters?|digits?|words?|failures?|errors?|messages?|products?";
    private static final String MEASURE = "milliseconds?|seconds?|minutes?|hours?|days?|weeks?|months?|years?|"
            + "bytes?|kb|mb|gb|percent|%";
    private static final String UNIT = "(?=(?:\\s+(?:failed|consecutive|invalid|wrong|unsuccessful|successive|"
            + "different|new|unread|selected))?(?:\\s+|(?=%))(" + COUNTABLE + "|" + MEASURE + ")(?!\\w))";

    private static final Pattern BETWEEN = Pattern.compile(
            "(?i)\\bbetween\\s+" + NUMBER + "\\s+and\\s+" + NUMBER);
    // Group 1 is a verb that becomes "is", group 2 the comparison, group 3 the number.
    private static final Pattern COMPARED = Pattern.compile("(?i)(?<![\\w-])(?:"
            + "(exceeds?|reaches|reach|(?:drops?|falls?|rises?|goes)(?=\\s))\\s*(?:the\\s+limit\\s+of\\s+)?)?"
            + "((?:no|not)\\s+(?:more|less|fewer)\\s+than|(?:more|greater|longer|larger|older|less|fewer|shorter|"
            + "smaller|younger)\\s+than|at\\s+least|at\\s+most|(?:a\\s+)?(?:minimum|maximum)\\s+of|up\\s+to|"
            + "exactly|within|over|above|below|under)?\\s*\\b" + NUMBER);
    private static final Pattern SUFFIX = Pattern.compile(
            "(?i)^\\s+or\\s+(more|above|greater|longer|fewer|less|below)\\b");
    private static final Pattern AFTER_A_NOUN = Pattern.compile("(?i)\\ban?\\s+\\w+\\s+$");
    private static final Pattern FOLLOWED_BY_UNIT = Pattern.compile("(?i)^" + UNIT);

    Optional<NumericLimit> find(String text) {
        String visible = hideQuotes(text);
        Matcher range = BETWEEN.matcher(visible);
        if (range.find()) {
            BigDecimal first = number(range.group(1));
            BigDecimal second = number(range.group(2));
            return Optional.of(new NumericLimit(range.start(), range.end(), "", first.min(second),
                    first.max(second), Relation.BETWEEN, column(visible.substring(range.end()))));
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
            Relation relation = hasSuffix ? relationAfter(suffix.group(1)) : relation(verb, comparison);
            int end = match.end(3) + (hasSuffix ? suffix.end() : 0);
            int start = verb != null ? match.start(1) : comparison != null ? match.start(2) : match.start(3);
            String lead = verb != null ? (verb.endsWith("s") ? "is " : "are ")
                    : "within".equals(comparison) ? "after "
                    // "a file larger than 5 MB" becomes "a file of 5 MB".
                    : comparison != null && AFTER_A_NOUN.matcher(visible.substring(0, start)).find() ? "of " : "";
            BigDecimal limit = number(match.group(3));
            return Optional.of(new NumericLimit(start, end, lead, limit, limit, relation,
                    column(visible.substring(end))));
        }
        return Optional.empty();
    }

    private Relation relationAfter(String word) {
        return switch (word.toLowerCase(Locale.ROOT)) {
            case "fewer", "less", "below" -> Relation.AT_MOST;
            default -> Relation.AT_LEAST;
        };
    }

    private Relation relation(String verb, String comparison) {
        if (comparison == null) {
            return verb != null && verb.toLowerCase(Locale.ROOT).startsWith("exceed")
                    ? Relation.MORE : Relation.AT_LEAST;
        }
        return switch (comparison) {
            case "more than", "greater than", "longer than", "larger than", "older than", "over", "above" ->
                    Relation.MORE;
            case "less than", "fewer than", "shorter than", "smaller than", "younger than", "below", "under" ->
                    Relation.LESS;
            case "at most", "maximum of", "a maximum of", "up to", "within", "no more than", "not more than" ->
                    Relation.AT_MOST;
            case "exactly" -> Relation.EXACTLY;
            default -> Relation.AT_LEAST;
        };
    }

    private String column(String rest) {
        Matcher unit = Pattern.compile("(?i)^(?:\\s+\\w+)??(?:\\s+)(" + COUNTABLE + ")\\b").matcher(rest);
        return unit.find() ? "count" : "value";
    }

    private BigDecimal number(String text) {
        String word = text.toLowerCase(Locale.ROOT);
        if (WORDS.contains(word)) return BigDecimal.valueOf(WORDS.indexOf(word));
        if (TENS.contains(word)) return BigDecimal.valueOf(TEN_VALUES.get(TENS.indexOf(word)));
        return new BigDecimal(word.replace(",", ""));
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
