package com.cabinet.db;

import com.cabinet.model.Pharmacie;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Annuaire national des pharmacies (géré par le ministère, consultable par tous). */
public final class PharmacieDao {
    private PharmacieDao() {}

    public enum Critere {
        NOM("nom", "Nom"), ADRESSE("adresse", "Adresse"), CODE("code", "Code");

        private final String colonne, libelle;

        Critere(String colonne, String libelle) { this.colonne = colonne; this.libelle = libelle; }

        @Override
        public String toString() { return libelle; }
    }

    private static Pharmacie map(ResultSet rs) throws SQLException {
        return new Pharmacie(rs.getString("code"), rs.getString("nom"), rs.getString("adresse"),
                rs.getString("telephone"), rs.getInt("de_garde") == 1);
    }

    /** Les pharmacies de garde en premier, puis par nom. */
    public static List<Pharmacie> toutes() {
        return Db.query("SELECT * FROM pharmacies ORDER BY de_garde DESC, nom", PharmacieDao::map);
    }

    public static List<Pharmacie> rechercher(Critere critere, String texte) {
        return Db.query("SELECT * FROM pharmacies WHERE " + critere.colonne + " LIKE ? ORDER BY de_garde DESC, nom",
                PharmacieDao::map, "%" + texte.trim() + "%");
    }

    public static Pharmacie parCode(String code) {
        List<Pharmacie> l = Db.query("SELECT * FROM pharmacies WHERE code = ?", PharmacieDao::map, code);
        return l.isEmpty() ? null : l.get(0);
    }

    public static void ajouter(Pharmacie p) {
        valider(p);
        Db.update("INSERT INTO pharmacies(code, nom, adresse, telephone, de_garde) VALUES (?, ?, ?, ?, ?)",
                p.code(), p.nom(), p.adresse(), p.telephone(), p.deGarde() ? 1 : 0);
    }

    public static void modifier(Pharmacie p) {
        valider(p);
        int n = Db.update("UPDATE pharmacies SET nom = ?, adresse = ?, telephone = ?, de_garde = ? WHERE code = ?",
                p.nom(), p.adresse(), p.telephone(), p.deGarde() ? 1 : 0, p.code());
        if (n == 0) throw new IllegalStateException("Pharmacie introuvable.");
    }

    /** Les ordonnances en attente dans cette pharmacie redeviennent « Émise » : le patient peut en choisir une autre. */
    public static void supprimer(String code) {
        Db.update("UPDATE ordonnances SET statut = 'EMISE', code_pharmacie = NULL, note_pharmacie = NULL "
                + "WHERE code_pharmacie = ? AND statut IN ('ENVOYEE', 'PRETE')", code);
        Db.update("DELETE FROM pharmacies WHERE code = ?", code);
    }

    private static void valider(Pharmacie p) {
        Db.obligatoire(p.code(), p.nom(), p.adresse(), p.telephone());
        Db.verifierTelephone(p.telephone());
    }
}
