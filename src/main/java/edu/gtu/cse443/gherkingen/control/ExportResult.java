package edu.gtu.cse443.gherkingen.control;

import edu.gtu.cse443.gherkingen.model.OutputFile;
import java.nio.file.Path;
import java.util.List;

/** The failure is null when every file was written or skipped on request. */
public record ExportResult(List<OutputFile> written, List<Path> skipped, String failure) {}
