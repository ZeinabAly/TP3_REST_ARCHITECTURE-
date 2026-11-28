package hai704i.hotel.api.vue;

/** Un lien vers une autre ressource : le client le SUIT au lieu de reconstruire l'URI. */

/** Partie E - HATEOAS : le serveur qui lui fournit directement les liens d'actions possibles dans la réponse JSON

L'annotation @JsonInclude(JsonInclude.Include.NON_NULL) indique à Jackson (le sérialiseur JSON de Spring) de ne pas
 écrire "methode": null dans le JSON lorsqu'on utilise le constructeur à 1 argument

 */
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LienVue(String href, String methode) {

    public LienVue(String href) {
        this(href, null);
    }
}