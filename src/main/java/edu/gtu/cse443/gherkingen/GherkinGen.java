package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import edu.gtu.cse443.gherkingen.gui.GraphicalInterface;
import java.io.PrintWriter;

/** Entry point: connects the command line to the window, so neither presentation package depends on the other. */
public final class GherkinGen {
    private GherkinGen() {}

    public static void main(String[] args) {
        var context = CommandLineInterface.Context.system(() -> GraphicalInterface.open().await());
        System.exit(CommandLineInterface.run(args,
                new PrintWriter(System.out, true), new PrintWriter(System.err, true), context));
    }
}
