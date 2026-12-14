package edu.gtu.cse443.gherkingen.gui;

import edu.gtu.cse443.gherkingen.control.GenerationControl;
import edu.gtu.cse443.gherkingen.control.GenerationResult;
import edu.gtu.cse443.gherkingen.model.GenerationSession;
import java.util.concurrent.ExecutionException;
import javax.swing.SwingWorker;

/** Loads and generates in the background so that the window stays responsive. */
final class GenerationWorker extends SwingWorker<GenerationResult, Void> {
    private final GraphicalInterface view;
    private final GenerationControl control;
    private final GenerationSession session;

    GenerationWorker(GraphicalInterface view, GenerationControl control, GenerationSession session) {
        this.view = view;
        this.control = control;
        this.session = session;
    }

    @Override
    protected GenerationResult doInBackground() throws Exception {
        return control.generate(session, control.load(session));
    }

    @Override
    protected void done() {
        if (isCancelled()) return;
        try {
            view.showResult(session, get());
        } catch (ExecutionException e) {
            view.showFailure(session, e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
