package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.input.RequirementsFileReader.RawRequirement;
import edu.gtu.cse443.gherkingen.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class EarsParser {
    private static final Pattern CONDITION = Pattern.compile("(?i)^(while|where|when|if)\\s+(.+)$");
    private static final Pattern RESPONSE = Pattern.compile("(?i)^(the\\s+.+?)\\s+shall\\s+(.+)$");

    // Split at clause boundaries while preserving commas inside quoted UI labels.
    List<String> tokenize(String text) {
        String sentence = text.replaceFirst("\\.$", "");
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
        List<Clause> clauses = new ArrayList<>();
        String subject = "the system";
        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i);
            var condition = CONDITION.matcher(part);
            if (condition.matches()) {
                ClauseKind kind = ClauseKind.valueOf(condition.group(1).toUpperCase(Locale.ROOT));
                clauses.add(new Clause(kind, condition.group(2)));
                continue;
            }
            if (i != parts.size() - 1) return invalid(raw);
            if (!clauses.isEmpty() && clauses.get(clauses.size() - 1).kind() == ClauseKind.IF) {
                if (!part.matches("(?i)then\\s+.+")) return invalid(raw);
                part = part.replaceFirst("(?i)^then\\s+", "");
            }
            var response = RESPONSE.matcher(part);
            if (!response.matches()) return invalid(raw);
            // Preserve the subject for systems named explicitly in the input.
            subject = response.group(1);
            subject = Character.toLowerCase(subject.charAt(0)) + subject.substring(1);
            clauses.add(new Clause(ClauseKind.SHALL, response.group(2)));
        }
        if (clauses.isEmpty()) return invalid(raw);
        return new EarsRequirement(raw.id(), raw.text(), raw.line(), raw.feature(), clauses, subject);
    }

    private Requirement invalid(RawRequirement raw) {
        return new FreeTextRequirement(raw.id(), raw.text(), raw.line(), raw.feature());
    }
}
