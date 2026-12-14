package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class EarsParser {
    private static final Pattern CONDITION = Pattern.compile("(?i)^(while|where|when|if)\\s+(.+)$");
    private static final Pattern RESPONSE = Pattern.compile(
            "(?i)^(then\\s+)?(the\\s+.+?)\\s+shall(?:\\s+(.*))?$");

    // Split at clause boundaries while preserving commas inside quoted UI labels.
    List<String> tokenize(String text) {
        String sentence = calm(text).replaceFirst("\\.$", "");
        List<String> parts = new ArrayList<>();
        boolean quoted = false;
        int start = 0;
        for (int i = 0; i < sentence.length(); i++) {
            char c = sentence.charAt(i);
            if (c == '"') quoted = !quoted;
            if (c == ',' && !quoted) {
                parts.add(sentence.substring(start, i).strip());
                start = i + 1;
            }
        }
        if (quoted) return List.of();
        parts.add(sentence.substring(start).strip());
        return parts;
    }

    Requirement parse(RawRequirement raw, List<String> parts) {
        int start = 0;
        while (start < parts.size() && !RESPONSE.matcher(parts.get(start)).matches()) start++;
        List<Clause> clauses = new ArrayList<>();
        for (int i = 0; i < start; i++) {
            var condition = CONDITION.matcher(parts.get(i));
            if (condition.matches()) {
                ClauseKind kind = ClauseKind.valueOf(condition.group(1).toUpperCase(Locale.ROOT));
                clauses.add(new Clause(kind, condition.group(2)));
            } else if (!clauses.isEmpty() && start < parts.size()) {
                // A comma inside the condition, as in "a name, email and password".
                Clause last = clauses.remove(clauses.size() - 1);
                clauses.add(new Clause(last.kind(), last.text() + ", " + parts.get(i)));
            } else {
                return invalid(raw);
            }
        }
        String subject = "the system";
        if (start < parts.size()) {
            var response = RESPONSE.matcher(parts.get(start));
            response.matches();
            boolean afterIf = !clauses.isEmpty() && clauses.get(clauses.size() - 1).kind() == ClauseKind.IF;
            if (afterIf != (response.group(1) != null)) return invalid(raw);
            // Preserve the subject for systems named explicitly in the input.
            subject = response.group(2);
            subject = Character.toLowerCase(subject.charAt(0)) + subject.substring(1);
            String body = responseBody(response.group(3), parts.subList(start + 1, parts.size()));
            for (String single : splitCompound(subject, body)) {
                clauses.add(new Clause(ClauseKind.SHALL, single));
            }
        }
        if (clauses.isEmpty()) return invalid(raw);
        return new EarsRequirement(raw.id(), raw.text(), raw.line(), raw.feature(), clauses, subject);
    }

    /** Everything after "shall" belongs to the response, commas included. */
    private String responseBody(String head, List<String> rest) {
        if (head != null && !head.isBlank()) {
            return rest.isEmpty() ? head : head + ", " + String.join(", ", rest);
        }
        // "shall, within 2 seconds, show an error": the inserted phrase goes to the end.
        if (rest.size() > 1) {
            return String.join(", ", rest.subList(1, rest.size())) + " " + rest.get(0);
        }
        return String.join(", ", rest);
    }

    /** "... shall charge the card, and the system shall send a receipt" has two responses (FR-36). */
    private List<String> splitCompound(String subject, String body) {
        var next = Pattern.compile("(?i),?\\s+and\\s+(?:then\\s+)?(?:(?:" + Pattern.quote(subject)
                + "|it)\\s+)?shall\\s+").matcher(body);
        List<String> responses = new ArrayList<>();
        int from = 0;
        while (next.find()) {
            if (body.substring(0, next.start()).chars().filter(c -> c == '"').count() % 2 != 0) continue;
            responses.add(body.substring(from, next.start()));
            from = next.end();
        }
        responses.add(body.substring(from));
        responses.removeIf(String::isBlank);
        return responses;
    }

    /** A sentence written entirely in capitals is read in lower case; quoted labels stay as they are. */
    private String calm(String text) {
        String[] pieces = text.split("\"", -1);
        for (int i = 0; i < pieces.length; i += 2) {
            if (pieces[i].chars().anyMatch(Character::isLowerCase)) return text;
        }
        for (int i = 0; i < pieces.length; i += 2) {
            pieces[i] = pieces[i].toLowerCase(Locale.ROOT);
        }
        return String.join("\"", pieces);
    }

    private Requirement invalid(RawRequirement raw) {
        return new FreeTextRequirement(raw.id(), raw.text(), raw.line(), raw.feature());
    }
}
