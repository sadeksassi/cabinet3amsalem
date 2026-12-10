package com.cabinet.db;

import com.cabinet.model.Medecin;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class MedecinDao {
    private MedecinDao() {}

    /** Critères de recherche demandés : matricule, nom ou spécialité. */
    public enum Critere {
        MATRICULE("matricule", "Matricule"), NOM("nom", "Nom"), SPECIALITE("specialite", "Spécialité");

        private final String colonne, libelle;

        Critere(String colonne, String libelle) { this.colonne = colonne; this.libelle = libelle; }

        @Override
        public String toString() { return libelle; }
    }

    private static Medecin map(ResultSet rs) throws SQLException {
        return new Medecin(rs.getString("matricule"), rs.getString("nom"), rs.getString("prenom"),
                rs.getString("specialite"), rs.getString("telephone"));
    }

    public static List<Medecin> tous() {
        return Db.query("SELECT * FROM medecins ORDER BY nom, prenom", MedecinDao::map);
    }

    public static List<Medecin> rechercher(Critere critere, String texte) {
        return Db.query("SELECT * FROM medecins WHERE " + critere.colonne + " LIKE ? ORDER BY nom, prenom",
                MedecinDao::map, "%" + texte.trim() + "%");
    }

    public static Medecin parMatricule(String matricule) {
        List<Medecin> l = Db.query("SELECT * FROM medecins WHERE matricule = ?", MedecinDao::map, matricule);
        return l.isEmpty() ? null : l.get(0);
    }

    public static void ajouter(Medecin m) {
        valider(m);
        Db.update("INSERT INTO medecins(matricule, nom, prenom, specialite, telephone) VALUES (?, ?, ?, ?, ?)",
                m.matricule(), m.nom(), m.prenom(), m.specialite(), m.telephone());
    }

    public static void modifier(Medecin m) {
        valider(m);
        int n = Db.update("UPDATE medecins SET nom = ?, prenom = ?, specialite = ?, telephone = ? WHERE matricule = ?",
                m.nom(), m.prenom(), m.specialite(), m.telephone(), m.matricule());
        if (n == 0) throw new IllegalStateException("Médecin introuvable.");
    }

    /** Médecins qui suivent ce patient (ce que le patient a le droit de voir). */
    public static List<Medecin> duPatient(String telephone) {
        return Db.query("SELECT m.* FROM medecins m JOIN suivi s ON s.matricule = m.matricule "
                + "WHERE s.telephone = ? ORDER BY m.nom, m.prenom", MedecinDao::map, telephone);
    }

    public static void supprimer(String matricule) {
        Db.update("DELETE FROM medecins WHERE matricule = ?", matricule);
        // un patient qui n'a plus aucun médecin n'a plus de raison d'être conservé
        Db.update("DELETE FROM patients WHERE NOT EXISTS (SELECT 1 FROM suivi WHERE suivi.telephone = patients.telephone)");
    }

    private static void valider(Medecin m) {
        Db.obligatoire(m.matricule(), m.nom(), m.prenom(), m.specialite(), m.telephone());
        Db.verifierTelephone(m.telephone());
    }
}
