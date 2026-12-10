package com.cabinet.ui;

import com.cabinet.db.MedecinDao;
import com.cabinet.model.Medecin;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Afficher, rechercher, ajouter, modifier et supprimer des médecins. */
public final class MedecinsPane {
    private MedecinsPane() {}

    /** Vue du patient : uniquement les médecins qui le suivent (lecture seule). */
    public static Node duPatient(String telephone) {
        TableView<Medecin> table = Ui.table("Aucun médecin ne vous suit pour l'instant.");
        table.getColumns().addAll(List.of(
                Ui.col("Matricule", Medecin::matricule),
                Ui.col("Nom", Medecin::nom),
                Ui.col("Prénom", Medecin::prenom),
                Ui.col("Spécialité", Medecin::specialite),
                Ui.col("Téléphone", Medecin::telephone)));
        table.getItems().setAll(MedecinDao.duPatient(telephone));
        VBox page = Ui.page();
        page.getChildren().add(table);
        VBox.setVgrow(table, Priority.ALWAYS);
        return page;
    }

    public static Node create(boolean modifiable) {
        TableView<Medecin> table = Ui.table("Aucun médecin trouvé.");
        table.getColumns().addAll(List.of(
                Ui.col("Matricule", Medecin::matricule),
                Ui.col("Nom", Medecin::nom),
                Ui.col("Prénom", Medecin::prenom),
                Ui.col("Spécialité", Medecin::specialite),
                Ui.col("Téléphone", Medecin::telephone)));

        // --- Recherche (en direct) ---
        ComboBox<MedecinDao.Critere> critere =
                new ComboBox<>(FXCollections.observableArrayList(MedecinDao.Critere.values()));
        critere.getSelectionModel().selectFirst();
        TextField recherche = Ui.champ("Tapez pour rechercher…");
        Runnable rafraichir = () -> table.getItems().setAll(recherche.getText().isBlank()
                ? MedecinDao.tous()
                : MedecinDao.rechercher(critere.getValue(), recherche.getText()));
        recherche.textProperty().addListener((o, a, b) -> rafraichir.run());
        critere.setOnAction(e -> rafraichir.run());
        HBox barre = new HBox(8, new Label("Rechercher par"), critere, recherche);
        HBox.setHgrow(recherche, Priority.ALWAYS);

        VBox page = Ui.page();
        page.getChildren().addAll(barre, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        rafraichir.run();
        if (!modifiable) return page;

        // --- Formulaire ---
        TextField matricule = Ui.champ("Matricule"), nom = Ui.champ("Nom"),
                prenom = Ui.champ("Prénom"), telephone = Ui.champ("Téléphone");
        ComboBox<String> specialite = new ComboBox<>(FXCollections.observableArrayList(
                "Généraliste", "Cardiologue", "Pédiatre", "Dermatologue", "Gynécologue", "Ophtalmologue"));
        specialite.setEditable(true);
        specialite.setPromptText("Spécialité");

        Runnable vider = () -> {
            table.getSelectionModel().clearSelection();
            Stream.of(matricule, nom, prenom, telephone).forEach(TextField::clear);
            specialite.setValue(null);
            specialite.getEditor().clear();
            matricule.setDisable(false);
        };
        table.getSelectionModel().selectedItemProperty().addListener((o, avant, m) -> {
            if (m == null) return;
            matricule.setText(m.matricule());
            matricule.setDisable(true); // l'identifiant ne se modifie pas
            nom.setText(m.nom());
            prenom.setText(m.prenom());
            specialite.setValue(m.specialite());
            telephone.setText(m.telephone());
        });
        Supplier<Medecin> lire = () -> new Medecin(matricule.getText().trim(), nom.getText().trim(),
                prenom.getText().trim(), specialite.getEditor().getText().trim(), telephone.getText().trim());

        Button ajouter = Ui.primaire("Ajouter");
        ajouter.setOnAction(e -> {
            if (Ui.tenter(() -> MedecinDao.ajouter(lire.get()))) { vider.run(); rafraichir.run(); }
        });
        Button modifier = new Button("Modifier");
        modifier.setOnAction(e -> {
            if (table.getSelectionModel().getSelectedItem() == null) {
                Ui.erreur("Sélectionnez d'abord un médecin dans le tableau.");
            } else if (Ui.tenter(() -> MedecinDao.modifier(lire.get()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button supprimer = Ui.danger("Supprimer");
        supprimer.setOnAction(e -> {
            Medecin m = table.getSelectionModel().getSelectedItem();
            if (m == null) {
                Ui.erreur("Sélectionnez d'abord un médecin dans le tableau.");
            } else if (Ui.confirmer("Supprimer " + m.nomComplet() + " ?\nSes rendez-vous et son compte seront aussi supprimés.")
                    && Ui.tenter(() -> MedecinDao.supprimer(m.matricule()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button nouveau = new Button("Vider le formulaire");
        nouveau.setOnAction(e -> vider.run());

        FlowPane form = Ui.formulaire(matricule, nom, prenom, specialite, telephone,
                ajouter, modifier, supprimer, nouveau);
        page.getChildren().addAll(Ui.titre("Fiche médecin (cliquez une ligne pour la modifier)"), form);
        return page;
    }
}
