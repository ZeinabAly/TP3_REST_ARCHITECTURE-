package hai704i.comparateur.gui;

import java.awt.Cursor;
import java.awt.Window;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Exécute un appel au comparateur HORS du fil graphique, puis rend le résultat (ou l'échec) SUR le fil graphique.
 *
 * <p>Pourquoi : un appel réseau peut durer des secondes (timeout 3 s) ; fait dans un gestionnaire d'événement, il
 * gèlerait la fenêtre. L'appel lui-même reste « comparateur.xxx() » : ce helper ne connaît pas HTTP non plus.
 */
final class ArrierePlan {

    private ArrierePlan() { }

    static <T> void executer(java.awt.Component parent, Callable<T> travail, Consumer<T> succes, Consumer<Exception> echec) {
        Window fenetre = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        if (fenetre != null) {
            fenetre.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return travail.call();
            }

            @Override
            protected void done() {
                if (fenetre != null) {
                    fenetre.setCursor(Cursor.getDefaultCursor());
                }
                try {
                    succes.accept(get());
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable cause = e.getCause();
                    echec.accept(cause instanceof Exception ? (Exception) cause : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
