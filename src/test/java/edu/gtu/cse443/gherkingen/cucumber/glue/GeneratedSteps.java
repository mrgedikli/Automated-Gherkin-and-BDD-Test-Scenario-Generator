package edu.gtu.cse443.gherkingen.cucumber.glue;

import io.cucumber.java.en.Given;

/**
 * Accepts every step of a generated file. There is no application under test behind the sample
 * requirements, so this shows that Cucumber can load and run each scenario, not that the software behaves.
 */
public class GeneratedSteps {
    @Given("^(.*)$")
    public void anyStep(String step) {
        if (step.isBlank() || step.contains("<") && step.contains(">")) {
            throw new AssertionError("a step is empty or has an unfilled placeholder: " + step);
        }
    }
}
