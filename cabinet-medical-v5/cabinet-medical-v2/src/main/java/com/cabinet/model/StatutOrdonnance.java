package com.cabinet.model;

/** Cycle de vie : Émise (sans pharmacie) → Envoyée → Prête → Délivrée (ou Annulée par le médecin). */
public enum StatutOrdonnance {
    EMISE("Émise"), ENVOYEE("Envoyée"), PRETE("Prête"), DELIVREE("Délivrée"), ANNULEE("Annulée");

    private final String libelle;

    StatutOrdonnance(String libelle) { this.libelle = libelle; }

    @Override
    public String toString() { return libelle; }
}
