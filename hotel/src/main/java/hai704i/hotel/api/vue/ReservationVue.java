package hai704i.hotel.api.vue;

import hai704i.hotel.domaine.Reservation;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * La REPRÉSENTATION d'une réservation.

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
        String self = base + "/api/v1/reservations/" + r.id();

        /** [Bonus E - Hypermédia] Exposition conditionnelle des actions d'état :
        'modifier' (PUT) et 'annuler' (DELETE) ne sont proposés que si la réservation n'est pas annulée. */

        Map<String, LienVue> liens = new LinkedHashMap<>();
        liens.put("self", new LienVue(self));
        liens.put("offre", new LienVue(base + "/api/v1/offres/" + r.offreId()));
        if (!r.estAnnulee()) {
            liens.put("modifier", new LienVue(self, "PUT"));
            liens.put("annuler", new LienVue(self, "DELETE"));
        }
        return new ReservationVue(r.id(), r.offreId(),
                new ClientVue(r.client().nom(), r.client().courriel()),
                r.personnes(), r.statut().name(), r.creeLe(),
                Collections.unmodifiableMap(liens));
    }
}
