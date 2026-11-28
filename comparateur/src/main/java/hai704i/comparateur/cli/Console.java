package hai704i.comparateur.cli;

import hai704i.comparateur.service.Comparateur;
import hai704i.comparateur.service.ErreurAgence.AucuneAgence;
import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 L'interface en ligne de commande (afficher, lire, appeler le Comparateur)
 */
public class Console {

    private final Comparateur comparateur;
    private final BufferedReader entree;
    private final PrintStream sortie;

    /** Dernière comparaison affichée : c'est sur elle que portent les numéros de "réserver" */
    private Comparaison derniere;

    public Console(Comparateur comparateur, BufferedReader entree, PrintStream sortie) {
        this.comparateur = comparateur;
        this.entree = entree;
        this.sortie = sortie;
    }

    /** Fin de l'entrée (Ctrl-D, redirection épuisée) : on s'arrête proprement au lieu de boucler */
    private static final class FinDeLEntree extends RuntimeException {
        FinDeLEntree() { super(null, null, false, false); }
    }

    public void executer() {
        sortie.println();
        sortie.println("=== Comparateur de chambres d'hôtel ===");
        sortie.println("Agences interrogées : " + String.join(", ", comparateur.agences()));
        try {
            while (true) {
                afficherMenu();
                String choix = lire("Votre choix");
                switch (choix) {
                    case "1": rechercher(); break;
                    case "2": reserver(); break;
                    case "3": retrouver(); break;
                    case "4": modifier(); break;
                    case "5": annuler(); break;
                    case "6": consulter(); break;
                    case "0":
                        sortie.println("Au revoir.");
                        return;
                    default:
                        sortie.println("Choix inconnu : tapez un numéro du menu.");
                }
            }
        } catch (FinDeLEntree fin) {
            sortie.println();
            sortie.println("Fin de l'entrée : au revoir.");
        }
    }

    private void afficherMenu() {
        sortie.println();
        sortie.println("  1. Rechercher des chambres");
        sortie.println("  2. Réserver une chambre de la dernière recherche");
        sortie.println("  3. Retrouver une réservation");
        sortie.println("  4. Modifier une réservation");
        sortie.println("  5. Annuler une réservation");
        sortie.println("  6. Consulter le détail d'une chambre de la dernière recherche");
        sortie.println("  0. Quitter");
    }

    // ===================================================================================================
    // 1. Rechercher
    // ===================================================================================================

    private void rechercher() {
        String ville = lire("Ville (Entrée = toutes)");
        LocalDate du = lireDate("Arrivée au plus tôt (AAAA-MM-JJ, Entrée = sans limite)");
        LocalDate au = lireDate("Départ au plus tard (AAAA-MM-JJ, Entrée = sans limite)");
        int personnes = lireEntier("Nombre de personnes (Entrée = 1)", 1);
        if (du != null && au != null && !du.isBefore(au)) {
            sortie.println("L'arrivée doit être strictement avant le départ.");
            return;
        }
        try {
            Comparaison c = comparateur.comparer(new Critere(ville.isBlank() ? null : ville, du, au, personnes));
            derniere = c;
            afficher(c);
        } catch (AucuneAgence e) {
            derniere = null;
            sortie.println();
            sortie.println("Aucune agence n'a pu répondre :");
            e.incidents().forEach(i -> sortie.println("  - " + decrire(i)));
        }
    }

    private void afficher(Comparaison c) {
        sortie.println();
        if (c.offres().isEmpty()) {
            sortie.println("Aucune chambre ne correspond.");
        } else {
            sortie.println(c.offres().size() + " chambre(s), classées par meilleur prix :");
            int numero = 0;
            for (OffreComparee o : c.offres()) {
                numero++;
                sortie.printf(Locale.FRANCE, "%n %2d. %s (%s, %d★), chambre %s pour %d pers.%n", numero, o.hotelNom(),
                        o.ville(), o.etoiles(), o.chambre(), o.capacite());
                sortie.printf(Locale.FRANCE, "     %s -> %s (%d nuit(s))%n", o.debut(), o.fin(), o.nuits());
                for (Proposition p : o.propositions()) {
                    sortie.printf(Locale.FRANCE, "       %-8s %s%s%n", p.agence(), prix(p.prix()),
                            p == o.meilleure() ? "   <- meilleur prix" : "");
                }
            }
        }
        if (!c.incidents().isEmpty()) {
            sortie.println();
            sortie.println("ATTENTION - résultat incomplet :");
            c.incidents().forEach(i -> sortie.println("  - " + decrire(i)));
        }
    }

    // ===================================================================================================
    // 6. Consulter une chambre
    // ===================================================================================================

    /**
      Relit la chambre auprès de CHAQUE agence qui la propose : ce que la recherche affichait a pu changer
      (prix, disponibilité) entre-temps. Une agence qui ne répond pas est dite telle quelle, sans masquer les autres.
     */
    private void consulter() {
        if (derniere == null || derniere.offres().isEmpty()) {
            sortie.println("Faites d'abord une recherche qui trouve au moins une chambre (choix 1).");
            return;
        }
        int numero = lireEntier("Numéro de la chambre (1 à " + derniere.offres().size() + ")", -1);
        if (numero < 1 || numero > derniere.offres().size()) {
            sortie.println("Numéro invalide.");
            return;
        }
        OffreComparee offre = derniere.offres().get(numero - 1);
        sortie.printf(Locale.FRANCE, "%n%s (%s, %d★), chambre %s pour %d pers., du %s au %s (%d nuit(s))%n",
                offre.hotelNom(), offre.ville(), offre.etoiles(), offre.chambre(), offre.capacite(), offre.debut(),
                offre.fin(), offre.nuits());
        boolean photoMontree = false;
        for (Proposition p : offre.propositions()) {
            try {
                OffreAgence o = comparateur.consulter(p);
                sortie.printf(Locale.FRANCE, "  %-8s %s, %s%n", p.agence(), prix(o.prix()),
                        o.disponible() ? "disponible" : "PLUS DISPONIBLE");
                if (!photoMontree) {
                    Photo photo = comparateur.photo(p);
                    sortie.printf(Locale.FRANCE, "  Photo    : %s, %d octets%n", photo.type(), photo.octets().length);
                    photoMontree = true;
                }
            } catch (Refus r) {
                sortie.println("  " + p.agence() + " : " + motif(r));
            } catch (Panne e) {
                sortie.println("  " + p.agence() + " : pas de réponse (" + e.nature() + " : " + e.getMessage() + ")");
            }
        }
    }

    // ===================================================================================================
    // 2. Réserver
    // ===================================================================================================

    private void reserver() {
        if (derniere == null || derniere.offres().isEmpty()) {
            sortie.println("Faites d'abord une recherche qui trouve au moins une chambre (choix 1).");
            return;
        }
        int numero = lireEntier("Numéro de la chambre (1 à " + derniere.offres().size() + ")", -1);
        if (numero < 1 || numero > derniere.offres().size()) {
            sortie.println("Numéro invalide.");
            return;
        }
        OffreComparee offre = derniere.offres().get(numero - 1);
        Proposition choisie = choisirAgence(offre);
        if (choisie == null) {
            return;
        }
        String nom = lireNonVide("Nom du voyageur");
        String courriel = lireNonVide("Courriel du voyageur");
        int personnes = lireEntier("Nombre de personnes (Entrée = 1, maximum " + offre.capacite() + ")", 1);

        sortie.printf(Locale.FRANCE, "%nRécapitulatif : %s, chambre %s, du %s au %s, %d pers., %s via %s%n",
                offre.hotelNom(), offre.chambre(), offre.debut(), offre.fin(), personnes, prix(choisie.prix()),
                choisie.agence());
        if (!confirmer("Confirmer la réservation")) {
            sortie.println("Réservation abandonnée.");
            return;
        }

        // UNE clé par intention de réserver : elle survit aux nouvelles tentatives de CETTE réservation.
        String cle = UUID.randomUUID().toString();
        Client client = new Client(nom, courriel);
        while (true) {
            try {
                Ecriture e = comparateur.reserver(choisie, client, personnes, cle);
                sortie.println();
                if (e.rejeu()) {
                    sortie.println("Cette réservation existait déjà : elle a été reconnue, aucun doublon n'a été créé.");
                } else {
                    sortie.println("Réservation confirmée.");
                }
                afficher(e.reservation());
                return;
            } catch (Refus r) {
                sortie.println();
                sortie.println("Réservation refusée : " + motif(r));
                return;
            } catch (Panne p) {
                // Issue INCERTAINE : on ne sait pas si l'agence a agi avant de tomber.
                sortie.println();
                sortie.println("Pas de réponse (" + p.nature() + " : " + p.getMessage() + ").");
                sortie.println("La réservation a PEUT-ÊTRE été enregistrée.");
                if (!confirmer("Réessayer (même clé : aucun doublon possible)")) {
                    sortie.println("Abandon. Avant de refaire une réservation, vérifiez avec le choix 3 si elle existe.");
                    return;
                }
            }
        }
    }

    private Proposition choisirAgence(OffreComparee offre) {
        List<Proposition> propositions = offre.propositions();
        if (propositions.size() == 1) {
            return propositions.get(0);
        }
        sortie.println("Agences proposant cette chambre :");
        for (int i = 0; i < propositions.size(); i++) {
            sortie.printf(Locale.FRANCE, "  %d. %s : %s%n", i + 1, propositions.get(i).agence(),
                    prix(propositions.get(i).prix()));
        }
        int n = lireEntier("Agence (Entrée = la moins chère)", 1);
        if (n < 1 || n > propositions.size()) {
            sortie.println("Numéro invalide.");
            return null;
        }
        return propositions.get(n - 1);
    }

    // ===================================================================================================
    // 3, 4, 5. Retrouver, modifier, annuler
    // ===================================================================================================

    private void retrouver() {
        String reference = lireNonVide("Référence (ex. AG-01/soleil:R-3F9A12BC)");
        try {
            Lecture l = comparateur.retrouver(reference);
            sortie.println();
            afficher(l.reservation());
        } catch (Refus r) {
            sortie.println("Impossible : " + motif(r));
        } catch (Panne p) {
            sortie.println("Pas de réponse (" + p.nature() + " : " + p.getMessage() + "). Réessayez plus tard.");
        }
    }

    private void modifier() {
        String reference = lireNonVide("Référence de la réservation à modifier");
        try {
            // On relit TOUJOURS d'abord : la modification est conditionnée à la version qu'on vient de voir.
            Lecture l = comparateur.retrouver(reference);
            Reservation r = l.reservation();
            if ("ANNULEE".equals(r.statut())) {
                sortie.println("Cette réservation est annulée : elle n'est plus modifiable.");
                return;
            }
            sortie.println("Réservation actuelle :");
            afficher(r);
            String nom = lire("Nouveau nom (Entrée = " + r.client().nom() + ")");
            String courriel = lire("Nouveau courriel (Entrée = " + r.client().courriel() + ")");
            int personnes = lireEntier("Nouveau nombre de personnes (Entrée = " + r.personnes() + ")", r.personnes());
            Client client = new Client(nom.isBlank() ? r.client().nom() : nom,
                    courriel.isBlank() ? r.client().courriel() : courriel);

            Ecriture e = comparateur.modifier(reference, client, personnes, l.etag());
            sortie.println();
            sortie.println("Réservation modifiée.");
            afficher(e.reservation());
        } catch (Refus r) {
            sortie.println("Modification impossible : " + motif(r));
        } catch (Panne p) {
            sortie.println("Pas de réponse (" + p.nature() + " : " + p.getMessage() + ").");
            sortie.println("La modification a peut-être été appliquée : consultez la réservation (choix 3).");
        }
    }

    private void annuler() {
        String reference = lireNonVide("Référence de la réservation à annuler");
        if (!confirmer("Annuler définitivement " + reference)) {
            sortie.println("Annulation abandonnée.");
            return;
        }
        try {
            comparateur.annuler(reference);
            sortie.println("Réservation annulée.");
        } catch (Refus r) {
            sortie.println("Annulation impossible : " + motif(r));
        } catch (Panne p) {
            sortie.println("Pas de réponse (" + p.nature() + " : " + p.getMessage() + ").");
            sortie.println("L'annulation a peut-être eu lieu : consultez la réservation (choix 3).");
        }
    }

    // ===================================================================================================
    // Affichage
    // ===================================================================================================

    private void afficher(Reservation r) {
        sortie.println("  Référence : " + r.reference());
        sortie.println("  Statut    : " + r.statut());
        sortie.println("  Voyageur  : " + r.client().nom() + " <" + r.client().courriel() + ">");
        sortie.println("  Personnes : " + r.personnes());
        sortie.println("  Offre     : " + r.offreId() + " (agence " + r.agence() + ")");
        sortie.println("  Créée le  : " + r.creeLe());
    }

    private static String prix(BigDecimal p) {
        return String.format(Locale.FRANCE, "%.2f €", p);
    }

    private static String decrire(Incident i) {
        switch (i.nature()) {
            case INJOIGNABLE: return "agence " + i.agence() + " : injoignable (" + i.detail() + ")";
            case LENT: return "agence " + i.agence() + " : trop lente (" + i.detail() + ")";
            case ERREUR_AGENCE: return "agence " + i.agence() + " : en erreur (" + i.detail() + ")";
            case AMONT_INDISPONIBLE: return "agence " + i.agence() + " : ses hôtels ne répondent pas (" + i.detail() + ")";
            case RESULTAT_PARTIEL: return "agence " + i.agence() + " : résultat partiel, " + i.detail();
            default: return "agence " + i.agence() + " : réponse inattendue (" + i.detail() + ")";
        }
    }

    /** Le motif d'un refus, dit sans aucun code de statut. */
    private static String motif(Refus r) {
        switch (r.raison()) {
            case INTROUVABLE: return "introuvable (" + r.getMessage() + ")";
            case CONFLIT: return "conflit avec l'état actuel (" + r.getMessage() + ")";
            case VERSION_PERIMEE: return "la réservation a changé depuis votre lecture ; relisez-la (" + r.getMessage() + ")";
            case CONDITION_MANQUANTE: return "version de référence manquante (" + r.getMessage() + ")";
            default: return "données refusées (" + r.getMessage() + ")";
        }
    }

    // ===================================================================================================
    // Saisie
    // ===================================================================================================

    private String lire(String invite) {
        sortie.print(invite + " : ");
        sortie.flush();
        try {
            String ligne = entree.readLine();
            if (ligne == null) {
                throw new FinDeLEntree();
            }
            return ligne.trim();
        } catch (IOException e) {
            throw new FinDeLEntree();
        }
    }

    private String lireNonVide(String invite) {
        while (true) {
            String s = lire(invite);
            if (!s.isBlank()) {
                return s;
            }
            sortie.println("Ce champ est obligatoire.");
        }
    }

    private LocalDate lireDate(String invite) {
        while (true) {
            String s = lire(invite);
            if (s.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                sortie.println("Date invalide : écrivez AAAA-MM-JJ (par exemple 2027-01-04).");
            }
        }
    }

    private int lireEntier(String invite, int defaut) {
        while (true) {
            String s = lire(invite);
            if (s.isBlank()) {
                return defaut;
            }
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                sortie.println("Entrez un nombre entier.");
            }
        }
    }

    private boolean confirmer(String question) {
        String s = lire(question + " ? (o/n)").toLowerCase(Locale.ROOT);
        return s.equals("o") || s.equals("oui");
    }
}
