package com.cabinet.model;

/**
 * Compte de connexion.
 * - MEDECIN : matricule = son propre matricule.
 * - SECRETAIRE : matricule = le médecin auprès duquel elle travaille.
 * - PATIENT : telephone = son identifiant patient.
 * - PHARMACIEN : codePharmacie = la pharmacie où il travaille.
 * mdpTemporaire = true tant que l'utilisateur n'a pas choisi son propre mot de passe.
 */
public record Compte(String login, Role role, String matricule, String telephone, String codePharmacie,
                     boolean mdpTemporaire) {}
