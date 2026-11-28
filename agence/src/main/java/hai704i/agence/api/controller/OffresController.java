package hai704i.agence.api.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import hai704i.agence.api.vue.Vues.IncidentVue;
import hai704i.agence.api.vue.Vues.LienVue;
import hai704i.agence.api.vue.Vues.OffreVue;
import hai704i.agence.api.vue.Vues.PageOffresVue;
import hai704i.agence.service.Modele.Critere;
import hai704i.agence.service.Modele.Photo;
import hai704i.agence.service.Modele.Recherche;
import hai704i.agence.service.ServiceAgence;

// [Bonus C - OpenAPI] Regroupement des opérations d'offres sous le tag Swagger "Offres".
@Tag(name = "Offres", description = "Recherche et consultation des offres hôtelières agrégées (marge incluse)")
@RestController
@RequestMapping("/api/v1/offres")
public class OffresController {

    private final ServiceAgence agence;

    OffresController(ServiceAgence agence) {
        this.agence = agence;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    // [Bonus C - OpenAPI] Documentation des codes de retour possibles pour la recherche multi-hôtels.
    @Operation(summary = "Rechercher des offres", description = "Interroge les hôtels partenaires selon les critères et retourne les offres disponibles ainsi que les éventuels incidents.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des offres trouvées (éventuellement partielle)"),
            @ApiResponse(responseCode = "400", description = "Critères de recherche invalides"),
            @ApiResponse(responseCode = "502", description = "Aucun hôtel partenaire n'a pu répondre")
    })
    @GetMapping
    public PageOffresVue lister(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(defaultValue = "1") int personnes) {

        Recherche r = agence.rechercher(new Critere(ville, du, au, personnes));
        String base = base();
        List<OffreVue> offres = r.offres().stream().map(o -> OffreVue.depuis(o, base)).toList();
        List<IncidentVue> incidents = r.incidents().stream().map(IncidentVue::depuis).toList();
        return new PageOffresVue(offres, offres.size(), !incidents.isEmpty(), incidents,
                Map.of("self", new LienVue(base + "/api/v1/offres")));
    }

    @Operation(summary = "Consulter une offre", description = "Relit l'état et le tarif actuels d'une offre précise auprès de l'hôtel concerné.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail de l'offre"),
            @ApiResponse(responseCode = "404", description = "Offre ou hôtel inconnu"),
            @ApiResponse(responseCode = "502", description = "Hôtel amont injoignable")
    })
    @GetMapping("/{id}")
    public OffreVue une(@PathVariable String id) {
        return OffreVue.depuis(agence.offre(id), base());
    }

    @Operation(summary = "Télécharger la photo d'une chambre", description = "Renvoie l'image JPEG associée à l'offre.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image JPEG renvoyée"),
            @ApiResponse(responseCode = "304", description = "Photo non modifiée (ETag valide)"),
            @ApiResponse(responseCode = "404", description = "Offre inconnue")
    })
    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        Photo photo = agence.photo(id);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .contentLength(photo.octets().length);
        if (photo.etag() != null) {
            reponse.eTag(photo.etag());
        }
        return reponse.body(photo.octets());
    }
}
