package edu.gtu.cse443.gherkingen.cli;

import edu.gtu.cse443.gherkingen.model.GenerationSession;
import edu.gtu.cse443.gherkingen.model.InputFormat;
import edu.gtu.cse443.gherkingen.model.OutputFormat;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** The options of "generate" and the session they describe. */
final class CommandParser {
    @Parameters(index = "0", paramLabel = "<file>", description = "UTF-8 .txt or .md requirements file.")
    Path input;
    @Option(names = "--in", defaultValue = "auto",
            description = "Input format: auto, ears, story or text (default: ${DEFAULT-VALUE}).")
    String inputFormat;
    @Option(names = "--out", defaultValue = "gherkin",
            description = "Output format: gherkin, markdown or json (default: ${DEFAULT-VALUE}).")
    String outputFormat;
    @Option(names = {"-o", "--output-dir"}, defaultValue = "features",
            description = "Output directory (default: ./${DEFAULT-VALUE}).")
    Path directory;
    @Option(names = "--preview-only", description = "Show the preview, do not write output files.")
    boolean previewOnly;
    @Option(names = "--negative", description = "Also generate negative scenarios.")
    boolean negative;
    @Option(names = "--boundary", description = "Also generate boundary Scenario Outlines for numeric limits.")
    boolean boundary;
    @Option(names = "--llm", description = "Normalize free text with the LLM Service (default: off).")
    boolean llm;
    @Option(names = "--report", paramLabel = "<file>",
            description = "Also save the error report to a file (default: only displayed).")
    Path reportFile;
    @Option(names = "--traceability", paramLabel = "<file>",
            description = "Also save a Markdown traceability matrix: requirement, file and scenarios.")
    Path traceabilityFile;
    @Option(names = "--verbose", description = "Log each processing step.")
    boolean verbose;

    GenerationSession parse() {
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
            throw new IllegalArgumentException("supported formats are --in auto|ears|story|text"
                    + " and --out gherkin|markdown|json");
        }
        GenerationSession session = new GenerationSession(input);
        session.setInputFormat(format);
        session.setOutputFormat(output);
        session.setNegativeScenariosEnabled(negative);
        session.setBoundaryScenariosEnabled(boundary);
        session.setLlmNormalizationEnabled(llm);
        return session;
    }
}
