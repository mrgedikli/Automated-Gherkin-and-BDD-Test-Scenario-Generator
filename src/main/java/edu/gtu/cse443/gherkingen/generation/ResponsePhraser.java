package edu.gtu.cse443.gherkingen.generation;

final class ResponsePhraser {
    private ResponsePhraser() {}

    static String negate(String subject, String response) {
        String[] words = response.split("\\s+", 2);
        if (words[0].equalsIgnoreCase("not") && words.length == 2) {
            return toPresentTense(subject, words[1]);
        }
        if (words[0].equalsIgnoreCase("be") && words.length == 2) {
            return subject + " is not " + words[1];
        }
        return subject + " does not " + response;
    }

    static String toPresentTense(String subject, String response) {
        String[] words = response.split("\\s+", 2);
        String verb = words[0];
        String predicate = switch (verb) {
            case "be" -> "is";
            case "have" -> "has";
            case "not" -> "does not";
            default -> {
                if (verb.matches(".*[^aeiou]y")) yield verb.substring(0, verb.length() - 1) + "ies";
                if (verb.matches(".*(s|sh|ch|x|z|o)")) yield verb + "es";
                yield verb + "s";
            }
        };
        return subject + " " + predicate + (words.length == 2 ? " " + words[1] : "");
    }
}
