package edu.gtu.cse443.gherkingen.llm;

/** The LLM Service did not give a usable answer (FR-59). */
public class LlmUnavailableException extends Exception {
    private static final long serialVersionUID = 1L;

    public LlmUnavailableException(String message) {
        super(message);
    }
}
