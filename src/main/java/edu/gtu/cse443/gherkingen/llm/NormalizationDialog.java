package edu.gtu.cse443.gherkingen.llm;

/** The questions the normalization asks the Test Engineer (UC-9). */
public interface NormalizationDialog {
    /** Asked once, before anything is sent for the first time (NFR-33). */
    boolean confirmThirdPartyUse();

    boolean acceptNormalization(String original, String normalized);
}
