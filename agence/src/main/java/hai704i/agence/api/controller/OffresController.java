package hai704i.agence.api.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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

/**
 Les offres de l'agence : lecture seule, prix marge incluse.

 Le contrôleur ne contient aucune règle : il traduit HTTP en appel de ServiceAgence et la réponse en HTTP
 */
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
        // 200 même si partielle : l'agence a quelque chose d'utile à rendre, et elle dit ce qui manque.
        return new PageOffresVue(offres, offres.size(), !incidents.isEmpty(), incidents,
                Map.of("self", new LienVue(base + "/api/v1/offres")));
    }

    @GetMapping("/{id}")
    public OffreVue une(@PathVariable String id) {
        return OffreVue.depuis(agence.offre(id), base());
    }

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
