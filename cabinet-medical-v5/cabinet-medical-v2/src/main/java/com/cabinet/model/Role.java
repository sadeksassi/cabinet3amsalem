package com.cabinet.model;

public enum Role {
    ADMIN("Administrateur"),
    MEDECIN("Médecin"),
    SECRETAIRE("Secrétaire"),
    PATIENT("Patient"),
    PHARMACIEN("Pharmacien");

    private final String libelle;

    Role(String libelle) { this.libelle = libelle; }

    @Override
    public String toString() { return libelle; }
}
