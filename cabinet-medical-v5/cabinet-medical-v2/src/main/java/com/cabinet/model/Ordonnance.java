package com.cabinet.model;

import java.time.LocalDateTime;

/** pharmacie peut être null tant qu'aucune pharmacie n'a été choisie. */
public record Ordonnance(int id, Medecin medecin, Patient patient, Pharmacie pharmacie, LocalDateTime dateHeure,
                         String contenu, StatutOrdonnance statut, String notePharmacie) {}
