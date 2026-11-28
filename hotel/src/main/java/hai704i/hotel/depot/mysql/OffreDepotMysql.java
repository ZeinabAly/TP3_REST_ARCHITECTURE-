package hai704i.hotel.depot.mysql;

import hai704i.hotel.depot.OffreDepot;
import hai704i.hotel.domaine.Offre;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// [Bonus B - MySQL] Implémentation SQL pure de OffreDepot via Spring JdbcClient (active avec --spring.profiles.active=mysql).
@Repository
@Profile("mysql")
@Transactional
public class OffreDepotMysql implements OffreDepot {

    private final JdbcClient jdbc;

    public OffreDepotMysql(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private static Offre lireOffre(ResultSet rs, int rowNum) throws SQLException {
        return new Offre(
                rs.getString("id"),
                rs.getString("numero_chambre"),
                rs.getInt("capacite"),
                rs.getDate("debut").toLocalDate(),
                rs.getDate("fin").toLocalDate(),
                rs.getBigDecimal("prix_total"),
                rs.getBoolean("disponible"),
                rs.getInt("version")
        );
    }

    @Override
    public List<Offre> chercher(LocalDate du, LocalDate au, int personnes, boolean disponiblesSeulement) {
        String sql = """
                SELECT id, numero_chambre, capacite, debut, fin, prix_total, disponible, version
                FROM offre
                WHERE capacite >= :personnes
                  AND (:du IS NULL OR debut >= :du)
                  AND (:au IS NULL OR fin <= :au)
                  AND (:dispo = FALSE OR disponible = TRUE)
                ORDER BY debut, numero_chambre
                """;
        return jdbc.sql(sql)
                .param("personnes", personnes)
                .param("du", du)
                .param("au", au)
                .param("dispo", disponiblesSeulement)
                .query(OffreDepotMysql::lireOffre)
                .list();
    }

    @Override
    public Optional<Offre> parId(String id) {
        return jdbc.sql("""
                SELECT id, numero_chambre, capacite, debut, fin, prix_total, disponible, version
                FROM offre WHERE id = :id
                """)
                .param("id", id)
                .query(OffreDepotMysql::lireOffre)
                .optional();
    }

    @Override
    public Offre enregistrer(Offre offre) {
        jdbc.sql("""
                INSERT INTO offre (id, numero_chambre, capacite, debut, fin, prix_total, disponible, version)
                VALUES (:id, :numeroChambre, :capacite, :debut, :fin, :prixTotal, :disponible, :version)
                ON DUPLICATE KEY UPDATE
                    numero_chambre = VALUES(numero_chambre),
                    capacite = VALUES(capacite),
                    debut = VALUES(debut),
                    fin = VALUES(fin),
                    prix_total = VALUES(prix_total),
                    disponible = VALUES(disponible),
                    version = VALUES(version)
                """)
                .param("id", offre.id())
                .param("numeroChambre", offre.numeroChambre())
                .param("capacite", offre.capacite())
                .param("debut", offre.debut())
                .param("fin", offre.fin())
                .param("prixTotal", offre.prixTotal())
                .param("disponible", offre.disponible())
                .param("version", offre.version())
                .update();
        return offre;
    }

    @Override
    public long compter() {
        return jdbc.sql("SELECT COUNT(*) FROM offre").query(Long.class).single();
    }
}
