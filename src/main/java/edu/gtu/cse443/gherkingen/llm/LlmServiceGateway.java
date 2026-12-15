package edu.gtu.cse443.gherkingen.llm;

/** Boundary to the LLM Service; another provider is another implementation (NFR-16). */
public interface LlmServiceGateway {
    /**
     * Asks the LLM Service to rewrite a sentence in EARS form.
     *
     * <p>Pre: the user agreed to the use of the service.<br>
     * Post: the answer is untrusted text; the caller checks it like any other requirement.
     *
     * @throws LlmUnavailableException if there is no answer in time or the answer cannot be used
     */
    String requestEarsRewrite(String text) throws LlmUnavailableException;
}
