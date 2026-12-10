package com.cabinet.db;

import com.cabinet.model.Medecin;
import com.cabinet.model.MessageMedecin;
import com.cabinet.model.Patient;
import com.cabinet.model.StatutMessage;
import com.cabinet.model.TypeMessage;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Coordination entre médecins : messages et orientation d'un patient vers un confrère.
 * Un patient n'est visible par le confrère que dans l'orientation qui le concerne ; s'il l'accepte,
 * le patient rejoint sa liste (table « suivi »).
 */
public final class CoordinationDao {
    private CoordinationDao() {}

    private static final String SELECT = """
            SELECT c.id, c.type, c.objet, c.contenu, c.date_heure, c.statut,
                   a.matricule AS a_mat, a.nom AS a_nom, a.prenom AS a_prenom, a.specialite AS a_spec, a.telephone AS a_tel,
                   b.matricule AS b_mat, b.nom AS b_nom, b.prenom AS b_prenom, b.specialite AS b_spec, b.telephone AS b_tel,
                   p.telephone AS p_tel, p.nom AS p_nom, p.prenom AS p_prenom, p.date_naissance AS p_dn
            FROM coordination c
            JOIN medecins a ON a.matricule = c.de_matricule
            JOIN medecins b ON b.matricule = c.vers_matricule
            LEFT JOIN patients p ON p.telephone = c.telephone
            WHERE 1 = 1""";

    private static MessageMedecin map(ResultSet rs) throws SQLException {
        Medecin de = new Medecin(rs.getString("a_mat"), rs.getString("a_nom"), rs.getString("a_prenom"),
                rs.getString("a_spec"), rs.getString("a_tel"));
        Medecin vers = new Medecin(rs.getString("b_mat"), rs.getString("b_nom"), rs.getString("b_prenom"),
                rs.getString("b_spec"), rs.getString("b_tel"));
        Patient p = rs.getString("p_tel") == null ? null
                : new Patient(rs.getString("p_tel"), rs.getString("p_nom"), rs.getString("p_prenom"),
                        LocalDate.parse(rs.getString("p_dn")));
        return new MessageMedecin(rs.getInt("id"), de, vers, p, TypeMessage.valueOf(rs.getString("type")),
                rs.getString("objet"), rs.getString("contenu"), LocalDateTime.parse(rs.getString("date_heure")),
                StatutMessage.valueOf(rs.getString("statut")));
    }

    public static List<MessageMedecin> recus(String matricule) {
        return Db.query(SELECT + " AND c.vers_matricule = ? ORDER BY c.date_heure DESC", CoordinationDao::map, matricule);
    }

    public static List<MessageMedecin> envoyes(String matricule) {
        return Db.query(SELECT + " AND c.de_matricule = ? ORDER BY c.date_heure DESC", CoordinationDao::map, matricule);
    }

    public static long nonLus(String matricule) {
        return Db.query("SELECT COUNT(*) FROM coordination WHERE vers_matricule = ? AND statut = 'NOUVEAU'",
                rs -> rs.getLong(1), matricule).get(0);
    }

    public static void envoyer(String de, String vers, TypeMessage type, String telephonePatient, String objet,
                               String contenu) {
        if (vers == null) throw new IllegalArgumentException("Choisissez le confrère destinataire.");
        if (de.equals(vers)) throw new IllegalArgumentException("Choisissez un autre médecin que vous-même.");
        Db.obligatoire(objet, contenu);
        if (type == TypeMessage.ORIENTATION) {
            if (telephonePatient == null) throw new IllegalArgumentException("Choisissez le patient à orienter.");
            if (!PatientDao.estSuivi(de, telephonePatient)) {
                throw new IllegalArgumentException("Ce patient n'est pas suivi par vous.");
            }
        } else {
            telephonePatient = null;
        }
        Db.update("INSERT INTO coordination(de_matricule, vers_matricule, telephone, type, objet, contenu, date_heure, statut) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 'NOUVEAU')",
                de, vers, telephonePatient, type.name(), objet.trim(), contenu.trim(),
                LocalDateTime.now().withNano(0).toString());
    }

    public static void marquerLu(int id, String matricule) {
        Db.update("UPDATE coordination SET statut = 'LU' WHERE id = ? AND vers_matricule = ? AND statut = 'NOUVEAU'",
                id, matricule);
    }

    /** Le confrère accepte (le patient rejoint sa liste) ou refuse l'orientation. */
    public static void repondreOrientation(int id, String matricule, boolean accepter) {
        int n = Db.update("UPDATE coordination SET statut = ? WHERE id = ? AND vers_matricule = ? "
                        + "AND type = 'ORIENTATION' AND statut IN ('NOUVEAU', 'LU')",
                (accepter ? StatutMessage.ACCEPTE : StatutMessage.REFUSE).name(), id, matricule);
        if (n == 0) throw new IllegalStateException("Cette orientation a déjà reçu une réponse.");
        if (accepter) {
            Db.update("INSERT OR IGNORE INTO suivi(matricule, telephone) "
                    + "SELECT vers_matricule, telephone FROM coordination WHERE id = ?", id);
        }
    }
}
