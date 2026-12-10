package com.cabinet.model;

import java.time.LocalDateTime;

public record RendezVous(int id, Medecin medecin, Patient patient, LocalDateTime dateHeure, int dureeMinutes, Statut statut) {}
