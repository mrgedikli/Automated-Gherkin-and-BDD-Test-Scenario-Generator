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

    /**
     * Since Java 22 there is a console even when input is redirected, and reading from an open pipe
     * would block a CI run for ever. Console.isTerminal() does not exist in Java 17.
     */
    private boolean isTerminal(Console console) {
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console);
        } catch (NoSuchMethodException e) {
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private boolean yes(String question) {
        Console console = System.console();
        if (console == null || !isTerminal(console)) return false;
        String answer = console.readLine("%s", question);
        return "y".equalsIgnoreCase(answer) || "yes".equalsIgnoreCase(answer);
    }
}
