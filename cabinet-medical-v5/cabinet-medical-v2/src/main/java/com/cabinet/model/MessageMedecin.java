package com.cabinet.model;

import java.time.LocalDateTime;

/** Message entre confrères. patient n'est renseigné que pour une orientation. */
public record MessageMedecin(int id, Medecin de, Medecin vers, Patient patient, TypeMessage type, String objet,
                             String contenu, LocalDateTime dateHeure, StatutMessage statut) {}
