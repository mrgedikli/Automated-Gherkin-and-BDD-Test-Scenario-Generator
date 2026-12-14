package edu.gtu.cse443.gherkingen.llm;

/** Boundary to the LLM Service; another provider is another implementation (NFR-16). */
public interface LlmServiceGateway {
    String requestEarsRewrite(String text) throws LlmUnavailableException;
}
