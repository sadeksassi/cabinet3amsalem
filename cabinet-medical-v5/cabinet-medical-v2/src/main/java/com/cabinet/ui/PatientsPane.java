package com.cabinet.ui;

import com.cabinet.db.CompteDao;
import com.cabinet.db.PatientDao;
import com.cabinet.db.Securite;
import com.cabinet.model.Compte;
import com.cabinet.model.Patient;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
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

/**
 * Patients du médecin (ou de la secrétaire rattachée à ce médecin) : afficher, rechercher, ajouter,
 * modifier, supprimer, et créer le compte de connexion du patient.
 */
public final class PatientsPane {
    private PatientsPane() {}

    public static Node create(Compte courant) {
        String matricule = courant.matricule(); // le médecin, ou le médecin de la secrétaire
        TableView<Patient> table = Ui.table("Aucun patient trouvé.");
        table.getColumns().addAll(List.of(
                Ui.col("Téléphone", Patient::telephone),
                Ui.col("Nom", Patient::nom),
                Ui.col("Prénom", Patient::prenom),
                Ui.col("Date de naissance", (Patient p) -> p.dateNaissance().format(Ui.DATE))));

        ComboBox<PatientDao.Critere> critere =
                new ComboBox<>(FXCollections.observableArrayList(PatientDao.Critere.values()));
        critere.getSelectionModel().selectFirst();
        TextField recherche = Ui.champ("Tapez pour rechercher…");
        Runnable rafraichir = () -> table.getItems().setAll(recherche.getText().isBlank()
                ? PatientDao.tous(matricule)
                : PatientDao.rechercher(critere.getValue(), recherche.getText(), matricule));
        recherche.textProperty().addListener((o, a, b) -> rafraichir.run());
        critere.setOnAction(e -> rafraichir.run());
        HBox barre = new HBox(8, new Label("Rechercher par"), critere, recherche);
        HBox.setHgrow(recherche, Priority.ALWAYS);

        TextField telephone = Ui.champ("Téléphone"), nom = Ui.champ("Nom"), prenom = Ui.champ("Prénom");
        DatePicker naissance = new DatePicker();
        naissance.setPromptText("Date de naissance");

        Runnable vider = () -> {
            table.getSelectionModel().clearSelection();
            Stream.of(telephone, nom, prenom).forEach(TextField::clear);
            naissance.setValue(null);
            telephone.setDisable(false);
        };
        table.getSelectionModel().selectedItemProperty().addListener((o, avant, p) -> {
            if (p == null) return;
            telephone.setText(p.telephone());
            telephone.setDisable(true); // le téléphone est l'identifiant
            nom.setText(p.nom());
            prenom.setText(p.prenom());
            naissance.setValue(p.dateNaissance());
        });
        Supplier<Patient> lire = () -> new Patient(telephone.getText().trim(), nom.getText().trim(),
                prenom.getText().trim(), naissance.getValue());

        Button ajouter = Ui.primaire("Ajouter");
        ajouter.setOnAction(e -> {
            if (Ui.tenter(() -> PatientDao.ajouter(lire.get(), matricule))) { vider.run(); rafraichir.run(); }
        });
        Button modifier = new Button("Modifier");
        modifier.setOnAction(e -> {
            if (table.getSelectionModel().getSelectedItem() == null) {
                Ui.erreur("Sélectionnez d'abord un patient dans le tableau.");
            } else if (Ui.tenter(() -> PatientDao.modifier(lire.get(), matricule))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button supprimer = Ui.danger("Supprimer");
        supprimer.setOnAction(e -> {
            Patient p = table.getSelectionModel().getSelectedItem();
            if (p == null) {
                Ui.erreur("Sélectionnez d'abord un patient dans le tableau.");
            } else if (Ui.confirmer("Retirer " + p.nomComplet() + " de vos patients ?\nVos rendez-vous avec ce patient seront supprimés.")
                    && Ui.tenter(() -> PatientDao.supprimer(p.telephone(), matricule))) {
                vider.run();
                rafraichir.run();
            }
        });
        Button nouveau = new Button("Vider le formulaire");
        nouveau.setOnAction(e -> vider.run());

        // --- Compte de connexion du patient (identifiants remis par le médecin) ---
        Button creerCompte = new Button("Créer le compte du patient");
        creerCompte.setOnAction(e -> {
            Patient p = table.getSelectionModel().getSelectedItem();
            if (p == null) {
                Ui.erreur("Sélectionnez d'abord un patient dans le tableau.");
                return;
            }
            String mdp = Securite.genererTemporaire();
            String[] login = new String[1];
            if (Ui.tenter(() -> login[0] = CompteDao.creerComptePatient(matricule, p.telephone(), mdp))) {
                Ui.information("Compte créé pour " + p.nomComplet() + ".\n\nIdentifiant : " + login[0]
                        + "\nMot de passe temporaire : " + mdp
                        + "\n\nRemettez ces identifiants au patient : il choisira son propre mot de passe à sa première "
                        + "connexion. Ce mot de passe ne sera plus affiché.");
            }
        });
        Button reinitCompte = new Button("Réinitialiser son mot de passe");
        reinitCompte.setOnAction(e -> {
            Patient p = table.getSelectionModel().getSelectedItem();
            if (p == null) {
                Ui.erreur("Sélectionnez d'abord un patient dans le tableau.");
                return;
            }
            String mdp = Securite.genererTemporaire();
            if (Ui.confirmer("Réinitialiser le mot de passe de " + p.nomComplet() + " ?")
                    && Ui.tenter(() -> CompteDao.reinitialiserPatient(matricule, p.telephone(), mdp))) {
                Ui.information("Nouveau mot de passe temporaire pour " + p.nomComplet() + " : " + mdp
                        + "\n\nIl devra le changer à sa prochaine connexion.");
            }
        });

        VBox page = Ui.page();
        page.getChildren().addAll(barre, table,
                Ui.titre("Fiche patient (cliquez une ligne pour la modifier)"),
                Ui.formulaire(telephone, nom, prenom, naissance, ajouter, modifier, supprimer, nouveau),
                Ui.titre("Accès du patient à l'application (sélectionnez le patient)"),
                Ui.formulaire(creerCompte, reinitCompte));
        VBox.setVgrow(table, Priority.ALWAYS);
        rafraichir.run();
        return page;
    }
}
