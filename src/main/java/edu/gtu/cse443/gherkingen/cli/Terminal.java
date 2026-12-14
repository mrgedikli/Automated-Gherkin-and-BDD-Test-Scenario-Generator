package edu.gtu.cse443.gherkingen.cli;

import java.io.Console;

final class Terminal {
    private Terminal() {}

    /**
     * Whether a person is typing. Since Java 22 there is a console even when input is redirected, and
     * reading from an open pipe would block a CI run for ever. Console.isTerminal() does not exist in Java 17.
     */
    static boolean isInteractive() {
        Console console = System.console();
        if (console == null) return false;
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console);
        } catch (NoSuchMethodException e) {
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
