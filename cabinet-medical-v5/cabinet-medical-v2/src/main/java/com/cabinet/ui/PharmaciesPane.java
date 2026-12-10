package com.cabinet.ui;

import com.cabinet.db.PharmacieDao;
import com.cabinet.model.Pharmacie;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Annuaire des pharmacies. Le ministère peut le modifier ; médecins et patients le consultent
 * (adresse, téléphone, pharmacies de garde en premier) pour choisir où envoyer une ordonnance.
 */
public final class PharmaciesPane {
    private PharmaciesPane() {}

    public static Node create(boolean modifiable) {
        TableView<Pharmacie> table = Ui.table("Aucune pharmacie trouvée.");
        table.getColumns().addAll(List.of(
                Ui.col("Code", Pharmacie::code),
                Ui.col("Pharmacie", Pharmacie::nom),
                Ui.col("Adresse", Pharmacie::adresse),
                Ui.col("Téléphone", Pharmacie::telephone),
                Ui.col("De garde", (Pharmacie p) -> p.deGarde() ? "Oui" : "Non")));

        ComboBox<PharmacieDao.Critere> critere =
                new ComboBox<>(FXCollections.observableArrayList(PharmacieDao.Critere.values()));
        critere.getSelectionModel().selectFirst();
        TextField recherche = Ui.champ("Tapez pour rechercher…");
        Runnable rafraichir = () -> table.getItems().setAll(recherche.getText().isBlank()
                ? PharmacieDao.toutes()
                : PharmacieDao.rechercher(critere.getValue(), recherche.getText()));
        recherche.textProperty().addListener((o, a, b) -> rafraichir.run());
        critere.setOnAction(e -> rafraichir.run());
        HBox barre = new HBox(8, new Label("Rechercher par"), critere, recherche);
        HBox.setHgrow(recherche, Priority.ALWAYS);

        VBox page = Ui.page();
        page.getChildren().addAll(barre, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        rafraichir.run();
        if (!modifiable) return page;

        // --- Formulaire (ministère) ---
        TextField code = Ui.champ("Code"), nom = Ui.champ("Nom"), adresse = Ui.champ("Adresse"),
                telephone = Ui.champ("Téléphone");
        CheckBox garde = new CheckBox("De garde");

        Runnable vider = () -> {
            table.getSelectionModel().clearSelection();
            Stream.of(code, nom, adresse, telephone).forEach(TextField::clear);
            garde.setSelected(false);
            code.setDisable(false);
        };
        table.getSelectionModel().selectedItemProperty().addListener((o, avant, p) -> {
            if (p == null) return;
            code.setText(p.code());
            code.setDisable(true); // l'identifiant ne se modifie pas
            nom.setText(p.nom());
            adresse.setText(p.adresse());
            telephone.setText(p.telephone());
            garde.setSelected(p.deGarde());
        });
        Supplier<Pharmacie> lire = () -> new Pharmacie(code.getText().trim(), nom.getText().trim(),
                adresse.getText().trim(), telephone.getText().trim(), garde.isSelected());

        Button ajouter = Ui.primaire("Ajouter");
        ajouter.setOnAction(e -> {
            if (Ui.tenter(() -> PharmacieDao.ajouter(lire.get()))) { vider.run(); rafraichir.run(); }
        });
        Button modifier = new Button("Modifier");
        modifier.setOnAction(e -> {
            if (table.getSelectionModel().getSelectedItem() == null) {
                Ui.erreur("Sélectionnez d'abord une pharmacie dans le tableau.");
            } else if (Ui.tenter(() -> PharmacieDao.modifier(lire.get()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button supprimer = Ui.danger("Supprimer");
        supprimer.setOnAction(e -> {
            Pharmacie p = table.getSelectionModel().getSelectedItem();
            if (p == null) {
                Ui.erreur("Sélectionnez d'abord une pharmacie dans le tableau.");
            } else if (Ui.confirmer("Supprimer " + p.nom() + " ?\nSes comptes pharmacien seront supprimés ; "
                    + "les ordonnances en attente redeviendront « Émises ».")
                    && Ui.tenter(() -> PharmacieDao.supprimer(p.code()))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button nouveau = new Button("Vider le formulaire");
        nouveau.setOnAction(e -> vider.run());

        page.getChildren().addAll(Ui.titre("Fiche pharmacie (cliquez une ligne pour la modifier)"),
                Ui.formulaire(code, nom, adresse, telephone, garde, ajouter, modifier, supprimer, nouveau));
        return page;
    }
}
