package edu.gtu.cse443.gherkingen.llm;

/** The questions the normalization asks the Test Engineer (UC-9). */
public interface NormalizationDialog {
    /** Asked once, before anything is sent for the first time (NFR-33). */
    boolean confirmThirdPartyUse();

    /**
     * Shows a rewrite next to the original sentence and asks whether it replaces the original (FR-53).
     *
     * @return true only if the user accepted the rewrite
     */
    boolean acceptNormalization(String original, String normalized);
}
