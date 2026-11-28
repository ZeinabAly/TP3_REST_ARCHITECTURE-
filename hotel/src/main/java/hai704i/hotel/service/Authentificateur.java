package hai704i.hotel.service;

import hai704i.hotel.service.Fautes.NonAuthentifie;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 Identifie l'agence qui appelle : schéma HTTP Basic (identifiant d'agence + secret).
 <p>Les secrets viennent de la CONFIGURATION ({@code hotel.agences.<id>=<secret>}),
 jamais du code. Un identifiant inconnu et un mauvais secret donnent le MÊME message :
 on ne dit pas à un inconnu quelles agences existent.
 */
public class Authentificateur {

    private final Map<String, byte[]> secrets = new HashMap<>();

    public Authentificateur(Map<String, String> secretsParAgence) {
        secretsParAgence.forEach((id, secret) ->
                secrets.put(id.toLowerCase(Locale.ROOT), secret.getBytes(StandardCharsets.UTF_8)));
    }

    /** @return l'identifiant de l'agence authentifiée (en majuscules, tel qu'on le range) */
    public String identifier(String enteteAuthorization) {
        if (enteteAuthorization == null || !enteteAuthorization.regionMatches(true, 0, "Basic ", 0, 6)) {
            throw new NonAuthentifie("authentification requise (schéma Basic : identifiant d'agence et secret)");
        }
        String identifiant;
        String secret;
        try {
            String decode = new String(Base64.getDecoder().decode(enteteAuthorization.substring(6).trim()),
                    StandardCharsets.UTF_8);
            int deuxPoints = decode.indexOf(':');
            if (deuxPoints < 0) {
                throw new NonAuthentifie("identifiants illisibles");
            }
            identifiant = decode.substring(0, deuxPoints);
            secret = decode.substring(deuxPoints + 1);
        } catch (IllegalArgumentException e) {
            throw new NonAuthentifie("identifiants illisibles");
        }
        byte[] attendu = secrets.get(identifiant.toLowerCase(Locale.ROOT));
        // Comparaison à temps constant : isEqual ne s'arrête pas au premier octet différent.
        boolean ok = attendu != null
                && MessageDigest.isEqual(attendu, secret.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            throw new NonAuthentifie("identifiant d'agence ou secret incorrect");
        }
        return identifiant.toUpperCase(Locale.ROOT);
    }
}
