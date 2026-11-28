package hai704i.agence.client;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import hai704i.agence.client.VuesHotel.ClientVue;
import hai704i.agence.client.VuesHotel.DemandeReservation;
import hai704i.agence.client.VuesHotel.Modification;
import hai704i.agence.client.VuesHotel.OffreVue;
import hai704i.agence.client.VuesHotel.PageOffres;
import hai704i.agence.client.VuesHotel.ReservationVue;
import hai704i.agence.service.ErreurHotel;
import hai704i.agence.service.Modele.Client;
import hai704i.agence.service.Modele.Critere;
import hai704i.agence.service.Modele.EcritureHotel;
import hai704i.agence.service.Modele.LectureHotel;
import hai704i.agence.service.Modele.Nature;
import hai704i.agence.service.Modele.OffreHotel;
import hai704i.agence.service.Modele.Photo;
import hai704i.agence.service.Modele.ReservationHotel;
import hai704i.agence.service.PasserelleHotel;

/**
 * Le client REST d'UN hôtel : la réalisation HTTP de PasserelleHotel

  <p>C'est la SEULE classe de l'agence qui connaît @RestClient, les en-têtes HTTP et le format JSON
  de l'hôtel. Le métier n'en importe rien.


  <p>Les délais (connexion et lecture) sont fixés explicitement : un client sans délai attend indéfiniment.
  Aucun {@code Thread.sleep} "pour laisser le temps" au serveur.
 */
public class ClientHotel implements PasserelleHotel {

    private static final int TAILLE_PAGE = 100;

    private final RestClient client;
    private final String agenceId;
    private final String secret;

    /**
     * @param builder  fourni par l'injection (Spring Boot 4 : starter {@code restclient}) ; cloné, jamais modifié
     * @param base     adresse de l'hôtel (configuration, jamais une constante)
     * @param agenceId identifiant que l'agence présente à l'hôtel
     */
    public ClientHotel(RestClient.Builder builder, String base, Duration delai, String agenceId, String secret) {
        this.client = builder.clone()
                .baseUrl(base)
                // Spring Boot 4 : les réglages du client HTTP vivent dans org.springframework.boot.http.client.HttpClientSettings.
                .requestFactory(ClientHttpRequestFactoryBuilder.detect()
                        .build(HttpClientSettings.defaults().withTimeouts(delai, delai)))
                .build();
        this.agenceId = agenceId;
        this.secret = secret;
    }

    // ---- lecture (publique chez l'hôtel : un catalogue) -----------------------------------------------

    @Override
    public List<OffreHotel> rechercher(Critere c) {
        List<OffreHotel> trouvees = new ArrayList<>();
        // L'enveloppe de l'hôtel est paginée : on suit les pages jusqu'au total annoncé.
        for (int page = 0; ; page++) {
            final int numero = page;
            PageOffres lue = appeler(() -> client.get()
                    .uri(u -> u.path("/api/v1/offres")
                            .queryParamIfPresent("ville", Optional.ofNullable(c.ville()))
                            .queryParamIfPresent("du", Optional.ofNullable(c.du()))
                            .queryParamIfPresent("au", Optional.ofNullable(c.au()))
                            .queryParam("personnes", c.personnes())
                            .queryParam("page", numero)
                            .queryParam("taille", TAILLE_PAGE)
                            .build())
                    .retrieve()
                    .body(PageOffres.class));
            if (lue == null || lue.elements() == null || lue.elements().isEmpty()) {
                return trouvees;
            }
            lue.elements().forEach(o -> trouvees.add(versOffre(o)));
            if (trouvees.size() >= lue.total()) {
                return trouvees;
            }
        }
    }

    @Override
    public OffreHotel offre(String idOffre) {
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
                .accept(MediaType.IMAGE_JPEG)          // Accept et Content-Type ne sont pas la même chose
                .retrieve()
                .toEntity(byte[].class));
        MediaType type = reponse.getHeaders().getContentType();
        return new Photo(reponse.getBody(), type == null ? "image/jpeg" : type.toString(),
                reponse.getHeaders().getETag());
    }

    // ---- écriture (authentifiée) ----------------------------------------------------------------------------

    @Override
    public EcritureHotel reserver(String idOffre, Client c, int personnes, String cle) {
        var reponse = appeler(() -> client.post()
                .uri("/api/v1/reservations")
                .headers(this::authentifier)
                .headers(h -> {
                    if (cle != null && !cle.isBlank()) {
                        h.set("Idempotency-Key", cle);   // transmise telle quelle : c'est l'hôtel qui reconnaît le rejeu
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DemandeReservation(idOffre, new ClientVue(c.nom(), c.courriel()), personnes))
                .retrieve()
                .toEntity(ReservationVue.class));
        // 201 = créé ; 200 = l'hôtel a reconnu la clé et n'a rien créé de plus.
        boolean rejeu = reponse.getStatusCode().value() == 200;
        return new EcritureHotel(versReservation(reponse.getBody()), rejeu, reponse.getHeaders().getETag());
    }

    @Override
    public LectureHotel lire(String idReservation) {
        var reponse = appeler(() -> client.get()
                .uri("/api/v1/reservations/{id}", idReservation)
                .headers(this::authentifier)
                .retrieve()
                .toEntity(ReservationVue.class));
        return new LectureHotel(versReservation(reponse.getBody()), reponse.getHeaders().getETag());
    }

    @Override
    public EcritureHotel modifier(String idReservation, Client c, int personnes, String etag) {
        var reponse = appeler(() -> client.put()
                .uri("/api/v1/reservations/{id}", idReservation)
                .headers(this::authentifier)
                .headers(h -> {
                    if (etag != null && !etag.isBlank()) {
                        h.set(HttpHeaders.IF_MATCH, etag);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(new Modification(new ClientVue(c.nom(), c.courriel()), personnes))
                .retrieve()
                .toEntity(ReservationVue.class));
        return new EcritureHotel(versReservation(reponse.getBody()), false, reponse.getHeaders().getETag());
    }

    @Override
    public void annuler(String idReservation) {
        appeler(() -> client.delete()
                .uri("/api/v1/reservations/{id}", idReservation)
                .headers(this::authentifier)
                .retrieve()
                .toBodilessEntity());
    }

    private void authentifier(HttpHeaders entetes) {
        entetes.setBasicAuth(agenceId, secret);
    }

    // ---- traduction des échecs : le seul endroit où les exceptions de Spring sont interceptées -----------------

    /**
      l'hôtel a RÉPONDU 4xx : ErreurHotel.Refus (une décision, dont le corps donne la raison)
      l'hôtel a répondu 5xx : ErreurHotel.Panne de nature ERREUR_HOTEL
      l'hôtel n'a PAS répondu : INJOIGNABLE (rien n'écoute) ou LENT (délai dépassé), qui sont deux incidents
          différents
      réponse illisible : REPONSE_INATTENDUE
     */
    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            throw traduire(e);
        } catch (ResourceAccessException e) {
            throw traduireTransport(e);
        } catch (RestClientException e) {
            throw new ErreurHotel.Panne(Nature.REPONSE_INATTENDUE,
                    "réponse de l'hôtel illisible : " + e.getMostSpecificCause().getClass().getSimpleName(), e);
        }
    }

    private static RuntimeException traduire(RestClientResponseException e) {
        int statut = e.getStatusCode().value();
        String detail = detail(e);
        if (statut >= 500) {
            return new ErreurHotel.Panne(Nature.ERREUR_HOTEL, "l'hôtel a répondu " + statut + " : " + detail, e);
        }
        return new ErreurHotel.Refus(statut, detail);
    }

    /** Le detail du problème RFC 9457 s'il y en a un ; sinon le texte du statut. */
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

    /**
     * Un délai dépassé et un port fermé remontent par la même exception de Spring ResourceAccessException
     */
    private static RuntimeException traduireTransport(ResourceAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        boolean delai = cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException;
        if (delai) {
            return new ErreurHotel.Panne(Nature.LENT, "délai d'attente dépassé", e);
        }
        String message = cause.getMessage();
        // Certaines causes (un refus de connexion) n'ont pas de message : afficher « null » ne renseignerait personne.
        String detail = (message == null || message.isBlank()) ? cause.getClass().getSimpleName() : message;
        return new ErreurHotel.Panne(Nature.INJOIGNABLE, detail, e);
    }

    // ---- représentation de l'hôtel -> vocabulaire de l'agence ----------------------------------------------------------

    private static OffreHotel versOffre(OffreVue v) {
        return new OffreHotel(v.id(), v.hotel().nom(), v.hotel().ville(), v.hotel().etoiles(),
                v.chambre().numero(), v.chambre().capacite(), v.dateDebut(), v.dateFin(), v.nuits(),
                v.prix().montant(), v.disponible());
    }

    private static ReservationHotel versReservation(ReservationVue v) {
        return new ReservationHotel(v.id(), v.offreId(), new Client(v.client().nom(), v.client().courriel()),
                v.personnes(), v.statut(), v.creeLe());
    }
}
