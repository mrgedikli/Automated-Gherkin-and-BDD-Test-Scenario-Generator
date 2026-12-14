package edu.gtu.cse443.gherkingen.control;

/** The counts of FR-43. */
public record Summary(int read, int valid, int invalid, int normalized, int scenarios) {
    @Override
    public String toString() {
        return read + " read | " + valid + " valid | " + invalid + " invalid | " + normalized
                + " normalized | " + scenarios + " scenarios";
    }
}
