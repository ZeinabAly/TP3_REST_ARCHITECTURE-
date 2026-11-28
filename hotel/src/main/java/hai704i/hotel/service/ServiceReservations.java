package hai704i.hotel.service;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.domaine.StatutReservation;
import hai704i.hotel.service.Fautes.*;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;

/**
 Ce service centralise la logique métier de réservation de façon totalement indépendante de Spring,
 du réseau et de la base de données, en interagissant uniquement via des interfaces de dépôt et des
 exceptions métier (Fautes). Pour éviter les doubles réservations simultanées, il garantit l'atomicité
 de l'opération "vérifier et réserver" grâce à un verrou local maintenu jusqu'au commit en base
 (un verrou optimiste en base serait requis en cas d'instances multiples)
 */
@Service
public class ServiceReservations {

    private final OffreDepot offres;
    private final ReservationDepot reservations;
    private final Clock horloge;
    private final GenerateurId ids;
    private final Object verrou = new Object();

    ServiceReservations(OffreDepot offres, ReservationDepot reservations, Clock horloge, GenerateurId ids) {
        this.offres = offres;
        this.reservations = reservations;
        this.horloge = horloge;
        this.ids = ids;
    }

    /** Ce que rend la création : la réservation et s'il s'agit d'un REJEU (rien n'a été créé) */
    public record Creation(Reservation reservation, boolean rejeu) { }

    /**
     Création. L'idempotence de POST n'est pas une propriété qu'il possède : on la construit
     Une clé fournie par l'agence est conservée avec la réservation ; la même clé, avec la
     même demande, rend la MÊME réservation sans consommer l'offre une seconde fois
     */
    public Creation creer(String agenceId, String offreId, Client client, int personnes, String cle) {
        String empreinte = empreinte(offreId, client, personnes);
        boolean avecCle = cle != null && !cle.isBlank();
        synchronized (verrou) {
            if (avecCle) {
                Optional<Reservation> existante = reservations.parCle(agenceId, cle);
                if (existante.isPresent()) {
                    if (!existante.get().empreinte().equals(empreinte)) {
                        throw new CleIdempotenceReutilisee();
                    }
                    return new Creation(existante.get(), true);
                }
            }
            Offre offre = offres.parId(offreId).orElseThrow(() -> new OffreReferenceeInconnue(offreId));
            if (!offre.disponible()) {
                throw new OffreIndisponible(offreId);
            }
            if (personnes > offre.capacite()) {
                throw new CapaciteDepassee(personnes, offre.capacite());
            }
            Reservation nouvelle = new Reservation(ids.suivant(), offreId, agenceId, client, personnes,
                    StatutReservation.CONFIRMEE, horloge.instant(), 1, avecCle ? cle : null, empreinte);
            reservations.enregistrerAvecOffre(nouvelle, offre.prise());
            return new Creation(nouvelle, false);
        }
    }

    /** Lecture : 404 si inconnue, 403 si elle appartient à une autre agence */
    public Reservation lire(String agenceId, String id) {
        return chargerPourAgence(agenceId, id);
    }

    /**
     Remplacement (PUT) des champs modifiables, SOUS CONDITION : l'ETag lu doit être celui
     d'aujourd'hui. Sans condition (428) ou avec une condition périmée (412), on refuse
     plutôt que d'écraser en silence le travail d'un autre
     */
    public Reservation remplacer(String agenceId, String id, Client client, int personnes, String ifMatch) {
        synchronized (verrou) {
            Reservation actuelle = chargerPourAgence(agenceId, id);
            verifierVersion(actuelle, ifMatch);
            if (actuelle.estAnnulee()) {
                throw new ReservationDejaAnnulee(id);
            }
            Offre offre = offres.parId(actuelle.offreId())
                    .orElseThrow(() -> new IllegalStateException("offre disparue : " + actuelle.offreId()));
            if (personnes > offre.capacite()) {
                throw new CapaciteDepassee(personnes, offre.capacite());
            }
            return reservations.enregistrer(actuelle.modifiee(client, personnes));
        }
    }

    /**
     Annulation LOGIQUE : la réservation passe à ANNULEE et reste lisible ; l'offre
     redevient disponible. L'effet visé ("cette réservation n'est plus active") est le même
     qu'on appelle une ou dix fois : DELETE est idempotent. Cela ne veut pas dire que toutes
     les réponses portent le même code : la 1re rend 204, les suivantes 409
     */
    public void annuler(String agenceId, String id) {
        synchronized (verrou) {
            Reservation actuelle = chargerPourAgence(agenceId, id);
            if (actuelle.estAnnulee()) {
                throw new ReservationDejaAnnulee(id);
            }
            Offre offre = offres.parId(actuelle.offreId())
                    .orElseThrow(() -> new IllegalStateException("offre disparue : " + actuelle.offreId()));
            reservations.enregistrerAvecOffre(actuelle.annulee(), offre.liberee());
        }
    }

    public long compter() {
        return reservations.compter();
    }

    private Reservation chargerPourAgence(String agenceId, String id) {
        Reservation r = reservations.parId(id).orElseThrow(() -> new ReservationIntrouvable(id));
        if (!r.agenceId().equals(agenceId)) {
            throw new AccesInterdit("cette réservation appartient à une autre agence");
        }
        return r;
    }

    private static void verifierVersion(Reservation actuelle, String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PreconditionRequise("en-tête If-Match obligatoire pour modifier une réservation");
        }
        if (ifMatch.trim().equals("*")) {
            return;
        }
        String attendu = ifMatch.replace("W/", "").replace("\"", "").trim();
        if (!attendu.equals(String.valueOf(actuelle.version()))) {
            throw new PreconditionEchouee("la réservation a changé depuis la version " + attendu
                    + " (version actuelle : " + actuelle.version() + ")");
        }
    }

    /** Résumé stable de la demande : sert à distinguer un rejeu d'une clé réutilisée à tort*/
    static String empreinte(String offreId, Client client, int personnes) {
        String brut = offreId + "|" + client.nom().trim() + "|" + client.courriel().trim().toLowerCase()
                + "|" + personnes;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(brut.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
