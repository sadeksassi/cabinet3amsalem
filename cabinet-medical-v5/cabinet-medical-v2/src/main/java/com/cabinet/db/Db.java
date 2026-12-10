package com.cabinet.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Connexion SQLite, création des tables et petites méthodes utilitaires de requêtes. */
public final class Db {
    private static final String URL = "jdbc:sqlite:cabinet.db";

    private Db() {}

    @FunctionalInterface
    public interface Mapper<T> { T map(ResultSet rs) throws SQLException; }

    private static Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
        }
        return c;
    }

    private static PreparedStatement preparer(Connection c, String sql, Object... params) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
        return ps;
    }

    public static <T> List<T> query(String sql, Mapper<T> mapper, Object... params) {
        try (Connection c = connect();
             PreparedStatement ps = preparer(c, sql, params);
             ResultSet rs = ps.executeQuery()) {
            List<T> liste = new ArrayList<>();
            while (rs.next()) liste.add(mapper.map(rs));
            return liste;
        } catch (SQLException e) {
            throw traduire(e);
        }
    }

    public static int update(String sql, Object... params) {
        try (Connection c = connect(); PreparedStatement ps = preparer(c, sql, params)) {
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw traduire(e);
        }
    }

    private static RuntimeException traduire(SQLException e) {
        String m = String.valueOf(e.getMessage());
        if (m.contains("UNIQUE")) return new IllegalStateException("Cet identifiant existe déjà.");
        if (m.contains("FOREIGN KEY")) return new IllegalStateException("Médecin ou patient introuvable.");
        return new IllegalStateException("Erreur base de données : " + m, e);
    }

    private static void ajouterColonneSiAbsente(Statement s, String table, String colonne, String definition)
            throws SQLException {
        boolean presente = false;
        try (ResultSet rs = s.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (colonne.equalsIgnoreCase(rs.getString("name"))) presente = true;
            }
        }
        if (!presente) s.execute("ALTER TABLE " + table + " ADD COLUMN " + colonne + " " + definition);
    }

    // ---------- validations communes ----------

    public static void obligatoire(String... valeurs) {
        for (String v : valeurs) {
            if (v == null || v.isBlank()) throw new IllegalArgumentException("Tous les champs sont obligatoires.");
        }
    }

    public static void verifierTelephone(String tel) {
        if (!tel.matches("\\+?[0-9 ]{8,15}")) {
            throw new IllegalArgumentException("Numéro de téléphone invalide (8 à 15 chiffres) : " + tel);
        }
    }

    private static final String COMPTES = """
            CREATE TABLE IF NOT EXISTS comptes (
                login          TEXT PRIMARY KEY,
                password_hash  TEXT NOT NULL,
                role           TEXT NOT NULL CHECK (role IN ('ADMIN','SECRETAIRE','MEDECIN','PATIENT','PHARMACIEN')),
                matricule      TEXT REFERENCES medecins(matricule) ON DELETE CASCADE,
                telephone      TEXT REFERENCES patients(telephone) ON DELETE CASCADE,
                code_pharmacie TEXT REFERENCES pharmacies(code) ON DELETE CASCADE,
                mdp_temporaire INTEGER NOT NULL DEFAULT 1
            )""";

    /** Crée les tables si elles n'existent pas, met à niveau une ancienne base, et crée le compte admin du ministère. */
    public static void init() {
        String[] tables = {
            """
            CREATE TABLE IF NOT EXISTS medecins (
                matricule  TEXT PRIMARY KEY,
                nom        TEXT NOT NULL,
                prenom     TEXT NOT NULL,
                specialite TEXT NOT NULL,
                telephone  TEXT NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS patients (
                telephone      TEXT PRIMARY KEY,
                nom            TEXT NOT NULL,
                prenom         TEXT NOT NULL,
                date_naissance TEXT NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS pharmacies (
                code      TEXT PRIMARY KEY,
                nom       TEXT NOT NULL,
                adresse   TEXT NOT NULL,
                telephone TEXT NOT NULL,
                de_garde  INTEGER NOT NULL DEFAULT 0
            )""",
            """
            CREATE TABLE IF NOT EXISTS rendez_vous (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                matricule  TEXT NOT NULL REFERENCES medecins(matricule) ON DELETE CASCADE,
                telephone  TEXT NOT NULL REFERENCES patients(telephone) ON DELETE CASCADE,
                date_heure TEXT NOT NULL,
                duree_minutes INTEGER NOT NULL DEFAULT 30,
                statut     TEXT NOT NULL CHECK (statut IN ('PLANIFIE','EFFECTUE','ANNULE'))
            )""",
            COMPTES,
            // Quels patients sont suivis par quel médecin (un patient peut avoir plusieurs médecins).
            """
            CREATE TABLE IF NOT EXISTS suivi (
                matricule TEXT NOT NULL REFERENCES medecins(matricule) ON DELETE CASCADE,
                telephone TEXT NOT NULL REFERENCES patients(telephone) ON DELETE CASCADE,
                PRIMARY KEY (matricule, telephone)
            )""",
            // Ordonnances envoyées à une pharmacie.
            """
            CREATE TABLE IF NOT EXISTS ordonnances (
                id             INTEGER PRIMARY KEY AUTOINCREMENT,
                matricule      TEXT NOT NULL REFERENCES medecins(matricule) ON DELETE CASCADE,
                telephone      TEXT NOT NULL REFERENCES patients(telephone) ON DELETE CASCADE,
                code_pharmacie TEXT REFERENCES pharmacies(code) ON DELETE SET NULL,
                date_heure     TEXT NOT NULL,
                contenu        TEXT NOT NULL,
                statut         TEXT NOT NULL CHECK (statut IN ('EMISE','ENVOYEE','PRETE','DELIVREE','ANNULEE')),
                note_pharmacie TEXT
            )""",
            // Coordination entre médecins : messages et orientations de patients.
            """
            CREATE TABLE IF NOT EXISTS coordination (
                id             INTEGER PRIMARY KEY AUTOINCREMENT,
                de_matricule   TEXT NOT NULL REFERENCES medecins(matricule) ON DELETE CASCADE,
                vers_matricule TEXT NOT NULL REFERENCES medecins(matricule) ON DELETE CASCADE,
                telephone      TEXT REFERENCES patients(telephone) ON DELETE CASCADE,
                type           TEXT NOT NULL CHECK (type IN ('MESSAGE','ORIENTATION')),
                objet          TEXT NOT NULL,
                contenu        TEXT NOT NULL,
                date_heure     TEXT NOT NULL,
                statut         TEXT NOT NULL CHECK (statut IN ('NOUVEAU','LU','ACCEPTE','REFUSE'))
            )""",
            // Index : les listes et le tableau de bord restent instantanés même avec beaucoup de données.
            "CREATE INDEX IF NOT EXISTS idx_rdv_medecin ON rendez_vous(matricule, date_heure)",
            "CREATE INDEX IF NOT EXISTS idx_rdv_patient ON rendez_vous(telephone)",
            "CREATE INDEX IF NOT EXISTS idx_suivi_patient ON suivi(telephone)",
            "CREATE INDEX IF NOT EXISTS idx_ord_medecin ON ordonnances(matricule)",
            "CREATE INDEX IF NOT EXISTS idx_ord_patient ON ordonnances(telephone)",
            "CREATE INDEX IF NOT EXISTS idx_ord_pharmacie ON ordonnances(code_pharmacie, statut)",
            "CREATE INDEX IF NOT EXISTS idx_coord_vers ON coordination(vers_matricule, statut)",
            "CREATE INDEX IF NOT EXISTS idx_coord_de ON coordination(de_matricule)"
        };
        try (Connection c = connect(); Statement s = c.createStatement()) {
            for (String t : tables) s.execute(t);
            // Mise à niveau d'une ancienne base cabinet.db sans la perdre
            ajouterColonneSiAbsente(s, "rendez_vous", "duree_minutes", "INTEGER NOT NULL DEFAULT 30");
            ajouterColonneSiAbsente(s, "comptes", "mdp_temporaire", "INTEGER NOT NULL DEFAULT 1");
            s.execute("INSERT OR IGNORE INTO suivi(matricule, telephone) "
                    + "SELECT DISTINCT matricule, telephone FROM rendez_vous");
            if (!comptesAJour(s)) reconstruireComptes(s);
        } catch (SQLException e) {
            throw traduire(e);
        }
        if (query("SELECT 1 FROM comptes WHERE role = 'ADMIN'", rs -> 1).isEmpty()) {
            CompteDao.creerAdminParDefaut();
        }
    }

    /** L'ancienne table des comptes ne connaît pas le rôle PHARMACIEN (contrainte CHECK). */
    private static boolean comptesAJour(Statement s) throws SQLException {
        try (ResultSet rs = s.executeQuery("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'comptes'")) {
            return !rs.next() || rs.getString(1).contains("PHARMACIEN");
        }
    }

    private static void reconstruireComptes(Statement s) throws SQLException {
        s.execute("ALTER TABLE comptes RENAME TO comptes_old");
        s.execute(COMPTES);
        s.execute("INSERT INTO comptes(login, password_hash, role, matricule, telephone, mdp_temporaire) "
                + "SELECT login, password_hash, role, matricule, telephone, mdp_temporaire FROM comptes_old");
        s.execute("DROP TABLE comptes_old");
    }
}
