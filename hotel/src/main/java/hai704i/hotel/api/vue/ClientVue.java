package hai704i.hotel.api.vue;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 Les contraintes sont portées par la représentation, au bord de l'application : une demande
 mal formée est refusée avant d'atteindre le métier, qui n'a aucune validation à refaire.
 */
public record ClientVue(
        @NotBlank(message = "le nom est obligatoire")
        @Size(max = 80, message = "le nom ne doit pas dépasser 80 caractères")
        String nom,

        @NotBlank(message = "le courriel est obligatoire")
        @Email(message = "courriel invalide")
        @Size(max = 120, message = "le courriel ne doit pas dépasser 120 caractères")
        String courriel
) { }
