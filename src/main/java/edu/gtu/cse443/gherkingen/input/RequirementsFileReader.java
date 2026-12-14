package edu.gtu.cse443.gherkingen.input;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class RequirementsFileReader {
    private static final Pattern ID = Pattern.compile("^([\\p{L}\\p{N}_.-]+):\\s*(.*)$");

    public record RawRequirement(String id, String text, int line, String feature) {}

    public List<RawRequirement> read(Path path) throws IOException {
        if (path.getFileName() == null) throw new IOException("expected a file");
        String fileName = path.getFileName().toString();
        if (!fileName.endsWith(".txt") && !fileName.endsWith(".md")) {
            throw new IOException("expected a .txt or .md file");
        }
        String feature = fileName.substring(0, fileName.lastIndexOf('.'));
        if (feature.isBlank()) feature = "feature";
        List<RawRequirement> requirements = new ArrayList<>();
        List<String> lines = Files.readAllLines(path);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("Feature:")) {
                feature = line.substring("Feature:".length()).strip();
                if (feature.isEmpty()) throw new IOException("empty Feature title on line " + (i + 1));
                continue;
            }
            var match = ID.matcher(line);
            String id = "L" + (i + 1);
            if (match.matches()) {
                id = match.group(1);
                // Keep the original line for diagnostics if the ID has no sentence.
                if (!match.group(2).isBlank()) line = match.group(2);
            }
            requirements.add(new RawRequirement(id, line, i + 1, feature));
        }
        if (requirements.isEmpty()) throw new IOException("file contains no requirements");
        return requirements;
    }
}
