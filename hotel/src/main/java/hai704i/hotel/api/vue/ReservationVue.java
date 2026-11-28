package hai704i.hotel.api.vue;

import hai704i.hotel.domaine.Reservation;

import java.time.Instant;
import java.util.Map;

/**
 La REPRÉSENTATION d'une réservation.

 Ne circulent pas : l'identifiant interne de l'agence, la clé d'idempotence (métadonnée
 de la requête, pas de la ressource) et la version (elle voyage dans l'en-tête ETag).
 L'offre est référencée par un lien : c'est une RÉFÉRENCE, pas une inclusion.
 */
public record ReservationVue(String id,
                             String offreId,
                             ClientVue client,
                             int personnes,
                             String statut,
                             Instant creeLe,
                             Map<String, LienVue> liens) {

    public static ReservationVue depuis(Reservation r, String base) {
        return new ReservationVue(r.id(), r.offreId(),
                new ClientVue(r.client().nom(), r.client().courriel()),
                r.personnes(), r.statut().name(), r.creeLe(),
                Map.of("self", new LienVue(base + "/api/v1/reservations/" + r.id()),
                        "offre", new LienVue(base + "/api/v1/offres/" + r.offreId())));
    }
}
