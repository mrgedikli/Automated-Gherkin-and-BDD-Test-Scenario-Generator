package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.UserInteraction;
import java.io.Console;
import java.io.PrintWriter;
import java.nio.file.Path;

/** Questions on the console. Without a console the answer is always "no". */
final class ConsoleInteraction implements UserInteraction {
    private final PrintWriter out;

    ConsoleInteraction(PrintWriter out) {
        this.out = out;
    }

    @Override
    public boolean confirmOverwrite(Path path) {
        return yes(path + " already exists. Overwrite? (y/n): ");
    }

    @Override
    public boolean confirmJiraUpload(String address, String key, java.util.List<Path> files) {
        return yes(files.size() + " file(s) will be attached to " + key + " at " + address + ". Continue? (y/n): ");
    }

    @Override
    public boolean confirmThirdPartyUse() {
        return yes("Free-text requirements will be sent to the configured LLM Service. Continue? (y/n): ");
    }

    @Override
    public boolean acceptNormalization(String original, String normalized) {
        out.println("original  : " + original);
        out.println("normalized: " + normalized);
        out.flush();
        return yes("Accept? (y/n): ");
    }

    private boolean yes(String question) {
        Console console = System.console();
        if (console == null || !Terminal.isInteractive()) return false;
        String answer = console.readLine("%s", question);
        return "y".equalsIgnoreCase(answer) || "yes".equalsIgnoreCase(answer);
    }
}
