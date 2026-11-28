package hai704i.hotel.depot.mysql;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import hai704i.hotel.depot.ReservationDepot;
import hai704i.hotel.domaine.Client;
import hai704i.hotel.domaine.Offre;
import hai704i.hotel.domaine.Reservation;
import hai704i.hotel.domaine.StatutReservation;

// [Bonus B - MySQL] Implémentation SQL
@Repository
@Profile("mysql")
@Transactional
public class ReservationDepotMysql implements ReservationDepot {

    private static final String COLONNES = "id, offre_id, agence_id, client_nom, client_courriel, personnes, statut,"
            + " cree_le, version_res, cle_idempotence, empreinte";

    private final JdbcClient jdbc;
    private final OffreDepotMysql offres;

    ReservationDepotMysql(JdbcClient jdbc, OffreDepotMysql offres) {
        this.jdbc = jdbc;
        this.offres = offres;
    }

    private static Reservation ligne(ResultSet rs, int numero) throws SQLException {
        return new Reservation(rs.getString("id"), rs.getString("offre_id"), rs.getString("agence_id"),
                new Client(rs.getString("client_nom"), rs.getString("client_courriel")),
                rs.getInt("personnes"), StatutReservation.valueOf(rs.getString("statut")),
                Instant.parse(rs.getString("cree_le")), rs.getInt("version_res"),
                rs.getString("cle_idempotence"), rs.getString("empreinte"));
    }

    @Override
    public Optional<Reservation> parId(String id) {
        return jdbc.sql("select " + COLONNES + " from reservation where id = :id")
                .param("id", id)
                .query(ReservationDepotMysql::ligne)
                .optional();
    }

    @Override
    public Optional<Reservation> parCle(String agenceId, String cleIdempotence) {
        return jdbc.sql("select " + COLONNES + " from reservation"
                        + " where agence_id = :agence and cle_idempotence = :cle")
                .param("agence", agenceId)
                .param("cle", cleIdempotence)
                .query(ReservationDepotMysql::ligne)
                .optional();
    }

    @Override
    public Reservation enregistrer(Reservation r) {
        // Seuls les champs qui peuvent changer après la création sont mis à jour.
        int modifiees = jdbc.sql("update reservation set client_nom = :nom, client_courriel = :courriel,"
                        + " personnes = :personnes, statut = :statut, version_res = :version where id = :id")
                .param("id", r.id())
                .param("nom", r.client().nom())
                .param("courriel", r.client().courriel())
                .param("personnes", r.personnes())
                .param("statut", r.statut().name())
                .param("version", r.version())
                .update();
        if (modifiees == 0) {
            jdbc.sql("insert into reservation (" + COLONNES + ") values (:id, :offre, :agence, :nom, :courriel,"
                            + " :personnes, :statut, :cree, :version, :cle, :empreinte)")
                    .param("id", r.id())
                    .param("offre", r.offreId())
                    .param("agence", r.agenceId())
                    .param("nom", r.client().nom())
                    .param("courriel", r.client().courriel())
                    .param("personnes", r.personnes())
                    .param("statut", r.statut().name())
                    .param("cree", r.creeLe().toString())
                    .param("version", r.version())
                    .param("cle", r.cleIdempotence())
                    .param("empreinte", r.empreinte())
                    .update();
        }
        return r;
    }

    @Override
    public Reservation enregistrerAvecOffre(Reservation reservation, Offre offre) {
        // L'offre d'abord : la réservation référence l'offre (clé étrangère).
        offres.enregistrer(offre);
        return enregistrer(reservation);
    }

    @Override
    public long compter() {
        return jdbc.sql("select count(*) from reservation").query(Long.class).single();
    }
}
