package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.ExportControl;
import edu.gtu.cse443.gherkingen.control.FileProblems;
import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.control.GenerationResult;
import edu.gtu.cse443.gherkingen.control.JiraSetup;
import edu.gtu.cse443.gherkingen.control.LlmSetup;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.input.RequirementsFile;
import edu.gtu.cse443.gherkingen.llm.NormalizationControl;
import edu.gtu.cse443.gherkingen.model.Feature;
import edu.gtu.cse443.gherkingen.output.SafeFileWriter;
import edu.gtu.cse443.gherkingen.output.TraceabilityFormatter;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.SessionState;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;
import picocli.CommandLine;

@Command(name = "gherkingen", description = "Generate Gherkin scenarios from EARS requirements and user stories.")
public final class CommandLineInterface {
    /** Opens the graphical interface and returns when it is closed; given by the caller, so cli does not depend on gui. */
    @FunctionalInterface
    public interface Window {
        void openAndWait() throws InterruptedException;
    }

    /** What the program takes from its surroundings; tests replace it. */
    public record Context(LlmSetup llm, Function<PrintWriter, UserInteraction> user, boolean welcome, Window window,
                          JiraSetup jira) {
        public Context(LlmSetup llm, Function<PrintWriter, UserInteraction> user, boolean welcome, Window window) {
            this(llm, user, welcome, window, JiraSetup.system());
        }

        public Context(LlmSetup llm, Function<PrintWriter, UserInteraction> user) {
            this(llm, user, false);
        }

        public Context(LlmSetup llm, Function<PrintWriter, UserInteraction> user, boolean welcome) {
            this(llm, user, welcome, null);
        }

        public static Context system() {
            return system(null);
        }

        public static Context system(Window window) {
            return new Context(LlmSetup.system(), ConsoleInteraction::new, Terminal.isInteractive(), window,
                    JiraSetup.system());
        }
    }

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
    boolean help;

    public static int run(String[] args, PrintWriter out, PrintWriter err) {
        return run(args, out, err, Context.system());
    }

    public static int run(String[] args, PrintWriter out, PrintWriter err, Context context) {
        CommandLine cli = new CommandLine(new CommandLineInterface())
                .addSubcommand(new Generate(context))
                .addSubcommand(new Gui(context))
                .addSubcommand(JiraCommands.create(context))
                .setOut(out).setErr(err);
        cli.setParameterExceptionHandler((error, arguments) -> {
            err.println("INPUT ERROR: " + error.getMessage());
            error.getCommandLine().usage(err);
            return 2;
        });
        boolean verbose = Arrays.asList(args).contains("--verbose");
        cli.setExecutionExceptionHandler((error, command, parsed) -> internalError(error, verbose, err));
        Ansi colours = Banner.colours(System::getenv);
        if (args.length == 0) {
            if (context.welcome()) Banner.full(out, colours);
            Banner.quickStart(out, colours);
            return 0;
        }
        // "--help" alone lists every command with its options (NFR-1).
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            if (context.welcome()) Banner.full(out, colours);
            cli.usage(out);
            cli.getSubcommands().values().forEach(command -> {
                out.println();
                command.usage(out);
            });
            return 0;
        }
        try {
            return cli.execute(args);
        } catch (Throwable error) {
            return internalError(error, verbose, err);
        }
    }

    private static int internalError(Throwable error, boolean verbose, PrintWriter err) {
        err.println("INTERNAL ERROR: " + error);
        if (verbose) error.printStackTrace(err);
        return 2;
    }

    @Command(name = "gui", description = "Open the graphical interface.")
    static final class Gui implements Callable<Integer> {
        private final Context context;
        @Spec Model.CommandSpec spec;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        Gui(Context context) {
            this.context = context;
        }

        @Override
        public Integer call() throws InterruptedException {
            if (context.window() == null || GraphicsEnvironment.isHeadless()) {
                spec.commandLine().getErr().println("INPUT ERROR: no display is available for the graphical interface");
                return 2;
            }
            if (context.welcome()) Banner.full(spec.commandLine().getOut(), Banner.colours(System::getenv));
            // Returns when the window is closed, so that the program does not exit under it.
            context.window().openAndWait();
            return 0;
        }
    }

    @Command(name = "generate", description = "Read a requirements file and write scenarios.",
            footer = {"",
                "Streams: the preview, the summary and the error report go to the standard output;",
                "INPUT ERROR and INTERNAL ERROR go to the standard error, so redirecting the",
                "standard output to a file does not hide them.",
                "Exit codes: 0 success, 1 some requirements are invalid (the valid ones are still",
                "processed), 2 usage or file error."})
    static final class Generate implements Callable<Integer> {
        private final Context context;
        @Spec Model.CommandSpec spec;
        @Mixin CommandParser options;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        Generate(Context context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintWriter out = spec.commandLine().getOut();
            PrintWriter err = spec.commandLine().getErr();
            Consumer<String> log = options.verbose ? message -> out.println("[verbose] " + message) : message -> {};
            GenerationSession session;
            try {
                session = options.parse();
            } catch (IllegalArgumentException e) {
                err.println("INPUT ERROR: " + e.getMessage());
                return 2;
            }
            if (options.reportFile != null && isInput(options.reportFile)) {
                err.println("INPUT ERROR: the error report would overwrite the requirements file " + options.input);
                return 2;
            }
            if (context.welcome()) Banner.compact(out, Banner.colours(System::getenv));
            UserInteraction user = context.user().apply(out);
            NormalizationControl normalization = null;
            if (session.llmNormalizationEnabled()) {
                try {
                    normalization = context.llm().normalization(user, log);
                } catch (IOException e) {
                    err.println("INPUT ERROR: " + FileProblems.explain(e));
                    return 2;
                }
            }
            GenerationControl control = new GenerationControl(normalization, log);
            RequirementsFile file;
            try {
                file = control.load(session);
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot read " + options.input + ": " + FileProblems.explain(e));
                return 2;
            }
            out.printf("Reading %s ... %d requirements%n", options.input, file.requirements().size());
            GenerationResult result = control.generate(session, file);
            ExportControl export = new ExportControl(user, log);
            ErrorReportView reports = new ErrorReportView(out, err);
            reports.show(result.report());
            boolean reportSaved = true;
            if (options.reportFile != null) {
                if (!result.report().isEmpty() && options.previewOnly) {
                    out.println("Preview only: the error report was not saved.");
                } else if (!result.report().isEmpty()
                        && isOutput(options.reportFile, result.features(), session)) {
                    err.println("INPUT ERROR: the report file " + options.reportFile + " is also an output file");
                    reportSaved = false;
                } else if (!result.report().isEmpty() && Files.isRegularFile(options.reportFile)
                        && !user.confirmOverwrite(options.reportFile)) {
                    out.println("Skipped: " + options.reportFile);
                } else {
                    reportSaved = reports.save(result.report(), options.reportFile, export);
                }
            }
            if (options.traceabilityFile != null && !saveTraceability(result, session, user, out, err)) {
                reportSaved = false;
            }
            new PreviewView(out).show(result, session);
            if (session.state() == SessionState.PREVIEWING) {
                if (options.previewOnly) {
                    session.moveTo(SessionState.FINISHED);
                } else {
                    var exported = export.export(session, result.features(), options.directory);
                    exported.written().forEach(written -> out.println("Written: " + written.path()));
                    exported.skipped().forEach(path -> out.println("Skipped: " + path));
                    if (exported.failure() != null) {
                        err.println("INPUT ERROR: " + exported.failure());
                        return 2;
                    }
                }
            }
            if (!reportSaved) return 2;
            return result.report().hasErrors() ? 1 : 0;
        }

        /** Writes the traceability matrix; false after an INPUT ERROR. Like the report, it is not saved by a preview. */
        private boolean saveTraceability(GenerationResult result, GenerationSession session, UserInteraction user,
                                         PrintWriter out, PrintWriter err) {
            Path file = options.traceabilityFile;
            if (options.previewOnly) {
                out.println("Preview only: the traceability matrix was not saved.");
                return true;
            }
            if (isInput(file) || isOutput(file, result.features(), session)
                    || (options.reportFile != null && sameFile(file, options.reportFile))) {
                err.println("INPUT ERROR: the traceability file " + file + " is also another file of this run");
                return false;
            }
            if (Files.isRegularFile(file) && !user.confirmOverwrite(file)) {
                out.println("Skipped: " + file);
                return true;
            }
            try {
                new SafeFileWriter().write(file, new TraceabilityFormatter()
                        .render(result.features(), result.report(), session.outputFormat()));
                out.println("Written: " + file);
                return true;
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot write " + file + ": " + FileProblems.explain(e));
                return false;
            }
        }

        private static boolean sameFile(Path first, Path second) {
            return first.toAbsolutePath().normalize().toString()
                    .equalsIgnoreCase(second.toAbsolutePath().normalize().toString());
        }

        /** Whether an exported feature would be written to this path. */
        private boolean isOutput(Path path, List<Feature> features, GenerationSession session) {
            String wanted = path.toAbsolutePath().normalize().toString();
            return features.stream()
                    .map(feature -> options.directory.resolve(feature.fileName(session.outputFormat())))
                    // Ignoring case errs on the safe side where the file system does the same.
                    .anyMatch(target -> target.toAbsolutePath().normalize().toString().equalsIgnoreCase(wanted));
        }

        private boolean isInput(Path path) {
            try {
                return Files.exists(path) && Files.exists(options.input) && Files.isSameFile(path, options.input);
            } catch (IOException e) {
                return false;
            }
        }
    }
}
