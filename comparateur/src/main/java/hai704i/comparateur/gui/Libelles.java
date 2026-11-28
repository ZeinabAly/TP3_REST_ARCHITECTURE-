package hai704i.comparateur.gui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.Incident;

/**
 * Les PHRASES que l'interface graphique montre à l'utilisateur. Pur texte, sans Swing : testable sans écran.
 * Ni URL ni code de statut : le vocabulaire est celui du comparateur ({@code Raison}, {@code Nature}).
 */
final class Libelles {

    private Libelles() { }

    static String prix(BigDecimal montant) {
        return NumberFormat.getCurrencyInstance(Locale.FRANCE).format(montant);
    }

    static String motif(Refus r) {
        switch (r.raison()) {
            case INTROUVABLE: return "Introuvable : " + r.getMessage();
            case CONFLIT: return "Conflit avec l'état actuel : " + r.getMessage();
            case VERSION_PERIMEE: return "La réservation a changé depuis votre lecture. Relisez-la : " + r.getMessage();
            case CONDITION_MANQUANTE: return "Version de référence manquante : " + r.getMessage();
            default: return "Données refusées : " + r.getMessage();
        }
    }

    static String panne(Panne p) {
        switch (p.nature()) {
            case LENT: return "L'agence n'a pas répondu à temps (" + p.getMessage() + ").";
            case INJOIGNABLE: return "L'agence est injoignable (" + p.getMessage() + ").";
            case AMONT_INDISPONIBLE: return "L'agence est en ligne mais ses hôtels ne répondent pas (" + p.getMessage() + ").";
            case ERREUR_AGENCE: return "L'agence a rencontré une erreur (" + p.getMessage() + ").";
            case RESULTAT_PARTIEL: return "Résultat partiel (" + p.getMessage() + ").";
            default: return "Réponse inattendue de l'agence (" + p.getMessage() + ").";
        }
    }

    static String incident(Incident i) {
        return i.agence() + " : " + i.nature().name().toLowerCase(Locale.FRANCE).replace('_', ' ')
                + (i.detail() == null || i.detail().isBlank() ? "" : " (" + i.detail() + ")");
    }
}
