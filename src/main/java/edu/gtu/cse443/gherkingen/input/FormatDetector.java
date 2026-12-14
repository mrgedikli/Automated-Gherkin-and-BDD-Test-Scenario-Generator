package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.InputFormat;
import java.util.regex.Pattern;

final class FormatDetector {
    private static final Pattern EARS = Pattern.compile(
            "(?i)^(?:(?:when|while|if|where)\\b|the\\b.*\\bshall\\b)");

    private FormatDetector() {}

    static InputFormat detect(String text) {
        if (UserStoryParser.startsStory(text)) {
            return InputFormat.USER_STORY;
        }
        return EARS.matcher(text).find() ? InputFormat.EARS : InputFormat.FREE_TEXT;
    }
}
