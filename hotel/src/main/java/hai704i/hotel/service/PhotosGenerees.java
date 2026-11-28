package hai704i.hotel.service;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 Fabrique une image JPEG par chambre (aplat de couleur + numéro)

 Évite d'embarquer des fichiers binaires dans le dépôt de code. Le résultat est
 déterministe : la même chambre rend toujours les mêmes octets, donc le même ETag
 */
@Component
public class PhotosGenerees implements Photos {

    static {
        // Pas d'écran sur un serveur : on évite toute dépendance à un affichage.
        System.setProperty("java.awt.headless", "true");
    }

    private final Map<String, Photo> cache = new ConcurrentHashMap<>();

    @Override
    public Photo deLaChambre(String numeroChambre) {
        return cache.computeIfAbsent(numeroChambre, this::fabriquer);
    }

    private Photo fabriquer(String numero) {
        BufferedImage image = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            float teinte = (Math.abs(numero.hashCode()) % 360) / 360f;
            g.setColor(Color.getHSBColor(teinte, 0.35f, 0.92f));
            g.fillRect(0, 0, 640, 400);
            g.setColor(Color.getHSBColor(teinte, 0.55f, 0.55f));
            g.fillRect(40, 250, 560, 110);   // un « lit » stylisé
            g.fillRect(40, 200, 120, 60);    // l'oreiller
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 56));
                g.drawString("Chambre " + numero, 40, 120);
            } catch (Throwable policesAbsentes) {
                // Certains serveurs n'ont aucune police installée : l'image reste valable sans texte.
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            ImageIO.write(image, "jpg", sortie);
            byte[] octets = sortie.toByteArray();
            return new Photo(octets, "image/jpeg", "\"" + empreinte(octets) + "\"");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String empreinte(byte[] octets) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(octets);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash).substring(0, 22);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
