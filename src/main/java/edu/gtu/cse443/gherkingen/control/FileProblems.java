package edu.gtu.cse443.gherkingen.control;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;

/** The cause of a file error in words a user can act on (NFR-9). */
public final class FileProblems {
    private FileProblems() {}

    public static String explain(IOException e) {
        if (e instanceof NoSuchFileException) return "the file does not exist";
        if (e instanceof AccessDeniedException) return "access is denied";
        if (e instanceof CharacterCodingException) return "the file is not valid UTF-8";
        return e.getMessage();
    }
}
