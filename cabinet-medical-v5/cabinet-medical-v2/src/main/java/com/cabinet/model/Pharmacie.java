package com.cabinet.model;

public record Pharmacie(String code, String nom, String adresse, String telephone, boolean deGarde) {

    @Override
    public String toString() { return nom + " - " + adresse + (deGarde ? " (de garde)" : ""); }
}
