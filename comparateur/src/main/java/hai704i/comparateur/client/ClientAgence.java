package hai704i.comparateur.client;

import hai704i.comparateur.client.VuesAgence.*;
import hai704i.comparateur.service.ErreurAgence;
import hai704i.comparateur.service.ErreurAgence.Raison;
import hai704i.comparateur.service.Modele.*;
import hai704i.comparateur.service.PasserelleAgence;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpMethod;


import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 Le client REST d'UNE agence : la réalisation HTTP de PasserelleAgence
 */
public class ClientAgence implements PasserelleAgence {

    private final RestClient client;

    public ClientAgence(RestClient.Builder builder, String base, Duration delai) {
        this.client = builder.clone()
                .baseUrl(base)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect()
                        .build(HttpClientSettings.defaults().withTimeouts(delai, delai)))
                .build();
    }

    @Override
    public RechercheAgence rechercher(Critere c) {
        PageOffres page = appeler(() -> client.get()
                .uri(u -> u.path("/api/v1/offres")
                        .queryParamIfPresent("ville", Optional.ofNullable(c.ville()))
                        .queryParamIfPresent("du", Optional.ofNullable(c.du()))
                        .queryParamIfPresent("au", Optional.ofNullable(c.au()))
                        .queryParam("personnes", c.personnes())
                        .build())
                .retrieve()
                .body(PageOffres.class));
        List<OffreAgence> offres = page.elements().stream().map(ClientAgence::versOffre).toList();
        List<String> incidents = page.incidents() == null ? List.of()
                : page.incidents().stream().map(ClientAgence::decrire).toList();
        return new RechercheAgence(offres, incidents);
    }

    @Override
    public OffreAgence offre(String idOffre) {
        OffreVue vue = appeler(() -> client.get()
                .uri("/api/v1/offres/{id}", idOffre)
                .retrieve()
                .body(OffreVue.class));
        return versOffre(vue);
    }

    @Override
    public Photo photo(String idOffre) {
        var reponse = appeler(() -> client.get()
                .uri("/api/v1/offres/{id}/photo", idOffre)
                .accept(MediaType.IMAGE_JPEG)
                .retrieve()
                .toEntity(byte[].class));
        MediaType type = reponse.getHeaders().getContentType();
        return new Photo(reponse.getBody(), type == null ? "image/jpeg" : type.toString(),
                reponse.getHeaders().getETag());
    }

    @Override
    public EcritureAgence reserver(String idOffre, Client c, int personnes, String cle) {
        var reponse = appeler(() -> client.post()
                .uri("/api/v1/reservations")
                .headers(h -> {
                    if (cle != null && !cle.isBlank()) {
                        h.set("Idempotency-Key", cle);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DemandeReservation(idOffre, new ClientVue(c.nom(), c.courriel()), personnes))
                .retrieve()
                .toEntity(ReservationVue.class));
        // 201 = créée ; 200 = l'agence (donc l'hôtel) a reconnu la clé : rien n'a été créé de plus.
        boolean rejeu = reponse.getStatusCode().value() == 200;
        return new EcritureAgence(versReservation(reponse.getBody()), rejeu, reponse.getHeaders().getETag());
    }

    @Override
    public LectureAgence lire(String idReservation) {
        var reponse = appeler(() -> client.get()
                .uri("/api/v1/reservations/{id}", idReservation)
                .retrieve()
                .toEntity(ReservationVue.class));
        ReservationVue vue = reponse.getBody();
        // [Bonus E - Hypermédia] Extraction des relations d'action (tout lien autre que "self" et "offre").
        Set<String> actions = vue.liens() == null ? Set.of()
                : vue.liens().keySet().stream()
                .filter(k -> !k.equals("self") && !k.equals("offre"))
                .collect(Collectors.toUnmodifiableSet());
        return new LectureAgence(versReservation(vue), reponse.getHeaders().getETag(), actions);
    }

    // [Bonus E - Hypermédia] Suit dynamiquement un lien d'action exposé par la ressource réservation
    private Lien suivre(String idReservation, String relation) {
        ReservationVue vue = appeler(() -> client.get()
                .uri("/api/v1/reservations/{id}", idReservation)
                .retrieve()
                .body(ReservationVue.class));
        Lien lien = vue.liens() == null ? null : vue.liens().get(relation);
        if (lien == null || lien.href() == null || lien.href().isBlank()) {
            throw new ErreurAgence.Refus(Raison.CONFLIT,
                    "action « " + relation + " » non disponible pour cette réservation (statut : " + vue.statut() + ")");
        }
        return lien;
    }


    @Override
    public EcritureAgence modifier(String idReservation, Client c, int personnes, String etag) {
        // [Bonus E - Hypermédia] Découverte de l'URI et de la méthode via le lien "modifier".
        Lien lien = suivre(idReservation, "modifier");
        HttpMethod methode = lien.methode() == null ? HttpMethod.PUT : HttpMethod.valueOf(lien.methode());
        var reponse = appeler(() -> client.method(methode)
                .uri(URI.create(lien.href()))
                .headers(h -> {
                    if (etag != null && !etag.isBlank()) {
                        h.set(HttpHeaders.IF_MATCH, etag);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(new Modification(new ClientVue(c.nom(), c.courriel()), personnes))
                .retrieve()
                .toEntity(ReservationVue.class));
        return new EcritureAgence(versReservation(reponse.getBody()), false, reponse.getHeaders().getETag());
    }

    @Override
    public void annuler(String idReservation) {
        // [Bonus E - Hypermédia] Découverte de l'URI et de la méthode via le lien "annuler".
        Lien lien = suivre(idReservation, "annuler");
        HttpMethod methode = lien.methode() == null ? HttpMethod.DELETE : HttpMethod.valueOf(lien.methode());
        appeler(() -> client.method(methode)
                .uri(URI.create(lien.href()))
                .retrieve()
                .toBodilessEntity());
    }

    // ---- traduction des échecs : interceptions des exceptions de Spring  ---------------------

    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            throw traduire(e);
        } catch (ResourceAccessException e) {
            throw traduireTransport(e);
        } catch (RestClientException e) {
            throw new ErreurAgence.Panne(Nature.REPONSE_INATTENDUE,
                    "réponse de l'agence illisible : " + e.getMostSpecificCause().getClass().getSimpleName(), e);
        }
    }

    /**
     Statut HTTP -> vocabulaire du comparateur.
     */
    private static RuntimeException traduire(RestClientResponseException e) {
        int statut = e.getStatusCode().value();
        String detail = detail(e);
        switch (statut) {
            case 404: return new ErreurAgence.Refus(Raison.INTROUVABLE, detail);
            case 409: return new ErreurAgence.Refus(Raison.CONFLIT, detail);
            case 412: return new ErreurAgence.Refus(Raison.VERSION_PERIMEE, detail);
            case 428: return new ErreurAgence.Refus(Raison.CONDITION_MANQUANTE, detail);
            case 400:
            case 422: return new ErreurAgence.Refus(Raison.DONNEES_REFUSEES, detail);
            case 502:
            case 504: return new ErreurAgence.Panne(Nature.AMONT_INDISPONIBLE, detail, e);
            default:
                if (statut >= 500) {
                    return new ErreurAgence.Panne(Nature.ERREUR_AGENCE, "l'agence a répondu " + statut + " : " + detail, e);
                }
                return new ErreurAgence.Panne(Nature.REPONSE_INATTENDUE, "l'agence a répondu " + statut + " : " + detail, e);
        }
    }

    private static String detail(RestClientResponseException e) {
        try {
            ProblemDetail p = e.getResponseBodyAs(ProblemDetail.class);
            if (p != null && p.getDetail() != null) {
                return p.getDetail();
            }
        } catch (RuntimeException illisible) {
            // un corps qui n'est pas du problem+json : on se rabat sur le statut
        }
        return e.getStatusText().isBlank() ? "(sans détail)" : e.getStatusText();
    }

    /** Délai dépassé et port fermé remontent par la même exception de Spring : on distingue par la CAUSE. */
    private static RuntimeException traduireTransport(ResourceAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
            return new ErreurAgence.Panne(Nature.LENT, "délai d'attente dépassé", e);
        }
        String message = cause.getMessage();
        String detail = (message == null || message.isBlank()) ? cause.getClass().getSimpleName() : message;
        return new ErreurAgence.Panne(Nature.INJOIGNABLE, detail, e);
    }

    // ---- représentation de l'agence -> vocabulaire du comparateur ------------------------------------------------------

    private static String decrire(IncidentVue i) {
        return "hôtel « " + i.hotel() + " » : " + i.nature() + (i.detail() == null ? "" : " (" + i.detail() + ")");
    }

    private static OffreAgence versOffre(OffreVue v) {
        return new OffreAgence(v.id(), v.hotel().nom(), v.hotel().ville(), v.hotel().etoiles(), v.chambre().numero(),
                v.chambre().capacite(), v.dateDebut(), v.dateFin(), v.nuits(), v.prix().montant(), v.disponible());
    }

    private static ReservationAgence versReservation(ReservationVue v) {
        return new ReservationAgence(v.id(), v.offreId(), new Client(v.client().nom(), v.client().courriel()),
                v.personnes(), v.statut(), v.creeLe());
    }
}
