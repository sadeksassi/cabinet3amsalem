package com.cabinet.db;

import com.cabinet.model.Patient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Les patients sont rattachés à leur(s) médecin(s) par la table « suivi » :
 * un médecin (ou sa secrétaire) ne voit et ne modifie que ses propres patients.
 */
public final class PatientDao {
    private PatientDao() {}

    /** Critères de recherche demandés : nom, prénom ou numéro de téléphone. */
    public enum Critere {
        NOM("nom", "Nom"), PRENOM("prenom", "Prénom"), TELEPHONE("telephone", "Téléphone");

        private final String colonne, libelle;

        Critere(String colonne, String libelle) { this.colonne = colonne; this.libelle = libelle; }

        @Override
        public String toString() { return libelle; }
    }

    private static Patient map(ResultSet rs) throws SQLException {
        return new Patient(rs.getString("telephone"), rs.getString("nom"), rs.getString("prenom"),
                LocalDate.parse(rs.getString("date_naissance")));
    }

    private static final String DU_MEDECIN =
            "SELECT p.* FROM patients p JOIN suivi s ON s.telephone = p.telephone WHERE s.matricule = ?";

    /** Patients suivis par ce médecin. */
    public static List<Patient> tous(String matricule) {
        return Db.query(DU_MEDECIN + " ORDER BY p.nom, p.prenom", PatientDao::map, matricule);
    }

    public static List<Patient> rechercher(Critere critere, String texte, String matricule) {
        return Db.query(DU_MEDECIN + " AND p." + critere.colonne + " LIKE ? ORDER BY p.nom, p.prenom",
                PatientDao::map, matricule, "%" + texte.trim() + "%");
    }

    public static boolean estSuivi(String matricule, String telephone) {
        return matricule != null && !Db.query("SELECT 1 FROM suivi WHERE matricule = ? AND telephone = ?",
                rs -> 1, matricule, telephone).isEmpty();
    }

    /**
     * Ajoute le patient à la liste du médecin. Si ce numéro existe déjà (patient d'un autre médecin),
     * il est simplement rattaché à ce médecin, à condition que la date de naissance corresponde.
     */
    public static void ajouter(Patient p, String matricule) {
        valider(p);
        List<Patient> existant = Db.query("SELECT * FROM patients WHERE telephone = ?", PatientDao::map, p.telephone());
        if (existant.isEmpty()) {
            Db.update("INSERT INTO patients(telephone, nom, prenom, date_naissance) VALUES (?, ?, ?, ?)",
                    p.telephone(), p.nom(), p.prenom(), p.dateNaissance().toString());
        } else if (!existant.get(0).dateNaissance().equals(p.dateNaissance())) {
            throw new IllegalArgumentException("Ce numéro est déjà enregistré avec d'autres informations.");
        }
        Db.update("INSERT OR IGNORE INTO suivi(matricule, telephone) VALUES (?, ?)", matricule, p.telephone());
    }

    public static void modifier(Patient p, String matricule) {
        valider(p);
        if (!estSuivi(matricule, p.telephone())) throw new IllegalStateException("Patient introuvable.");
        Db.update("UPDATE patients SET nom = ?, prenom = ?, date_naissance = ? WHERE telephone = ?",
                p.nom(), p.prenom(), p.dateNaissance().toString(), p.telephone());
    }

    /**
     * Retire le patient de la liste de ce médecin (et ses rendez-vous avec lui).
     * Si plus aucun médecin ne le suit, le patient et son compte sont supprimés.
     */
    public static void supprimer(String telephone, String matricule) {
        Db.update("DELETE FROM rendez_vous WHERE matricule = ? AND telephone = ?", matricule, telephone);
        Db.update("DELETE FROM suivi WHERE matricule = ? AND telephone = ?", matricule, telephone);
        Db.update("DELETE FROM patients WHERE telephone = ? "
                + "AND NOT EXISTS (SELECT 1 FROM suivi WHERE suivi.telephone = patients.telephone)", telephone);
    }

    private static void valider(Patient p) {
        Db.obligatoire(p.telephone(), p.nom(), p.prenom());
        Db.verifierTelephone(p.telephone());
        if (p.dateNaissance() == null) throw new IllegalArgumentException("La date de naissance est obligatoire.");
        if (p.dateNaissance().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La date de naissance ne peut pas être dans le futur.");
        }
    }
}
