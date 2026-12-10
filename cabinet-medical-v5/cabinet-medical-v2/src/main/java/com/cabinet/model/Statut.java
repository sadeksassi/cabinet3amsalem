package com.cabinet.model;

public enum Statut {
    PLANIFIE("Planifié"), EFFECTUE("Effectué"), ANNULE("Annulé");

    private final String libelle;

    Statut(String libelle) { this.libelle = libelle; }

    @Override
    public String toString() { return libelle; }
}
