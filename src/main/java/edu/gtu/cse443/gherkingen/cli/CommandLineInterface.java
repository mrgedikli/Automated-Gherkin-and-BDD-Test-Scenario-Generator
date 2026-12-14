package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.output.GherkinFormatter;
import picocli.CommandLine;
import picocli.CommandLine.*;

import java.io.*;
import java.nio.charset.CharacterCodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.Callable;

@Command(name = "gherkingen", description = "Generate Gherkin scenarios from EARS requirements and user stories.",
        subcommands = CommandLineInterface.Generate.class)
public final class CommandLineInterface {
    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
    boolean help;

    public static int run(String[] args, PrintWriter out, PrintWriter err) {
        CommandLine cli = new CommandLine(new CommandLineInterface()).setOut(out).setErr(err);
        cli.setParameterExceptionHandler((error, arguments) -> {
            err.println("INPUT ERROR: " + error.getMessage());
            error.getCommandLine().usage(err);
            return 2;
        });
        cli.setExecutionExceptionHandler((error, command, parsed) -> {
            err.println("INTERNAL ERROR: " + error.getMessage());
            return 2;
        });
        return cli.execute(args);
    }

    @Command(name = "generate", description = "Read a UTF-8 .txt or .md file.")
    static final class Generate implements Callable<Integer> {
        @Spec Model.CommandSpec spec;
        @Parameters(index = "0", paramLabel = "<file>") Path input;
        @Option(names = "--in", defaultValue = "auto", description = "Input format (auto, ears, story, text).")
        String inputFormat;
        @Option(names = "--out", defaultValue = "gherkin", description = "Output format (gherkin).")
        String outputFormat;
        @Option(names = {"-o", "--output-dir"}, defaultValue = "features", description = "Output directory.")
        Path directory;
        @Option(names = "--preview-only", description = "Preview without writing files.")
        boolean previewOnly;
        @Option(names = "--negative", description = "Also generate negative scenarios for eligible EARS requirements.")
        boolean includeNegative;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        @Override
        public Integer call() {
            PrintWriter out = spec.commandLine().getOut();
            PrintWriter err = spec.commandLine().getErr();
            String selected = inputFormat.toLowerCase(Locale.ROOT);
            InputFormat format = switch (selected) {
                case "ears" -> InputFormat.EARS;
                case "story" -> InputFormat.USER_STORY;
                case "text" -> InputFormat.FREE_TEXT;
                default -> null;
            };
            if ((format == null && !selected.equals("auto")) || !"gherkin".equalsIgnoreCase(outputFormat)) {
                err.println("INPUT ERROR: supported formats are --in auto|ears|story|text and --out gherkin");
                return 2;
            }
            GenerationControl.GenerationResult result;
            try {
                result = new GenerationControl().generate(input, format, includeNegative);
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot read " + input + ": " + explain(e));
                return 2;
            }
            out.printf("Reading %s ... %d requirements%n", input, result.read());
            if (!result.report().isEmpty()) {
                out.println("ERROR REPORT");
                for (var error : result.report().entries()) {
                    out.printf("Line %d %s %s: %s%n  %s%n  expected: %s%n  hint: %s%n",
                            error.lineNumber(), error.requirementId(),
                            error.isError() ? "INPUT ERROR" : "WARNING", error.reason(),
                            error.requirementText(), error.expectedPattern(), error.hint());
                }
            }
            var formatter = new GherkinFormatter();
            var previews = result.features().stream().map(formatter::render).toList();
            previews.forEach(out::print);
            int count = result.features().stream().mapToInt(f -> f.scenarios().size()).sum();
            out.printf("Summary: %d read | %d valid | %d invalid | 0 normalized | %d scenarios%n",
                    result.read(), result.valid(), result.read() - result.valid(), count);
            if (includeNegative) {
                long negativeCount = result.features().stream().flatMap(feature -> feature.scenarios().stream())
                        .filter(scenario -> scenario.kind() == ScenarioKind.NEGATIVE).count();
                out.printf("  positive: %d | negative: %d%n", count - negativeCount, negativeCount);
            }
            if (!previewOnly) {
                var export = new ExportControl();
                for (int i = 0; i < result.features().size(); i++) {
                    var feature = result.features().get(i);
                    Path target = directory.resolve(feature.fileName(OutputFormat.GHERKIN));
                    try {
                        boolean written = export.export(feature, previews.get(i), directory, this::confirmOverwrite);
                        out.println((written ? "Written: " : "Skipped: ") + target);
                    } catch (IOException e) {
                        err.println("INPUT ERROR: cannot write " + target + ": " + e.getMessage());
                        return 2;
                    }
                }
            }
            return result.report().hasErrors() ? 1 : 0;
        }

        private String explain(IOException e) {
            if (e instanceof NoSuchFileException) return "the file does not exist";
            if (e instanceof AccessDeniedException) return "access is denied";
            if (e instanceof CharacterCodingException) return "the file is not valid UTF-8";
            return e.getMessage();
        }

        private boolean confirmOverwrite(Path path) {
            Console console = System.console();
            if (console == null) return false;
            String answer = console.readLine("%s already exists. Overwrite? (y/n): ", path);
            return "y".equalsIgnoreCase(answer) || "yes".equalsIgnoreCase(answer);
        }
    }
}
