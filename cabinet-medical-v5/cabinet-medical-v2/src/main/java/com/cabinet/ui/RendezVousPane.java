package com.cabinet.ui;

import com.cabinet.db.MedecinDao;
import com.cabinet.db.PatientDao;
import com.cabinet.db.RendezVousDao;
import com.cabinet.model.Compte;
import com.cabinet.model.Medecin;
import com.cabinet.model.Patient;
import com.cabinet.model.RendezVous;
import com.cabinet.model.Role;
import com.cabinet.model.Statut;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Rendez-vous : enregistrer, modifier la date ou le statut, afficher avec infos médecin + patient.
 * Médecin et secrétaire : les rendez-vous du médecin. Patient : ses rendez-vous (avec la durée), en lecture seule.
 */
public final class RendezVousPane {
    private RendezVousPane() {}

    private static final String[] FILTRES = {"En cours (planifiés)", "Effectués", "Annulés", "Tous"};

    public static Node create(Compte courant) {
        String filtreMedecin = courant.role() == Role.MEDECIN || courant.role() == Role.SECRETAIRE
                ? courant.matricule() : null;
        String filtrePatient = courant.role() == Role.PATIENT ? courant.telephone() : null;

        TableView<RendezVous> table = Ui.table("Aucun rendez-vous.");
        table.getColumns().addAll(List.of(
                Ui.col("Date", (RendezVous r) -> r.dateHeure().toLocalDate().format(Ui.DATE_LONGUE)),
                Ui.col("Heure", (RendezVous r) -> r.dateHeure().toLocalTime().toString()),
                Ui.col("Durée", (RendezVous r) -> r.dureeMinutes() + " min"),
                Ui.col("Matricule", (RendezVous r) -> r.medecin().matricule()),
                Ui.col("Médecin", (RendezVous r) -> r.medecin().nomComplet()),
                Ui.col("Spécialité", (RendezVous r) -> r.medecin().specialite()),
                Ui.col("Tél. médecin", (RendezVous r) -> r.medecin().telephone()),
                Ui.col("Patient", (RendezVous r) -> r.patient().nomComplet()),
                Ui.col("Tél. patient", (RendezVous r) -> r.patient().telephone()),
                Ui.badge("Statut", (RendezVous r) -> r.statut().toString())));

        ComboBox<String> filtre = new ComboBox<>(FXCollections.observableArrayList(FILTRES));
        filtre.getSelectionModel().selectFirst();
        Runnable rafraichir = () -> {
            int i = filtre.getSelectionModel().getSelectedIndex();
            Statut statut = i < Statut.values().length ? Statut.values()[i] : null;
            table.getItems().setAll(RendezVousDao.lister(filtreMedecin, filtrePatient, statut));
        };
        filtre.setOnAction(e -> rafraichir.run());

        VBox page = Ui.page();
        page.getChildren().addAll(new HBox(8, new Label("Afficher :"), filtre), table);
        VBox.setVgrow(table, Priority.ALWAYS);
        rafraichir.run();
        if (courant.role() == Role.PATIENT) return page; // lecture seule

        // --- Formulaire ---
        ComboBox<Medecin> medecin = new ComboBox<>(FXCollections.observableArrayList(
                filtreMedecin == null ? MedecinDao.tous() : List.of(MedecinDao.parMatricule(filtreMedecin))));
        medecin.setPromptText("Médecin");
        if (filtreMedecin != null) medecin.getSelectionModel().selectFirst();
        ComboBox<Patient> patient = new ComboBox<>(FXCollections.observableArrayList(
                filtreMedecin == null ? List.<Patient>of() : PatientDao.tous(filtreMedecin)));
        patient.setPromptText("Patient");
        DatePicker date = new DatePicker(LocalDate.now().plusDays(1));
        ComboBox<LocalTime> heure = Ui.heures();
        ComboBox<Integer> duree = new ComboBox<>(FXCollections.observableArrayList(15, 20, 30, 45, 60, 90));
        duree.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer n) { return n == null ? "" : n + " min"; }

            @Override
            public Integer fromString(String texte) { return null; }
        });
        duree.setPromptText("Durée");
        duree.setValue(30);
        ComboBox<Statut> statut = new ComboBox<>(FXCollections.observableArrayList(Statut.values()));
        statut.setPromptText("Statut");
        statut.setDisable(true); // un nouveau rendez-vous est toujours "Planifié"

        Runnable vider = () -> {
            table.getSelectionModel().clearSelection();
            if (filtreMedecin == null) medecin.setValue(null);
            patient.setValue(null);
            heure.setValue(null);
            duree.setValue(30);
            statut.setValue(null);
            medecin.setDisable(filtreMedecin != null);
            patient.setDisable(false);
            statut.setDisable(true);
        };
        vider.run();

        table.getSelectionModel().selectedItemProperty().addListener((o, avant, r) -> {
            if (r == null) return;
            medecin.getItems().stream().filter(m -> m.matricule().equals(r.medecin().matricule()))
                    .findFirst().ifPresent(medecin::setValue);
            patient.getItems().stream().filter(p -> p.telephone().equals(r.patient().telephone()))
                    .findFirst().ifPresent(patient::setValue);
            date.setValue(r.dateHeure().toLocalDate());
            heure.setValue(r.dateHeure().toLocalTime());
            duree.setValue(r.dureeMinutes());
            statut.setValue(r.statut());
            medecin.setDisable(true); // on ne modifie que la date et le statut
            patient.setDisable(true);
            statut.setDisable(false);
        });

        Button enregistrer = Ui.primaire("Enregistrer le rendez-vous");
        enregistrer.setOnAction(e -> {
            Medecin m = medecin.getValue();
            Patient p = patient.getValue();
            if (m == null || p == null || date.getValue() == null || heure.getValue() == null || duree.getValue() == null) {
                Ui.erreur("Choisissez le médecin, le patient, la date, l'heure et la durée.");
            } else if (Ui.tenter(() -> RendezVousDao.ajouter(m.matricule(), p.telephone(),
                    LocalDateTime.of(date.getValue(), heure.getValue()), duree.getValue()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button modifier = new Button("Modifier date / durée / statut");
        modifier.setOnAction(e -> {
            RendezVous r = table.getSelectionModel().getSelectedItem();
            if (r == null) {
                Ui.erreur("Sélectionnez d'abord un rendez-vous dans le tableau.");
            } else if (date.getValue() == null || heure.getValue() == null || duree.getValue() == null || statut.getValue() == null) {
                Ui.erreur("La date, l'heure, la durée et le statut sont obligatoires.");
            } else if (Ui.tenter(() -> RendezVousDao.modifier(r.id(), r.medecin().matricule(),
                    LocalDateTime.of(date.getValue(), heure.getValue()), duree.getValue(), statut.getValue()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button nouveau = new Button("Nouveau");
        nouveau.setOnAction(e -> vider.run());

        page.getChildren().addAll(
                Ui.titre("Rendez-vous (cliquez une ligne pour changer sa date, sa durée ou son statut)"),
                Ui.formulaire(medecin, patient, date, heure, duree, statut, enregistrer, modifier, nouveau));
        return page;
    }
}
