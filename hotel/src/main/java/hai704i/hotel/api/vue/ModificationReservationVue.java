package hai704i.hotel.api.vue;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 Corps d'un PUT /reservations/{id}. PUT REMPLACE : tous les champs modifiables sont
 obligatoires
 */
public record ModificationReservationVue(
        @NotNull(message = "le client est obligatoire")
        @Valid
        ClientVue client,

        @Min(value = 1, message = "au moins une personne")
        int personnes) { }
