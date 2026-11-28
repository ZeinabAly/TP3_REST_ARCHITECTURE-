package hai704i.hotel.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

/** Identifiants opaques et imprévisibles (« R-3F9A12BC ») : le client ne doit rien en déduire. */
@Component
public class GenerateurIdAleatoire implements GenerateurId {

    @Override
    public String suivant() {
        return "R-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
