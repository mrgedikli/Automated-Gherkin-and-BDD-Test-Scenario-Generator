package edu.gtu.cse443.gherkingen.cucumber.spec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.gtu.cse443.gherkingen.cli.CommandLineInterface;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Steps of generator.feature: they run the command line and look at the files it writes. */
public class GeneratorSteps {
    private Path directory;
    private final StringWriter console = new StringWriter();
    private int exitCode;

    @Given("the requirements file {string}:")
    public void theRequirementsFile(String name, String content) throws IOException {
        directory = Files.createTempDirectory("gherkingen-spec");
        Files.writeString(directory.resolve(name), content + "\n");
    }

    @When("I generate from {string}")
    public void iGenerate(String name) {
        generate(name);
    }

    @When("I generate from {string} with {string}")
    public void iGenerateWith(String name, String options) {
        generate(name, options.split(" "));
    }

    @When("I generate from {string} with a traceability matrix {string}")
    public void iGenerateWithAMatrix(String name, String matrix) {
        generate(name, "--traceability", directory.resolve("out").resolve(matrix).toString());
    }

    private void generate(String name, String... options) {
        List<String> arguments = new ArrayList<>(List.of("generate", directory.resolve(name).toString(), "-o",
                directory.resolve("out").toString()));
        arguments.addAll(List.of(options));
        exitCode = CommandLineInterface.run(arguments.toArray(String[]::new), new PrintWriter(console, true),
                new PrintWriter(console, true));
    }

    @Then("the exit code is {int}")
    public void theExitCodeIs(int expected) {
        assertEquals(expected, exitCode, console.toString());
    }

    private String output(String name) throws IOException {
        return Files.readString(directory.resolve("out").resolve(name));
    }

    @Then("the file {string} contains:")
    public void theFileContains(String name, String expected) throws IOException {
        // Compare without indentation and column padding.
        assertTrue(flat(output(name)).contains(flat(expected)), output(name));
    }

    @Then("the file {string} does not contain {string}")
    public void theFileDoesNotContain(String name, String text) throws IOException {
        assertTrue(!output(name).contains(text), output(name));
    }

    @Then("no output file is written")
    public void noOutputFileIsWritten() {
        assertTrue(Files.notExists(directory.resolve("out")), console.toString());
    }

    @Then("the console shows {string}")
    public void theConsoleShows(String text) {
        assertTrue(console.toString().contains(text), console.toString());
    }

    private static String flat(String text) {
        return String.join("\n", text.lines().map(line -> line.strip().replaceAll("\\s+", " ")).filter(line -> !line.isEmpty()).toList());
    }

    @After
    public void deleteTheFiles() throws IOException {
        if (directory == null) return;
        try (var files = Files.walk(directory)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }
}
