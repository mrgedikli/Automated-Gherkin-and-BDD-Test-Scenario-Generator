package edu.gtu.cse443.gherkingen.model;

import java.nio.file.Path;
import java.util.Objects;

/** A file written for one feature. */
public record OutputFile(Path path, OutputFormat format) {
    public OutputFile {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(format, "format");
    }
}
