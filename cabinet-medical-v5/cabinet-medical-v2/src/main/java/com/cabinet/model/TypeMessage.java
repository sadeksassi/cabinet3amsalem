package com.cabinet.model;

public enum TypeMessage {
    MESSAGE("Message"), ORIENTATION("Orientation d'un patient");

    private final String libelle;

    TypeMessage(String libelle) { this.libelle = libelle; }

    @Override
    public String toString() { return libelle; }
}
