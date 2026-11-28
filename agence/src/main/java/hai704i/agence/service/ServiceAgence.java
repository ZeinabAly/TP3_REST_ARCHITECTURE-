package hai704i.agence.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

import hai704i.agence.service.FautesAgence.AmontIndisponible;
import hai704i.agence.service.FautesAgence.OffreInconnue;
import hai704i.agence.service.FautesAgence.RefusMetier;
import hai704i.agence.service.FautesAgence.RequeteInvalide;
import hai704i.agence.service.FautesAgence.ReservationInconnue;
import hai704i.agence.service.Modele.Client;
import hai704i.agence.service.Modele.Critere;
import hai704i.agence.service.Modele.Ecriture;
import hai704i.agence.service.Modele.EcritureHotel;
import hai704i.agence.service.Modele.Incident;
import hai704i.agence.service.Modele.Lecture;
import hai704i.agence.service.Modele.LectureHotel;
import hai704i.agence.service.Modele.Nature;
import hai704i.agence.service.Modele.OffreAgence;
import hai704i.agence.service.Modele.OffreHotel;
import hai704i.agence.service.Modele.Photo;
import hai704i.agence.service.Modele.Recherche;
import hai704i.agence.service.Modele.ReservationAgence;
import hai704i.agence.service.Modele.ReservationHotel;

/**
 Le coeur de l'agence : COMPOSER plusieurs hôtels, appliquer sa marge, survivre à leurs défaillances.
 */
public class ServiceAgence {

    private static final Logger JOURNAL = Logger.getLogger(ServiceAgence.class.getName());

    private final Map<String, PasserelleHotel> hotels = new LinkedHashMap<>();
    private final BigDecimal coefficient;
    private final Executor executeur;

    /**
     * @param hotels passerelles, par code d'hôtel (l'ordre de la configuration est conservé)
     * @param margePourcent marge de CETTE agence, en pourcentage (12 = +12 %)
     */
    public ServiceAgence(Map<String, PasserelleHotel> hotels, BigDecimal margePourcent, Executor executeur) {
        hotels.forEach((code, passerelle) -> {
            if (code == null || code.isBlank() || code.contains(":")) {
                throw new IllegalArgumentException("code d'hôtel invalide (vide ou contenant ':') : " + code);
            }
            this.hotels.put(code, passerelle);
        });
        this.coefficient = BigDecimal.ONE.add(margePourcent.movePointLeft(2));
        this.executeur = executeur;
    }

    // ===================================================================================================
    // Lecture
    // ===================================================================================================

    /** Ce que rend UN hôtel : ses offres, ou l'incident qui l'en a empêché (jamais les deux). */
    private record Reponse(List<OffreAgence> offres, Incident incident) { }

    public Recherche rechercher(Critere critere) {
        if (critere.personnes() < 1) {
            throw new RequeteInvalide("personnes : doit être au moins 1");
        }
        if (critere.du() != null && critere.au() != null && !critere.du().isBefore(critere.au())) {
            throw new RequeteInvalide("du doit être strictement avant au");
        }
        List<CompletableFuture<Reponse>> envoyees = new ArrayList<>();
        hotels.forEach((code, passerelle) ->
                envoyees.add(CompletableFuture.supplyAsync(() -> interroger(code, passerelle, critere), executeur)));

        List<OffreAgence> offres = new ArrayList<>();
        List<Incident> incidents = new ArrayList<>();
        for (CompletableFuture<Reponse> envoyee : envoyees) {
            Reponse reponse = envoyee.join();
            if (reponse.incident() != null) {
                incidents.add(reponse.incident());
            } else {
                offres.addAll(reponse.offres());
            }
        }
        if (!hotels.isEmpty() && incidents.size() == hotels.size()) {
            // Personne n'a répondu : ici seulement, l'erreur est globale, et elle dit « en amont ».
            throw new AmontIndisponible(incidents);
        }
        offres.sort(Comparator.comparing(OffreAgence::prix).thenComparing(OffreAgence::id));
        return new Recherche(List.copyOf(offres), List.copyOf(incidents));
    }

    /** Interroge UN hôtel */
    private Reponse interroger(String code, PasserelleHotel passerelle, Critere critere) {
        try {
            List<OffreAgence> offres = passerelle.rechercher(critere).stream()
                    .map(o -> versAgence(code, o))
                    .toList();
            return new Reponse(offres, null);
        } catch (ErreurHotel.Panne e) {
            JOURNAL.warning("hôtel « " + code + " » : " + e.nature() + " (" + e.getMessage() + ")");
            return new Reponse(List.of(), new Incident(code, e.nature(), e.getMessage()));
        } catch (ErreurHotel.Refus e) {
            JOURNAL.warning("hôtel « " + code + " » a refusé la recherche : " + e.getMessage());
            return new Reponse(List.of(), new Incident(code, Nature.REPONSE_INATTENDUE, e.getMessage()));
        } catch (RuntimeException e) {
            // Un défaut imprévu chez UN hôtel (réponse illisible...) ne doit pas faire perdre les autres.
            JOURNAL.log(Level.WARNING, "hôtel « " + code + " » : défaut imprévu", e);
            return new Reponse(List.of(), new Incident(code, Nature.REPONSE_INATTENDUE,
                    e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " : " + e.getMessage())));
        }
    }

    public OffreAgence offre(String id) {
        Cible cible = cibler(id, () -> new OffreInconnue(id));
        return appeler(cible, () -> versAgence(cible.hotel(), cible.passerelle().offre(cible.local())),
                () -> new OffreInconnue(id));
    }

    public Photo photo(String id) {
        Cible cible = cibler(id, () -> new OffreInconnue(id));
        return appeler(cible, () -> cible.passerelle().photo(cible.local()), () -> new OffreInconnue(id));
    }

    // ===================================================================================================
    // Écriture
    // ===================================================================================================

    /** La clé d'idempotence est transmise TELLE QUELLE à l'hôtel (rejeu) */
    public Ecriture reserver(String idOffre, Client client, int personnes, String cle) {
        Cible cible = cibler(idOffre, () -> new OffreInconnue(idOffre));
        EcritureHotel e = appeler(cible,
                () -> cible.passerelle().reserver(cible.local(), client, personnes, cle),
                () -> new OffreInconnue(idOffre));
        return new Ecriture(versAgence(cible.hotel(), e.reservation()), e.rejeu(), e.etag());
    }

    public Lecture lire(String id) {
        Cible cible = cibler(id, () -> new ReservationInconnue(id));
        LectureHotel l = appeler(cible, () -> cible.passerelle().lire(cible.local()),
                () -> new ReservationInconnue(id));
        return new Lecture(versAgence(cible.hotel(), l.reservation()), l.etag());
    }

    /** La condition If-Match est relayée à l'hôtel : c'est lui qui détient la version et tranche. */
    public Ecriture modifier(String id, Client client, int personnes, String etag) {
        Cible cible = cibler(id, () -> new ReservationInconnue(id));
        EcritureHotel e = appeler(cible, () -> cible.passerelle().modifier(cible.local(), client, personnes, etag),
                () -> new ReservationInconnue(id));
        return new Ecriture(versAgence(cible.hotel(), e.reservation()), e.rejeu(), e.etag());
    }

    public void annuler(String id) {
        Cible cible = cibler(id, () -> new ReservationInconnue(id));
        appeler(cible, () -> {
            cible.passerelle().annuler(cible.local());
            return null;
        }, () -> new ReservationInconnue(id));
    }

    // ===================================================================================================
    // Traduction
    // ===================================================================================================

    private record Cible(String hotel, PasserelleHotel passerelle, String local) { }

    /** Décode « soleil:O-1001 ». Un hôtel inconnu et un identifiant mal formé donnent la même réponse */
    private Cible cibler(String idAgence, java.util.function.Supplier<RuntimeException> inconnu) {
        int deuxPoints = idAgence == null ? -1 : idAgence.indexOf(':');
        if (deuxPoints <= 0 || deuxPoints == idAgence.length() - 1) {
            throw inconnu.get();
        }
        String code = idAgence.substring(0, deuxPoints);
        PasserelleHotel passerelle = hotels.get(code);
        if (passerelle == null) {
            throw inconnu.get();
        }
        return new Cible(code, passerelle, idAgence.substring(deuxPoints + 1));
    }

    /**
      Le seul endroit où un échec d'hôtel devient un échec d'agence :
     Ex:
        404 de l'hôtel : la ressource n'existe pas → inconnu ;</li>
        403 de l'hôtel : elle existe mais n'est pas à NOUS (réservation d'une autre agence) → même réponse
            que "inconnue" : on ne confirme pas à un tiers l'existence d'une réservation qui n'est pas la sienne ;</li>
     */
    private <T> T appeler(Cible cible, java.util.function.Supplier<T> appel,
                          java.util.function.Supplier<RuntimeException> inconnu) {
        try {
            return appel.get();
        } catch (ErreurHotel.Refus r) {
            switch (r.statut()) {
                case 404:
                case 403:
                    throw inconnu.get();
                case 409:
                case 412:
                case 422:
                case 428:
                    throw new RefusMetier(r.statut(), cible.hotel(), r.detail());
                default:
                    throw new AmontIndisponible(List.of(new Incident(cible.hotel(), Nature.REPONSE_INATTENDUE,
                            "l'hôtel a refusé la requête de l'agence (" + r.statut() + ") : " + r.detail())));
            }
        } catch (ErreurHotel.Panne p) {
            throw new AmontIndisponible(List.of(new Incident(cible.hotel(), p.nature(), p.getMessage())));
        }
    }

    // ===================================================================================================
    // Passage hôtel -> agence : identifiants uniques, prix marge incluse
    // ===================================================================================================

    BigDecimal prixAgence(BigDecimal prixHotel) {
        return prixHotel.multiply(coefficient).setScale(2, RoundingMode.HALF_UP);
    }

    private OffreAgence versAgence(String code, OffreHotel o) {
        return new OffreAgence(code + ":" + o.id(), o.hotelNom(), o.ville(), o.etoiles(), o.chambre(), o.capacite(),
                o.debut(), o.fin(), o.nuits(), prixAgence(o.prix()), o.disponible());
    }

    private ReservationAgence versAgence(String code, ReservationHotel r) {
        return new ReservationAgence(code + ":" + r.id(), code + ":" + r.offreId(), r.client(), r.personnes(),
                r.statut(), r.creeLe());
    }
}
