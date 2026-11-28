package hai704i.comparateur.service;

import hai704i.comparateur.service.ErreurAgence.AucuneAgence;
import hai704i.comparateur.service.ErreurAgence.Panne;
import hai704i.comparateur.service.ErreurAgence.Raison;
import hai704i.comparateur.service.ErreurAgence.Refus;
import hai704i.comparateur.service.Modele.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.logging.Logger;

/**
 * Le coeur du comparateur : interroger PLUSIEURS agences, regrouper leurs offres par chambre, les classer.
 */
public class Comparateur {

    private static final Logger JOURNAL = Logger.getLogger(Comparateur.class.getName());

    private final Map<String, PasserelleAgence> agences = new LinkedHashMap<>();
    private final Executor executeur;

    public Comparateur(Map<String, PasserelleAgence> agences, Executor executeur) {
        agences.forEach((code, passerelle) -> {
            if (code == null || code.isBlank() || code.contains("/")) {
                throw new IllegalArgumentException("code d'agence invalide (vide ou contenant '/') : " + code);
            }
            this.agences.put(code, passerelle);
        });
        this.executeur = executeur;
    }

    public List<String> agences() {
        return List.copyOf(agences.keySet());
    }

    // ===================================================================================================
    // Comparer
    // ===================================================================================================

    private record Reponse(String agence, RechercheAgence recherche, Incident incident) { }

    public Comparaison comparer(Critere critere) {
        List<CompletableFuture<Reponse>> envoyees = new ArrayList<>();
        agences.forEach((code, passerelle) ->
                envoyees.add(CompletableFuture.supplyAsync(() -> interroger(code, passerelle, critere), executeur)));

        List<Incident> incidents = new ArrayList<>();
        List<Reponse> reussies = new ArrayList<>();
        for (CompletableFuture<Reponse> envoyee : envoyees) {
            Reponse r = envoyee.join();
            if (r.incident() != null) {
                incidents.add(r.incident());
            } else {
                reussies.add(r);
                if (!r.recherche().incidentsHotels().isEmpty()) {
                    // L'agence a répondu, mais certains de ses hôtels non : ses offres comptent, mais le résultat est incomplet.
                    incidents.add(new Incident(r.agence(), Nature.RESULTAT_PARTIEL,
                            String.join(" ; ", r.recherche().incidentsHotels())));
                }
            }
        }
        if (!agences.isEmpty() && reussies.isEmpty()) {
            throw new AucuneAgence(incidents);
        }
        return new Comparaison(regrouper(reussies), List.copyOf(incidents));
    }

    /** Interroge UNE agence ; le try/catch est dans le traitement de chaque agence, pas autour de la boucle. */
    private Reponse interroger(String code, PasserelleAgence passerelle, Critere critere) {
        try {
            return new Reponse(code, passerelle.rechercher(critere), null);
        } catch (Panne e) {
            JOURNAL.warning("agence « " + code + " » : " + e.nature() + " (" + e.getMessage() + ")");
            return new Reponse(code, null, new Incident(code, e.nature(), e.getMessage()));
        } catch (Refus e) {
            JOURNAL.warning("agence « " + code + " » a refusé la recherche : " + e.getMessage());
            return new Reponse(code, null, new Incident(code, Nature.REPONSE_INATTENDUE, e.getMessage()));
        } catch (RuntimeException e) {
            JOURNAL.warning("agence « " + code + " » : défaut imprévu : " + e);
            return new Reponse(code, null, new Incident(code, Nature.REPONSE_INATTENDUE,
                    e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " : " + e.getMessage())));
        }
    }

    /**
      'La même chambre' = même hôtel (nom et ville), même numéro de chambre, même période. L'identifiant d'offre ne
      peut PAS servir de clé : il est propre à chaque agence. Chaque groupe liste le prix de chaque agence, le moins
      cher d'abord ; les groupes sont classés par leur meilleur prix.
     */
    private static List<OffreComparee> regrouper(List<Reponse> reussies) {
        Map<String, List<Proposition>> propositions = new LinkedHashMap<>();
        Map<String, OffreAgence> modeles = new LinkedHashMap<>();
        for (Reponse r : reussies) {
            for (OffreAgence o : r.recherche().offres()) {
                String cle = String.join("|", o.hotelNom(), o.ville(), o.chambre(), o.debut().toString(),
                        o.fin().toString());
                modeles.putIfAbsent(cle, o);
                propositions.computeIfAbsent(cle, k -> new ArrayList<>()).add(new Proposition(r.agence(), o.id(), o.prix()));
            }
        }
        List<OffreComparee> groupes = new ArrayList<>();
        propositions.forEach((cle, liste) -> {
            OffreAgence m = modeles.get(cle);
            liste.sort(Comparator.comparing(Proposition::prix).thenComparing(Proposition::agence));
            groupes.add(new OffreComparee(m.hotelNom(), m.ville(), m.etoiles(), m.chambre(), m.capacite(),
                    m.debut(), m.fin(), m.nuits(), List.copyOf(liste)));
        });
        groupes.sort(Comparator.<OffreComparee, BigDecimal>comparing(g -> g.meilleure().prix())
                .thenComparing(OffreComparee::hotelNom)
                .thenComparing(OffreComparee::debut));
        return List.copyOf(groupes);
    }

    // ===================================================================================================
    // Photo, réservation, consultation
    // ===================================================================================================

    /** Relit l'offre auprès de l'agence de la proposition : c'est le prix et la disponibilité d'AUJOURD'HUI */
    public OffreAgence consulter(Proposition p) {
        return passerelle(p.agence()).offre(p.offreId());
    }

    public Photo photo(Proposition p) {
        return passerelle(p.agence()).photo(p.offreId());
    }

    /**
      Réserve auprès de l'agence de la proposition choisie. La clé d'idempotence est fournie par l'APPELANT : c'est lui
      qui décide si c'est une nouvelle tentative (nouvelle clé) ou un rejeu après une réponse perdue (MÊME clé)
     */
    public Ecriture reserver(Proposition p, Client client, int personnes, String cle) {
        EcritureAgence e = passerelle(p.agence()).reserver(p.offreId(), client, personnes, cle);
        return new Ecriture(versReservation(p.agence(), e.reservation()), e.rejeu(), e.etag());
    }

    /** La référence « AG-01/soleil:R-3F9A12BC » dit à quelle agence s'adresser. */
    public Lecture retrouver(String reference) {
        Cible c = decoder(reference);
        LectureAgence l = c.passerelle().lire(c.id());
        // [Bonus E - Hypermédia] Transmission des actions autorisées reçues de l'agence.
        return new Lecture(versReservation(c.agence(), l.reservation()), l.etag(), l.actions());
    }


    public Ecriture modifier(String reference, Client client, int personnes, String etag) {
        Cible c = decoder(reference);
        EcritureAgence e = c.passerelle().modifier(c.id(), client, personnes, etag);
        return new Ecriture(versReservation(c.agence(), e.reservation()), e.rejeu(), e.etag());
    }

    public void annuler(String reference) {
        Cible c = decoder(reference);
        c.passerelle().annuler(c.id());
    }

    // ---- aides -------------------------------------------------------------------------------------------------

    private record Cible(String agence, PasserelleAgence passerelle, String id) { }

    private PasserelleAgence passerelle(String agence) {
        PasserelleAgence p = agences.get(agence);
        if (p == null) {
            throw new Refus(Raison.INTROUVABLE, "agence inconnue : " + agence);
        }
        return p;
    }

    private Cible decoder(String reference) {
        int barre = reference == null ? -1 : reference.indexOf('/');
        if (barre <= 0 || barre == reference.length() - 1) {
            throw new Refus(Raison.INTROUVABLE, "référence mal formée (attendu : AGENCE/identifiant) : " + reference);
        }
        String agence = reference.substring(0, barre);
        return new Cible(agence, passerelle(agence), reference.substring(barre + 1));
    }

    private static Reservation versReservation(String agence, ReservationAgence r) {
        return new Reservation(agence + "/" + r.id(), agence, r.offreId(), r.client(), r.personnes(), r.statut(),
                r.creeLe());
    }
}
