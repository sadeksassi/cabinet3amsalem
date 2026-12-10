package com.cabinet.model;

public record Medecin(String matricule, String nom, String prenom, String specialite, String telephone) {

    public String nomComplet() { return "Dr " + prenom + " " + nom; }

    @Override
    public String toString() { return matricule + " - " + nomComplet() + " (" + specialite + ")"; }
}
