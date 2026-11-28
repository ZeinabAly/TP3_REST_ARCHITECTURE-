package hai704i.hotel.api.vue;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Corps d'un POST /reservations : tous les champs sont obligatoires. */
public record DemandeReservationVue(
        @NotBlank(message = "l'identifiant de l'offre est obligatoire")
        String offreId,

        @NotNull(message = "le client est obligatoire")
        @Valid
        ClientVue client,

        @Min(value = 1, message = "au moins une personne")
        int personnes) { }
