package edu.gtu.cse443.gherkingen.generation;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Turns the text after "shall" into present tense without changing its wording (NFR-4). */
final class ResponsePhraser {
    private static final Set<String> ADVERBS = Set.of("always", "also", "even", "just", "never", "only", "still", "then");
    /** Verbs that end in "ly" and must not be read as adverbs. */
    private static final Set<String> LY_VERBS = Set.of("apply", "comply", "fly", "imply", "multiply", "rely", "reply", "supply");

    private static final Pattern TIME_LIMIT = Pattern.compile(
            "(?i)^(within\\s+\\S+\\s+(?:milliseconds?|seconds?|minutes?|hours?|days?))\\s+(.+)$");

    // Keep quoted response text and any immediately adjacent punctuation in one token.
    private static final Pattern RESPONSE_TOKEN = Pattern.compile("(?:\"[^\"]*\"|[^\\s\"])+");

    private ResponsePhraser() {}

    static String negate(String subject, String response) {
        response = verbFirst(response);
        List<String> words = responseWords(response);
        if (words.get(0).equalsIgnoreCase("not") && words.size() > 1) {
            return toPresentTense(subject, join(words.subList(1, words.size())));
        }
        int verb = verbIndex(words);
        List<String> adverbs = words.subList(0, verb);
        if (adverbs.stream().anyMatch("never"::equalsIgnoreCase)) {
            return toPresentTense(subject, join(words.stream().filter(w -> !w.equalsIgnoreCase("never")).toList()));
        }
        if (words.get(verb).equalsIgnoreCase("be")) {
            return join(subject, "is not", join(adverbs), join(words.subList(verb + 1, words.size())));
        }
        return subject + " does not " + response;
    }

    static String toPresentTense(String subject, String response) {
        response = verbFirst(response);
        List<String> words = responseWords(response);
        boolean negated = words.get(0).equalsIgnoreCase("not") && words.size() > 1;
        if (negated) words = words.subList(1, words.size());
        int index = verbIndex(words);
        String verb = words.get(index);
        String adverbs = join(words.subList(0, index));
        String rest = join(words.subList(index + 1, words.size()));
        if (verb.equalsIgnoreCase("be")) {
            return join(subject, negated ? "is not" : "is", adverbs, rest);
        }
        if (negated) {
            return join(subject, "does not", join(words));
        }
        return join(subject, adverbs, thirdPerson(verb), rest);
    }

    /** "within 2 seconds send an email" is read as "send an email within 2 seconds". */
    private static String verbFirst(String response) {
        return TIME_LIMIT.matcher(response).replaceFirst("$2 $1");
    }

    private static List<String> responseWords(String response) {
        return RESPONSE_TOKEN.matcher(response).results().map(match -> match.group()).toList();
    }

    private static int verbIndex(List<String> words) {
        int index = 0;
        while (index < words.size() - 1 && isAdverb(words.get(index))) index++;
        return index;
    }

    private static boolean isAdverb(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        return ADVERBS.contains(lower) || lower.length() > 3 && lower.endsWith("ly") && !LY_VERBS.contains(lower);
    }

    private static String thirdPerson(String verb) {
        if (verb.equals("have")) return "has";
        if (verb.matches(".*[^aeiou]y")) return verb.substring(0, verb.length() - 1) + "ies";
        if (verb.matches(".*(s|sh|ch|x|z|o)")) return verb + "es";
        return verb + "s";
    }

    private static String join(List<String> words) {
        return String.join(" ", words);
    }

    private static String join(String... pieces) {
        return String.join(" ", Arrays.stream(pieces).filter(p -> !p.isEmpty()).toList());
    }
}
