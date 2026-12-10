package com.cabinet.db;

import com.cabinet.model.Compte;
import com.cabinet.model.Role;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Authentification et gestion des comptes.
 * Qui crée quoi :
 *  - le ministère (ADMIN) crée les comptes MEDECIN et SECRETAIRE ;
 *  - le médecin (ou sa secrétaire) crée le compte de ses patients.
 */
public final class CompteDao {
    /** Vrai uniquement quand l'application est lancée par LauncherMinistere. */
    private static boolean adminAutorise = false;

    private CompteDao() {}

    public static void autoriserAdmin(boolean oui) { adminAutorise = oui; }

    public static boolean adminAutorise() { return adminAutorise; }

    private static Compte map(ResultSet rs) throws SQLException {
        return new Compte(rs.getString("login"), Role.valueOf(rs.getString("role")),
                rs.getString("matricule"), rs.getString("telephone"), rs.getString("code_pharmacie"),
                rs.getInt("mdp_temporaire") == 1);
    }

    /** Retourne le compte si login + mot de passe + rôle sont corrects, sinon null. */
    public static Compte login(String login, String motDePasse, Role role) {
        // L'espace ministère n'accepte que l'admin ; l'application des médecins/patients ne l'accepte jamais.
        if ((role == Role.ADMIN) != adminAutorise) return null;
        return Db.query("SELECT * FROM comptes WHERE login = ? AND role = ?",
                        rs -> Securite.verifier(motDePasse, rs.getString("password_hash")) ? map(rs) : null,
                        login, role.name())
                .stream().filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Comptes gérés par le ministère (les comptes patients lui restent invisibles). */
    public static List<Compte> personnel() {
        return Db.query("SELECT * FROM comptes WHERE role <> 'PATIENT' ORDER BY role, login", CompteDao::map);
    }

    /** Compte de connexion d'un patient, ou null s'il n'en a pas encore. */
    public static Compte duPatient(String telephone) {
        List<Compte> l = Db.query("SELECT * FROM comptes WHERE role = 'PATIENT' AND telephone = ?",
                CompteDao::map, telephone);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Compte admin initial (admin / admin123) : le mot de passe doit être changé à la première connexion. */
    static void creerAdminParDefaut() {
        inserer("admin", "admin123", Role.ADMIN, null, null, null);
    }

    // ---------- Ministère : médecins et secrétaires ----------

    /** matricule : médecin du compte (ou de la secrétaire) ; codePharmacie : pharmacie du pharmacien. */
    public static void ajouterPersonnel(String login, String motDePasse, Role role, String matricule, String codePharmacie) {
        if (role == Role.PHARMACIEN) {
            if (codePharmacie == null) throw new IllegalArgumentException("Choisissez la pharmacie du pharmacien.");
            inserer(login, motDePasse, role, null, null, codePharmacie);
        } else if (role == Role.MEDECIN || role == Role.SECRETAIRE) {
            if (matricule == null) {
                throw new IllegalArgumentException(role == Role.MEDECIN
                        ? "Choisissez le médecin lié au compte."
                        : "Choisissez le médecin auprès duquel travaille la secrétaire.");
            }
            inserer(login, motDePasse, role, matricule, null, null);
        } else {
            throw new IllegalArgumentException("Le ministère crée des comptes médecin, secrétaire ou pharmacien.");
        }
    }

    public static void reinitialiserPersonnel(String login, String motDePasse) {
        verifierMotDePasse(motDePasse);
        int n = Db.update("UPDATE comptes SET password_hash = ?, mdp_temporaire = 1 "
                + "WHERE login = ? AND role IN ('MEDECIN', 'SECRETAIRE', 'PHARMACIEN')", Securite.hacher(motDePasse), login);
        if (n == 0) throw new IllegalStateException("Compte introuvable.");
    }

    public static void supprimer(String login) {
        Db.update("DELETE FROM comptes WHERE login = ?", login);
    }

    // ---------- Médecin : comptes de ses patients ----------

    /** Crée le compte du patient (identifiant = son téléphone) et retourne l'identifiant. */
    public static String creerComptePatient(String matriculeMedecin, String telephone, String motDePasse) {
        verifierSuivi(matriculeMedecin, telephone);
        if (duPatient(telephone) != null) {
            throw new IllegalStateException("Ce patient a déjà un compte. Utilisez « Réinitialiser le mot de passe » s'il l'a oublié.");
        }
        String login = telephone.replace(" ", "");
        inserer(login, motDePasse, Role.PATIENT, null, telephone, null);
        return login;
    }

    public static void reinitialiserPatient(String matriculeMedecin, String telephone, String motDePasse) {
        verifierSuivi(matriculeMedecin, telephone);
        verifierMotDePasse(motDePasse);
        int n = Db.update("UPDATE comptes SET password_hash = ?, mdp_temporaire = 1 "
                + "WHERE role = 'PATIENT' AND telephone = ?", Securite.hacher(motDePasse), telephone);
        if (n == 0) throw new IllegalStateException("Ce patient n'a pas encore de compte.");
    }

    // ---------- Tous les utilisateurs ----------

    /** Changement de mot de passe par l'utilisateur lui-même (supprime l'état « temporaire »). */
    public static void changerMotDePasse(String login, String ancien, String nouveau) {
        List<String> hash = Db.query("SELECT password_hash FROM comptes WHERE login = ?",
                rs -> rs.getString(1), login);
        if (hash.isEmpty() || !Securite.verifier(ancien, hash.get(0))) {
            throw new IllegalArgumentException("Le mot de passe actuel est incorrect.");
        }
        verifierMotDePasse(nouveau);
        if (nouveau.equals(ancien)) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit être différent de l'ancien.");
        }
        Db.update("UPDATE comptes SET password_hash = ?, mdp_temporaire = 0 WHERE login = ?",
                Securite.hacher(nouveau), login);
    }

    // ---------- interne ----------

    private static void verifierSuivi(String matriculeMedecin, String telephone) {
        if (!PatientDao.estSuivi(matriculeMedecin, telephone)) {
            throw new IllegalStateException("Ce patient n'est pas suivi par votre cabinet.");
        }
    }

    private static void verifierMotDePasse(String motDePasse) {
        if (motDePasse == null || motDePasse.length() < 6) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 6 caractères.");
        }
    }

    private static void inserer(String login, String motDePasse, Role role, String matricule, String telephone,
                                String codePharmacie) {
        Db.obligatoire(login);
        verifierMotDePasse(motDePasse);
        Db.update("INSERT INTO comptes(login, password_hash, role, matricule, telephone, code_pharmacie, mdp_temporaire) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 1)",
                login.trim(), Securite.hacher(motDePasse), role.name(), matricule, telephone, codePharmacie);
    }
}
