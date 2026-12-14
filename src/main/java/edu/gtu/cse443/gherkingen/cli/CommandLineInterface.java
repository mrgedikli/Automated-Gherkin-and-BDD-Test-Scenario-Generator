package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import edu.gtu.cse443.gherkingen.model.ScenarioKind;
import edu.gtu.cse443.gherkingen.output.ErrorReportFormatter;
import edu.gtu.cse443.gherkingen.output.GherkinFormatter;
import picocli.CommandLine;
import picocli.CommandLine.*;

import java.io.*;
import java.nio.charset.CharacterCodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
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
        @Option(names = "--out", defaultValue = "gherkin",
                description = "Output format (gherkin, markdown, json).")
        String outputFormat;
        @Option(names = {"-o", "--output-dir"}, defaultValue = "features", description = "Output directory.")
        Path directory;
        @Option(names = "--report", paramLabel = "<file>", description = "Also save the error report to a file.")
        Path reportFile;

        @Option(names = "--preview-only", description = "Preview without writing files.")
        boolean previewOnly;
        @Option(names = "--negative", description = "Also generate negative scenarios for eligible EARS requirements.")
        boolean includeNegative;

        @Option(names = "--boundary", description = "Also generate boundary Scenario Outlines for numeric limits.")
        boolean includeBoundary;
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
            OutputFormat output = Arrays.stream(OutputFormat.values())
                    .filter(value -> value.name().equalsIgnoreCase(outputFormat)).findFirst().orElse(null);
            if ((format == null && !selected.equals("auto")) || output == null) {
                err.println("INPUT ERROR: supported formats are --in auto|ears|story|text"
                        + " and --out gherkin|markdown|json");
                return 2;
            }
            if (reportFile != null && isInput(reportFile)) {
                err.println("INPUT ERROR: the error report would overwrite the requirements file " + input);
                return 2;
            }
            GenerationControl.GenerationResult result;
            try {
                result = new GenerationControl().generate(input, format, includeNegative, includeBoundary);
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot read " + input + ": " + explain(e));
                return 2;
            }
            out.printf("Reading %s ... %d requirements%n", input, result.read());
            if (!result.report().isEmpty()) {
                out.print(new ErrorReportFormatter().render(result.report()));
            }
            var export = new ExportControl();
            boolean reportFailed = false;
            if (reportFile != null) {
                if (result.report().isEmpty()) {
                    out.println("No errors: no error report was written.");
                } else if (previewOnly) {
                    out.println("Preview only: the error report was not saved.");
                } else if (isOutput(reportFile, result.features(), output)) {
                    err.println("INPUT ERROR: the report file " + reportFile + " is also an output file");
                    reportFailed = true;
                } else if (Files.isRegularFile(reportFile) && !confirmOverwrite(reportFile)) {
                    out.println("Skipped: " + reportFile);
                } else {
                    try {
                        export.saveReport(result.report(), reportFile);
                        out.println("Report saved to " + reportFile);
                    } catch (IOException e) {
                        err.println("INPUT ERROR: cannot write " + reportFile + ": " + explain(e));
                        reportFailed = true;
                    }
                }
            }
            // The preview is always Gherkin, whatever format is exported (FR-42).
            var gherkin = new GherkinFormatter();
            result.features().forEach(feature -> out.print(gherkin.render(feature)));
            int count = result.features().stream().mapToInt(f -> f.scenarios().size()).sum();
            out.printf("Summary: %d read | %d valid | %d invalid | 0 normalized | %d scenarios%n",
                    result.read(), result.valid(), result.read() - result.valid(), count);
            if (includeNegative || includeBoundary) {
                long negativeCount = count(result, ScenarioKind.NEGATIVE);
                long boundaryCount = count(result, ScenarioKind.BOUNDARY);
                out.printf("  positive: %d | negative: %d%s%n", count - negativeCount - boundaryCount, negativeCount,
                        includeBoundary ? " | boundary outlines: " + boundaryCount : "");
            }
            for (var feature : result.features()) {
                feature.background().ifPresent(background -> out.printf(
                        "Background created for feature \"%s\" (%d %s)%n", feature.title(),
                        background.steps().size(), background.steps().size() == 1 ? "step" : "steps"));
            }
            if (!previewOnly) {
                for (var feature : result.features()) {
                    Path target = directory.resolve(feature.fileName(output));
                    try {
                        var written = export.export(feature, output, directory, this::confirmOverwrite);
                        out.println((written.isPresent() ? "Written: " : "Skipped: ") + target);
                    } catch (IOException e) {
                        err.println("INPUT ERROR: cannot write " + target + ": " + e.getMessage());
                        return 2;
                    }
                }
            }
            if (reportFailed) return 2;
            return result.report().hasErrors() ? 1 : 0;
        }

        private long count(GenerationControl.GenerationResult result, ScenarioKind kind) {
            return result.features().stream().flatMap(feature -> feature.scenarios().stream())
                    .filter(scenario -> scenario.kind() == kind).count();
        }

        /** Whether an exported feature would be written to this path. */
        private boolean isOutput(Path path, List<Feature> features, OutputFormat format) {
            String wanted = path.toAbsolutePath().normalize().toString();
            return features.stream().map(feature -> directory.resolve(feature.fileName(format)))
                    // Ignoring case errs on the safe side where the file system does the same.
                    .anyMatch(target -> target.toAbsolutePath().normalize().toString().equalsIgnoreCase(wanted));
        }

        private boolean isInput(Path path) {
            try {
                return Files.exists(path) && Files.exists(input) && Files.isSameFile(path, input);
            } catch (IOException e) {
                return false;
            }
        }

        private String explain(IOException e) {
            if (e instanceof NoSuchFileException) return "the file does not exist";
            if (e instanceof AccessDeniedException) return "access is denied";
            if (e instanceof CharacterCodingException) return "the file is not valid UTF-8";
            return e.getMessage();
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

        private boolean confirmOverwrite(Path path) {
            Console console = System.console();
            if (console == null || !isTerminal(console)) return false;
            String answer = console.readLine("%s already exists. Overwrite? (y/n): ", path);
            return "y".equalsIgnoreCase(answer) || "yes".equalsIgnoreCase(answer);
        }
    }
}
