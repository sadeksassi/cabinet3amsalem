package com.cabinet.model;

import java.time.LocalDate;

public record Patient(String telephone, String nom, String prenom, LocalDate dateNaissance) {

    public String nomComplet() { return prenom + " " + nom; }

    @Override
    public String toString() { return nomComplet() + " (" + telephone + ")"; }
}
