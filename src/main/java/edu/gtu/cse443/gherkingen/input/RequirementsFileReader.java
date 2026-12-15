package edu.gtu.cse443.gherkingen.input;

import edu.gtu.cse443.gherkingen.model.InputFormat;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class RequirementsFileReader {
    private static final Pattern ID = Pattern.compile("^([\\p{L}\\p{N}_.-]+):\\s*(.*)$");

    public record SourceLine(int number, String text) {}

    public record RawRequirement(String id, String text, int line, String feature,
                                 InputFormat format, List<SourceLine> criteria) {}

    /**
     * Splits a requirements file into requirements, each with its line number and, for a user story,
     * its acceptance criteria. Comments (#) and empty lines are skipped.
     *
     * <p>Pre: {@code path} names a .txt or .md file.<br>
     * Post: the requirements are in file order and none is checked yet; checking is the job of
     * {@link ValidationControl}.
     *
     * @param selectedFormat the format chosen by the user, or null to detect it for each requirement (FR-10, FR-11)
     * @throws IOException if the file cannot be read or has another extension
     */
    public List<RawRequirement> read(Path path, InputFormat selectedFormat) throws IOException {
        if (path.getFileName() == null) throw new IOException("expected a file");
        String fileName = path.getFileName().toString();
        if (!fileName.endsWith(".txt") && !fileName.endsWith(".md")) {
            throw new IOException("expected a .txt or .md file");
        }
        String feature = fileName.substring(0, fileName.lastIndexOf('.'));
        if (feature.isBlank()) feature = "feature";
        List<RawRequirement> requirements = new ArrayList<>();
        List<SourceLine> criteria = null;
        List<String> lines = Files.readAllLines(path);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                criteria = null;
                continue;
            }
            if (criteria != null && UserStoryParser.isCriterionLine(line)) {
                criteria.add(new SourceLine(i + 1, line));
                continue;
            }
            if (line.startsWith("Feature:")) {
                feature = line.substring("Feature:".length()).strip();
                if (feature.isEmpty()) throw new IOException("empty Feature title on line " + (i + 1));
                criteria = null;
                continue;
            }
            var match = ID.matcher(line);
            String id = "L" + (i + 1);
            if (match.matches()) {
                id = match.group(1);
                // Keep the original line for diagnostics if the ID has no sentence.
                if (!match.group(2).isBlank()) line = match.group(2);
            }
            InputFormat format = selectedFormat == null ? FormatDetector.detect(line) : selectedFormat;
            criteria = new ArrayList<>();
            requirements.add(new RawRequirement(id, line, i + 1, feature, format, criteria));
            if (format != InputFormat.USER_STORY || !UserStoryParser.startsStory(line)) {
                criteria = null;
            }
        }
        if (requirements.isEmpty()) throw new IOException("file contains no requirements");
        return requirements.stream().map(row -> new RawRequirement(row.id(), row.text(), row.line(),
                row.feature(), row.format(), List.copyOf(row.criteria()))).toList();
    }
}
