package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import java.io.PrintWriter;
import java.io.StringWriter;

/** One CLI run with its captured output. */
public record CliRun(int exit, String out, String err) {
    public static CliRun generate(Object... arguments) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        String[] args = new String[arguments.length + 1];
        args[0] = "generate";
        for (int i = 0; i < arguments.length; i++) args[i + 1] = arguments[i].toString();
        int exit = CommandLineInterface.run(args, new PrintWriter(out, true), new PrintWriter(err, true));
        return new CliRun(exit, out.toString(), err.toString());
    }
}
