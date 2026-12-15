package edu.gtu.cse443.gherkingen.input;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Splits a sentence at its clause boundaries; commas inside quoted UI labels are kept. */
final class Tokenizer {
    List<Token> tokenize(String text) {
        String sentence = calm(text).replaceFirst("\\.$", "");
        List<Token> parts = new ArrayList<>();
        boolean quoted = false;
        int start = 0;
        for (int i = 0; i < sentence.length(); i++) {
            char c = sentence.charAt(i);
            if (c == '"') quoted = !quoted;
            if (c == ',' && !quoted && !groupsThousands(sentence, i)) {
                parts.add(new Token(sentence.substring(start, i).strip()));
                start = i + 1;
            }
        }
        if (quoted) return List.of();
        parts.add(new Token(sentence.substring(start).strip()));
        return parts;
    }

    private boolean groupsThousands(String text, int comma) {
        return comma > 0 && Character.isDigit(text.charAt(comma - 1))
                && text.substring(comma + 1).matches("(?s)\\d{3}(?!\\d).*");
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
}
