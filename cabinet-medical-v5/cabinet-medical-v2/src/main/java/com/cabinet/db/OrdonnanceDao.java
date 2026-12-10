package com.cabinet.db;

import com.cabinet.model.Medecin;
import com.cabinet.model.Ordonnance;
import com.cabinet.model.Patient;
import com.cabinet.model.Pharmacie;
import com.cabinet.model.StatutOrdonnance;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Ordonnances : le médecin les émet pour un de ses patients ; le patient (ou le médecin) choisit la pharmacie ;
 * le pharmacien la prépare puis la délivre. Chaque acteur ne peut agir que sur ses propres ordonnances.
 */
public final class OrdonnanceDao {
    private OrdonnanceDao() {}

    private static final String SELECT = """
            SELECT o.id, o.date_heure, o.contenu, o.statut, o.note_pharmacie,
                   m.matricule, m.nom AS m_nom, m.prenom AS m_prenom, m.specialite, m.telephone AS m_tel,
                   p.telephone AS p_tel, p.nom AS p_nom, p.prenom AS p_prenom, p.date_naissance,
                   ph.code AS ph_code, ph.nom AS ph_nom, ph.adresse AS ph_adresse, ph.telephone AS ph_tel,
                   ph.de_garde AS ph_garde
            FROM ordonnances o
            JOIN medecins m ON m.matricule = o.matricule
            JOIN patients p ON p.telephone = o.telephone
            LEFT JOIN pharmacies ph ON ph.code = o.code_pharmacie
            WHERE 1 = 1""";

    private static Ordonnance map(ResultSet rs) throws SQLException {
        Medecin m = new Medecin(rs.getString("matricule"), rs.getString("m_nom"), rs.getString("m_prenom"),
                rs.getString("specialite"), rs.getString("m_tel"));
        Patient p = new Patient(rs.getString("p_tel"), rs.getString("p_nom"), rs.getString("p_prenom"),
                LocalDate.parse(rs.getString("date_naissance")));
        Pharmacie ph = rs.getString("ph_code") == null ? null
                : new Pharmacie(rs.getString("ph_code"), rs.getString("ph_nom"), rs.getString("ph_adresse"),
                        rs.getString("ph_tel"), rs.getInt("ph_garde") == 1);
        return new Ordonnance(rs.getInt("id"), m, p, ph, LocalDateTime.parse(rs.getString("date_heure")),
                rs.getString("contenu"), StatutOrdonnance.valueOf(rs.getString("statut")), rs.getString("note_pharmacie"));
    }

    private static List<Ordonnance> requete(String condition, Object... params) {
        return Db.query(SELECT + condition + " ORDER BY o.date_heure DESC", OrdonnanceDao::map, params);
    }

    public static List<Ordonnance> duMedecin(String matricule) {
        return requete(" AND o.matricule = ?", matricule);
    }

    public static List<Ordonnance> duPatient(String telephone) {
        return requete(" AND o.telephone = ?", telephone);
    }

    /** Ce que voit le pharmacien : seulement les ordonnances qui lui ont été envoyées. */
    public static List<Ordonnance> pourPharmacie(String codePharmacie) {
        return requete(" AND o.code_pharmacie = ? AND o.statut IN ('ENVOYEE', 'PRETE', 'DELIVREE')", codePharmacie);
    }

    // ---------- Médecin ----------

    public static void emettre(String matricule, String telephone, String contenu, String codePharmacie) {
        Db.obligatoire(contenu);
        if (!PatientDao.estSuivi(matricule, telephone)) {
            throw new IllegalArgumentException("Ce patient n'est pas suivi par ce médecin.");
        }
        if (codePharmacie != null && PharmacieDao.parCode(codePharmacie) == null) {
            throw new IllegalArgumentException("Pharmacie introuvable.");
        }
        Db.update("INSERT INTO ordonnances(matricule, telephone, code_pharmacie, date_heure, contenu, statut) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                matricule, telephone, codePharmacie, LocalDateTime.now().withNano(0).toString(), contenu.trim(),
                (codePharmacie == null ? StatutOrdonnance.EMISE : StatutOrdonnance.ENVOYEE).name());
    }

    public static void annuler(int id, String matricule) {
        int n = Db.update("UPDATE ordonnances SET statut = 'ANNULEE' WHERE id = ? AND matricule = ? "
                + "AND statut IN ('EMISE', 'ENVOYEE', 'PRETE')", id, matricule);
        if (n == 0) throw new IllegalStateException("Cette ordonnance ne peut plus être annulée.");
    }

    // ---------- Patient ----------

    /** Le patient choisit (ou change) la pharmacie tant que l'ordonnance n'est pas prête. */
    public static void choisirPharmacie(int id, String telephone, String codePharmacie) {
        if (codePharmacie == null || PharmacieDao.parCode(codePharmacie) == null) {
            throw new IllegalArgumentException("Choisissez une pharmacie.");
        }
        int n = Db.update("UPDATE ordonnances SET code_pharmacie = ?, statut = 'ENVOYEE', note_pharmacie = NULL "
                + "WHERE id = ? AND telephone = ? AND statut IN ('EMISE', 'ENVOYEE')", codePharmacie, id, telephone);
        if (n == 0) throw new IllegalStateException("La pharmacie de cette ordonnance ne peut plus être changée.");
    }

    // ---------- Pharmacien ----------

    public static void marquerPrete(int id, String codePharmacie, String note) {
        int n = Db.update("UPDATE ordonnances SET statut = 'PRETE', note_pharmacie = ? "
                + "WHERE id = ? AND code_pharmacie = ? AND statut = 'ENVOYEE'", vide(note), id, codePharmacie);
        if (n == 0) throw new IllegalStateException("Seule une ordonnance « Envoyée » peut être déclarée prête.");
    }

    public static void marquerDelivree(int id, String codePharmacie) {
        int n = Db.update("UPDATE ordonnances SET statut = 'DELIVREE' "
                + "WHERE id = ? AND code_pharmacie = ? AND statut = 'PRETE'", id, codePharmacie);
        if (n == 0) throw new IllegalStateException("Seule une ordonnance « Prête » peut être délivrée.");
    }

    /** Message de la pharmacie au médecin et au patient (ex. rupture de stock, médicament de remplacement). */
    public static void noter(int id, String codePharmacie, String note) {
        int n = Db.update("UPDATE ordonnances SET note_pharmacie = ? WHERE id = ? AND code_pharmacie = ? "
                + "AND statut IN ('ENVOYEE', 'PRETE')", vide(note), id, codePharmacie);
        if (n == 0) throw new IllegalStateException("Cette ordonnance n'accepte plus de note.");
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    /** Pour les tableaux de bord : nombre d'ordonnances dans chaque statut. */
    public static long compter(List<Ordonnance> liste, StatutOrdonnance statut) {
        return liste.stream().filter(o -> o.statut() == statut).count();
    }

    /** Liste vide utilisable quand aucun filtre n'est possible. */
    public static List<Ordonnance> aucune() { return new ArrayList<>(); }
}
