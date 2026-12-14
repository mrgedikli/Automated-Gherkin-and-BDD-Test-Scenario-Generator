package edu.gtu.cse443.gherkingen.cucumber;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.gtu.cse443.gherkingen.CliRun;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs Cucumber itself; the HTML reports are left in target/cucumber. */
class CucumberTest {
    @TempDir
    Path temp;

    private static byte cucumber(String glue, String report, String features, String... more) {
        List<String> arguments = new java.util.ArrayList<>(List.of("--glue", "edu.gtu.cse443.gherkingen.cucumber." + glue,
                "--plugin", "html:target/cucumber/" + report + ".html", "--plugin", "summary", "--monochrome"));
        arguments.addAll(List.of(more));
        arguments.add(features);
        return io.cucumber.core.cli.Main.run(arguments.toArray(String[]::new),
                Thread.currentThread().getContextClassLoader());
    }

    @Test
    void theSpecificationOfTheGeneratorPasses() {
        assertEquals(0, cucumber("spec", "specification", "classpath:acceptance"));
    }

    @Test
    void cucumberRunsEveryGeneratedScenario() throws IOException {
        Path features = temp.resolve("features");
        for (String sample : List.of("login", "cart", "security", "payment")) {
            CliRun run = CliRun.generate("samples/" + sample + ".txt", "--negative", "--boundary", "-o",
                    features.resolve(sample));
            assertTrue(run.exit() < 2, run.err());
        }
        Path json = temp.resolve("result.json");
        assertEquals(0, cucumber("glue", "generated", features.toString(), "--plugin", "json:" + json));

        // Every scenario and every example row of the written files must have been run.
        long expected = 0;
        try (var files = Files.walk(features)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".feature")).toList()) {
                boolean outline = false;
                boolean header = false;
                for (String line : Files.readAllLines(file)) {
                    String text = line.strip();
                    if (text.startsWith("Scenario Outline:")) outline = true;
                    else if (text.startsWith("Scenario:")) {
                        outline = false;
                        expected++;
                    } else if (text.startsWith("Examples:")) header = true;
                    else if (outline && text.startsWith("|")) {
                        if (header) header = false;
                        else expected++;
                    }
                }
            }
        }
        long executed = 0;
        for (JsonNode feature : new ObjectMapper().readTree(json.toFile())) {
            for (JsonNode element : feature.get("elements")) {
                if (element.get("type").asText().equals("scenario")) executed++;
            }
        }
        assertTrue(expected > 20, "only " + expected);
        assertEquals(expected, executed);
    }
}
