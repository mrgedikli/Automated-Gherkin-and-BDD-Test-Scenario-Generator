package edu.gtu.cse443.gherkingen.gui;

import java.awt.Component;
import java.nio.file.Path;
import java.util.Optional;

/** The windows that wait for an answer; tests replace them. */
interface Dialogs {
    boolean confirm(Component parent, String title, String message, String yes, String no);

    void show(Component parent, String title, String message);

    Optional<Path> chooseInput(Component parent);

    Optional<Path> chooseDirectory(Component parent);

    Optional<Path> chooseReportFile(Component parent);
}
