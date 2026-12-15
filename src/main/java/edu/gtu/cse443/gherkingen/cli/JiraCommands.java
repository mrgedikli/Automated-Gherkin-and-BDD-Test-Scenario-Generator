package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.control.FileProblems;
import edu.gtu.cse443.gherkingen.control.JiraControl;
import edu.gtu.cse443.gherkingen.control.JiraSetup;
import edu.gtu.cse443.gherkingen.control.UserInteraction;
import edu.gtu.cse443.gherkingen.jira.IssueConverter;
import edu.gtu.cse443.gherkingen.jira.JiraGateway;
import edu.gtu.cse443.gherkingen.jira.JiraUnavailableException;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/** The commands "jira import" and "jira publish". */
final class JiraCommands {
    private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]*-\\d+");

    private JiraCommands() {}

    static CommandLine create(CommandLineInterface.Context context) {
        return new CommandLine(new Jira())
                .addSubcommand(new Import(context))
                .addSubcommand(new Publish(context));
    }

    @Command(name = "jira", description = "Read requirements from Jira and attach the scenarios to an issue.",
            footer = {"", "Settings: jira.url, jira.user and jira.tokenVariable in gherkingen.properties;",
                    "the token is read from the environment variable it names."})
    static final class Jira implements Runnable {
        @Spec Model.CommandSpec spec;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        @Override
        public void run() {
            spec.commandLine().usage(spec.commandLine().getOut());
        }
    }

    /** Opens the connection; the messages follow the other commands (INPUT ERROR, exit 2). */
    private static JiraGateway connect(JiraSetup setup, PrintWriter err) {
        try {
            return setup.gateway();
        } catch (IOException e) {
            err.println("INPUT ERROR: " + FileProblems.explain(e));
            return null;
        }
    }

    @Command(name = "import", description = "Read issues from Jira and write a requirements file.")
    static final class Import implements Callable<Integer> {
        private final CommandLineInterface.Context context;
        @Spec Model.CommandSpec spec;
        @Parameters(paramLabel = "<issue>", arity = "0..*", description = "Issue keys such as SHOP-12.")
        List<String> keys = List.of();
        @Option(names = "--jql", paramLabel = "<query>", description = "Read the issues that a JQL query finds.")
        String jql;
        @Option(names = {"-o", "--output"}, paramLabel = "<file>", defaultValue = "jira-requirements.txt",
                description = "Requirements file to write (default: ${DEFAULT-VALUE}).")
        Path output;
        @Option(names = "--verbose", description = "Log each processing step.")
        boolean verbose;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        Import(CommandLineInterface.Context context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintWriter out = spec.commandLine().getOut();
            PrintWriter err = spec.commandLine().getErr();
            Consumer<String> log = verbose ? message -> out.println("[verbose] " + message) : message -> {};
            if (keys.isEmpty() == (jql == null)) {
                err.println("INPUT ERROR: give either issue keys or --jql, not both and not neither");
                return 2;
            }
            for (String key : keys) {
                if (!KEY.matcher(key.strip()).matches()) {
                    err.println("INPUT ERROR: \"" + key + "\" is not an issue key such as SHOP-12");
                    return 2;
                }
            }
            JiraGateway gateway = connect(context.jira(), err);
            if (gateway == null) return 2;
            IssueConverter.Draft draft;
            try {
                draft = new JiraControl(gateway, log).importIssues(keys, jql);
            } catch (JiraUnavailableException | IllegalArgumentException e) {
                err.println("INPUT ERROR: Jira: " + e.getMessage());
                return 2;
            }
            UserInteraction user = context.user().apply(out);
            if (Files.isRegularFile(output) && !user.confirmOverwrite(output)) {
                out.println("Skipped: " + output);
                return 0;
            }
            try {
                new JiraControl(gateway, log).save(draft, output);
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot write " + output + ": " + FileProblems.explain(e));
                return 2;
            }
            out.printf("Imported %d issues into %s: %d user stories, %d EARS requirements, %d free text%n",
                    draft.issues(), output, draft.stories(), draft.rules(), draft.freeText());
            if (draft.freeText() > 0) {
                out.println(draft.freeText() + " issues hold neither a user story nor a \"shall\" sentence; "
                        + "rewrite them, or use \"generate --llm\" to have them rewritten.");
            }
            out.println("Next: gherkingen generate " + output);
            return 0;
        }
    }

    @Command(name = "publish", description = "Attach feature files to a Jira issue.")
    static final class Publish implements Callable<Integer> {
        private final CommandLineInterface.Context context;
        @Spec Model.CommandSpec spec;
        @Parameters(index = "0", paramLabel = "<issue>", description = "Issue key such as SHOP-12.")
        String key;
        @Parameters(index = "1..*", paramLabel = "<file>", arity = "1..*", description = "Files to attach.")
        List<Path> files;
        @Option(names = "--yes", description = "Attach without asking (for scripts and pipelines).")
        boolean yes;
        @Option(names = "--no-comment", description = "Do not add a comment that lists the files.")
        boolean noComment;
        @Option(names = "--verbose", description = "Log each processing step.")
        boolean verbose;
        @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show help.")
        boolean help;

        Publish(CommandLineInterface.Context context) {
            this.context = context;
        }

        @Override
        public Integer call() {
            PrintWriter out = spec.commandLine().getOut();
            PrintWriter err = spec.commandLine().getErr();
            Consumer<String> log = verbose ? message -> out.println("[verbose] " + message) : message -> {};
            if (!KEY.matcher(key).matches()) {
                err.println("INPUT ERROR: \"" + key + "\" is not an issue key such as SHOP-12");
                return 2;
            }
            for (Path file : files) {
                if (!Files.isRegularFile(file)) {
                    err.println("INPUT ERROR: cannot read " + file + ": the file does not exist");
                    return 2;
                }
            }
            String issue = key.toUpperCase(java.util.Locale.ROOT);
            String address;
            try {
                address = context.jira().address();
            } catch (IOException e) {
                err.println("INPUT ERROR: " + FileProblems.explain(e));
                return 2;
            }
            // Files leave the computer here: nothing is sent without a yes (NFR-33).
            if (!yes && !context.user().apply(out).confirmJiraUpload(address, issue, files)) {
                out.println("Nothing was sent. Answer yes when asked, or use --yes.");
                return 1;
            }
            JiraGateway gateway = connect(context.jira(), err);
            if (gateway == null) return 2;
            try {
                int count = new JiraControl(gateway, log).publish(issue, files, !noComment);
                out.printf("Attached %d files to %s%n", count, issue);
                return 0;
            } catch (IOException e) {
                err.println("INPUT ERROR: cannot read the file: " + FileProblems.explain(e));
                return 2;
            } catch (JiraUnavailableException e) {
                err.println("INPUT ERROR: Jira: " + e.getMessage());
                return 2;
            }
        }
    }
}
