package com.cabinet.model;

public enum StatutMessage {
    NOUVEAU("Nouveau"), LU("Lu"), ACCEPTE("Accepté"), REFUSE("Refusé");

    private final String libelle;

    StatutMessage(String libelle) { this.libelle = libelle; }

    @Override
    public String toString() { return libelle; }
}
