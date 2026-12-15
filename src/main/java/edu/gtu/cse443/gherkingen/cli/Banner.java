package edu.gtu.cse443.gherkingen.cli;

import java.io.PrintWriter;
import java.util.function.Function;
import picocli.CommandLine.Help.Ansi;

/**
 * The welcome of the terminal, shown only when a person is at the keyboard, so that pipes and CI logs stay
 * clean. ASCII only: the code page of a Windows console cannot be relied on.
 */
final class Banner {
    /** The temple of the emblem. */
    private static final String[] TEMPLE = {
        "       /\\",
        "    __/  \\__",
        "   /________\\",
        "    || || ||",
        "    || || ||",
        "   _||_||_||_",
        "  |__________|"};
    private static final String[] NAME = {
        "",
        "  ____ _   _ ____      _  _____ ___  ____  _____ ____",
        " / ___| | | |  _ \\    / \\|_   _/ _ \\|  _ \\| ____/ ___|",
        "| |   | | | | |_) |  / _ \\ | || | | | |_) |  _| \\___ \\",
        "| |___| |_| |  _ <  / ___ \\| || |_| |  _ <| |___ ___) |",
        " \\____|\\___/|_| \\_\\/_/   \\_\\_| \\___/|_| \\_\\_____|____/",
        ""};

    private Banner() {}

    static Ansi colours(Function<String, String> environment) {
        if (environment.apply("NO_COLOR") != null) return Ansi.OFF;
        // Windows Terminal and editor terminals understand colours but are not always recognised.
        boolean known = environment.apply("WT_SESSION") != null || environment.apply("TERM_PROGRAM") != null;
        return known ? Ansi.ON : Ansi.AUTO;
    }

    static void full(PrintWriter out, Ansi ansi) {
        out.println();
        for (int i = 0; i < TEMPLE.length; i++) {
            out.println(paint(ansi, "1;33", String.format("%-17s", TEMPLE[i])) + paint(ansi, "1;36", NAME[i]));
        }
        out.println();
        out.println(paint(ansi, "1", "  Welcome to gherkingen - requirements in, Gherkin scenarios out."));
        out.println("  CURATORES: those who take care  |  CSE 443, Gebze Technical University");
        out.println();
    }

    static void compact(PrintWriter out, Ansi ansi) {
        out.println(paint(ansi, "1;33", "/\\ CURATORES") + paint(ansi, "36", "  gherkingen"));
    }

    static void quickStart(PrintWriter out, Ansi ansi) {
        out.println("Quick start:");
        for (String command : new String[] {"generate <file>    write .feature files",
                "gui                open the window", "jira import <key>  read requirements from Jira",
                "--help             all commands and options"}) {
            out.println(paint(ansi, "32", "  java -jar gherkingen.jar " + command));
        }
    }

    private static String paint(Ansi ansi, String codes, String text) {
        return ansi.enabled() ? "\u001B[" + codes + "m" + text + "\u001B[0m" : text;
    }
}
