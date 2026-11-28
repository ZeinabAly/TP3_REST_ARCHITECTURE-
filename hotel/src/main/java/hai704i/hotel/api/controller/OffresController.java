package hai704i.hotel.api.controller;

import hai704i.hotel.api.vue.LienVue;
import hai704i.hotel.api.vue.OffreVue;
import hai704i.hotel.api.vue.PageVue;
import hai704i.hotel.domaine.InfoHotel;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.service.Fautes.RequeteInvalide;
import hai704i.hotel.service.Photos;
import hai704i.hotel.service.ServiceOffres;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 Les offres : lecture seule.

 <p>Le contrôleur ne contient AUCUNE règle métier : il traduit HTTP en appel de service,
 puis le résultat en réponse HTTP (statut, en-têtes, représentation).

 */
// [Bonus C - OpenAPI] Regroupement des opérations publiques du catalogue sous le tag Swagger "Offres".
@Tag(name = "Offres", description = "Catalogue public des offres et photos de chambres de l'hôtel")
@RestController
@RequestMapping("/api/v1/offres")
public class OffresController {

    private final ServiceOffres service;
    private final Photos photos;
    private final InfoHotel hotel;

    OffresController(ServiceOffres service, Photos photos, InfoHotel hotel) {
        this.service = service;
        this.photos = photos;
        this.hotel = hotel;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    // [Bonus C - OpenAPI] Documentation de la recherche paginée et filtrée.
    @Operation(summary = "Lister et filtrer les offres", description = "Retourne une page d'offres disponibles selon la ville, les dates et la capacité.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page d'offres retournée"),
            @ApiResponse(responseCode = "400", description = "Paramètres de pagination ou de dates invalides")
    })
    @GetMapping
    public PageVue<OffreVue> lister(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(defaultValue = "1") int personnes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {

        if (page < 0 || taille < 1 || taille > 100) {
            throw new RequeteInvalide("page doit être >= 0 et taille comprise entre 1 et 100");
        }
        List<Offre> trouvees = service.chercher(ville, du, au, personnes);
        String base = base();
        int debut = (int) Math.min((long) page * taille, trouvees.size());
        int fin = Math.min(debut + taille, trouvees.size());
        List<OffreVue> vues = trouvees.subList(debut, fin).stream()
                .map(o -> OffreVue.depuis(o, hotel, base))
                .toList();
        return new PageVue<>(vues, page, taille, trouvees.size(),
                Map.of("self", new LienVue(base + "/api/v1/offres")));
    }

    @Operation(summary = "Consulter une offre par identifiant", description = "Retourne le détail d'une offre avec son ETag et Cache-Control: no-cache.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail de l'offre"),
            @ApiResponse(responseCode = "304", description = "Offre non modifiée (ETag If-None-Match valide)"),
            @ApiResponse(responseCode = "404", description = "Offre inconnue")
    })
    @GetMapping("/{id}")
    public ResponseEntity<OffreVue> une(@PathVariable String id) {
        Offre o = service.parId(id);
        // [Bonus D - Cache] no-cache impose au client de revalider systématiquement l'ETag auprès du serveur
        // (via If-None-Match) avant d'utiliser sa copie en cache, car la disponibilité peut changer à tout instant.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .eTag("\"" + o.version() + "\"")
                .body(OffreVue.depuis(o, hotel, base()));
    }

    @Operation(summary = "Télécharger la photo d'une chambre", description = "Renvoie l'image JPEG associée à la chambre de l'offre.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image JPEG renvoyée"),
            @ApiResponse(responseCode = "304", description = "Image non modifiée (ETag valide)"),
            @ApiResponse(responseCode = "404", description = "Offre inconnue"),
            @ApiResponse(responseCode = "406", description = "Format demandé incompatible (seul image/jpeg est supporté)")
    })
    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        Offre o = service.parId(id);
        Photos.Photo photo = photos.deLaChambre(o.numeroChambre());
        // [Bonus D - Cache] La photo étant quasi immuable et volumineuse, on autorise sa mise en cache
        // publique (navigateur et proxys) pendant 24h sans revalidation réseau obligatoire.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .contentType(MediaType.IMAGE_JPEG)
                .contentLength(photo.octets().length)
                .eTag(photo.etag())
                .body(photo.octets());
    }
}
