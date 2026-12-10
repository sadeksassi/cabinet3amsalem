package com.cabinet.db;

import com.cabinet.model.Medecin;
import com.cabinet.model.Patient;
import com.cabinet.model.RendezVous;
import com.cabinet.model.Statut;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class RendezVousDao {
    private RendezVousDao() {}

    /** Jointure : chaque rendez-vous est renvoyé avec les infos complètes du médecin et du patient. */
    private static final String SELECT = """
            SELECT r.id, r.date_heure, r.duree_minutes, r.statut,
                   m.matricule, m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, m.telephone AS m_tel,
                   p.telephone AS p_tel, p.nom AS p_nom, p.prenom AS p_prenom, p.date_naissance
            FROM rendez_vous r
            JOIN medecins m ON m.matricule = r.matricule
            JOIN patients p ON p.telephone = r.telephone
            WHERE 1 = 1""";

    private static RendezVous map(ResultSet rs) throws SQLException {
        Medecin m = new Medecin(rs.getString("matricule"), rs.getString("m_nom"), rs.getString("m_prenom"),
                rs.getString("specialite"), rs.getString("m_tel"));
        Patient p = new Patient(rs.getString("p_tel"), rs.getString("p_nom"), rs.getString("p_prenom"),
                LocalDate.parse(rs.getString("date_naissance")));
        return new RendezVous(rs.getInt("id"), m, p, LocalDateTime.parse(rs.getString("date_heure")),
                rs.getInt("duree_minutes"), Statut.valueOf(rs.getString("statut")));
    }

    /** Filtres facultatifs (null = pas de filtre). */
    public static List<RendezVous> lister(String matricule, String telephone, Statut statut) {
        StringBuilder sql = new StringBuilder(SELECT);
        List<Object> params = new ArrayList<>();
        if (matricule != null) { sql.append(" AND r.matricule = ?"); params.add(matricule); }
        if (telephone != null) { sql.append(" AND r.telephone = ?"); params.add(telephone); }
        if (statut != null) { sql.append(" AND r.statut = ?"); params.add(statut.name()); }
        sql.append(" ORDER BY r.date_heure");
        return Db.query(sql.toString(), RendezVousDao::map, params.toArray());
    }

    public static void ajouter(String matricule, String telephone, LocalDateTime dateHeure, int dureeMinutes) {
        if (!PatientDao.estSuivi(matricule, telephone)) {
            throw new IllegalArgumentException("Ce patient n'est pas suivi par ce médecin.");
        }
        verifier(matricule, dateHeure, dureeMinutes, Statut.PLANIFIE, -1);
        Db.update("INSERT INTO rendez_vous(matricule, telephone, date_heure, duree_minutes, statut) VALUES (?, ?, ?, ?, ?)",
                matricule, telephone, dateHeure.toString(), dureeMinutes, Statut.PLANIFIE.name());
    }

    /** Modifier la date, la durée et/ou le statut d'un rendez-vous. */
    public static void modifier(int id, String matricule, LocalDateTime dateHeure, int dureeMinutes, Statut statut) {
        verifier(matricule, dateHeure, dureeMinutes, statut, id);
        Db.update("UPDATE rendez_vous SET date_heure = ?, duree_minutes = ?, statut = ? WHERE id = ?",
                dateHeure.toString(), dureeMinutes, statut.name(), id);
    }

    private record Creneau(LocalDateTime debut, int duree) {}

    private static void verifier(String matricule, LocalDateTime dateHeure, int dureeMinutes, Statut statut, int idExclu) {
        if (dureeMinutes < 5 || dureeMinutes > 240) {
            throw new IllegalArgumentException("La durée doit être comprise entre 5 et 240 minutes.");
        }
        if (statut == Statut.PLANIFIE && dateHeure.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Un rendez-vous planifié doit être dans le futur.");
        }
        if (statut != Statut.ANNULE) {
            List<Creneau> autres = Db.query("SELECT date_heure, duree_minutes FROM rendez_vous "
                            + "WHERE matricule = ? AND substr(date_heure, 1, 10) = ? AND statut <> 'ANNULE' AND id <> ?",
                    rs -> new Creneau(LocalDateTime.parse(rs.getString("date_heure")), rs.getInt("duree_minutes")),
                    matricule, dateHeure.toLocalDate().toString(), idExclu);
            LocalDateTime fin = dateHeure.plusMinutes(dureeMinutes);
            for (Creneau c : autres) {
                LocalDateTime finAutre = c.debut().plusMinutes(c.duree());
                if (dateHeure.isBefore(finAutre) && c.debut().isBefore(fin)) {
                    throw new IllegalArgumentException("Ce créneau chevauche un autre rendez-vous du médecin ("
                            + c.debut().toLocalTime() + " - " + finAutre.toLocalTime() + ").");
                }
            }
        }
    }
}
