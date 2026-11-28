package hai704i.comparateur.gui;

import java.awt.GraphicsEnvironment;

import javax.swing.SwingUtilities;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import hai704i.comparateur.service.Comparateur;


@Component
@ConditionalOnProperty(name = "comparateur.interface", havingValue = "gui")
public class LancementGui implements ApplicationRunner {

    private final Comparateur comparateur;

    LancementGui(Comparateur comparateur) {
        this.comparateur = comparateur;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("Pas d'écran disponible (JVM « headless ») : lancez sans --comparateur.interface=gui "
                    + "pour utiliser la console.");
        }
        SwingUtilities.invokeLater(() -> new FenetreComparateur(comparateur).setVisible(true));
    }
}
