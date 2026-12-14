package edu.gtu.cse443.gherkingen;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import java.io.PrintWriter;

public final class GherkinGen {
    private GherkinGen() {}

    public static void main(String[] args) {
        System.exit(CommandLineInterface.run(args,
                new PrintWriter(System.out, true), new PrintWriter(System.err, true)));
    }
}
