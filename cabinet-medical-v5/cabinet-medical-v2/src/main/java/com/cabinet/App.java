package com.cabinet;

import com.cabinet.db.Db;
import com.cabinet.model.Compte;
import com.cabinet.ui.ComptesPane;
import com.cabinet.ui.Icones;
import com.cabinet.db.CompteDao;
import com.cabinet.ui.LoginView;
import com.cabinet.ui.MedecinsPane;
import com.cabinet.ui.MotDePasseDialog;
import com.cabinet.ui.CoordinationPane;
import com.cabinet.ui.OrdonnancesPane;
import com.cabinet.ui.PharmaciesPane;
import com.cabinet.ui.PatientsPane;
import com.cabinet.ui.RendezVousPane;
import com.cabinet.ui.TableauDeBordPane;
import com.cabinet.ui.Ui;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Supplier;

public class App extends Application {
    /** Feuille de style de toute l'application : src/main/resources/com/cabinet/styles.css */
    public static final String CSS = App.class.getResource("/com/cabinet/styles.css").toExternalForm();

    private static Scene scene;

    @Override
    public void start(Stage stage) {
        Db.init();
        scene = new Scene(LoginView.create(), 1240, 760);
        scene.getStylesheets().add(CSS);
        stage.setTitle(CompteDao.adminAutorise() ? "Ministère de la Santé - Administration" : "Gestion de Cabinet Médical");
        stage.setMinWidth(1000);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
    }

    public static void afficherLogin() {
        scene.setRoot(LoginView.create());
    }

    /** Menu latéral + barre du haut, avec les pages autorisées pour le rôle connecté. */
    public static void ouvrirSession(Compte compte) {
        // Mot de passe remis par un tiers (ministère ou médecin) : on exige d'en choisir un nouveau.
        if (compte.mdpTemporaire() && !MotDePasseDialog.afficher(compte, true)) {
            afficherLogin();
            return;
        }
        Compte c = compte;
        // --- En-tête du menu : image du médecin + nom ---
        Label marque = new Label("Cabinet médical");
        marque.getStyleClass().add("brand");
        Label sousMarque = new Label(switch (c.role()) {
            case ADMIN -> "Ministère de la Santé";
            case PATIENT -> "Espace patient";
            case PHARMACIEN -> "Espace pharmacie";
            default -> "Espace de gestion";
        });
        sousMarque.getStyleClass().add("brand-sub");
        VBox tete = new VBox(Ui.avatar(92), marque, sousMarque);
        tete.getStyleClass().add("sidebar-head");
        Label section = new Label("MENU");
        section.getStyleClass().add("nav-section");
        VBox menu = new VBox(tete, section);
        menu.getStyleClass().add("sidebar");

        // --- Barre du haut ---
        Label titrePage = new Label();
        titrePage.getStyleClass().add("page-title");
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH));
        Label sousTitre = new Label(Character.toUpperCase(date.charAt(0)) + date.substring(1));
        sousTitre.getStyleClass().add("page-subtitle");
        Label puce = new Label(c.role().toString());
        puce.getStyleClass().add("role-chip");
        Region e1 = new Region();
        HBox.setHgrow(e1, Priority.ALWAYS);
        HBox barre = new HBox(new VBox(2, titrePage, sousTitre), e1, puce);
        barre.getStyleClass().add("topbar");

        BorderPane zone = new BorderPane();
        zone.setTop(barre);
        ToggleGroup groupe = new ToggleGroup();

        entree(menu, groupe, zone, titrePage, "Tableau de bord", Icones.TABLEAU, () -> TableauDeBordPane.create(c));
        switch (c.role()) {
            case ADMIN -> { // ministère : médecins et comptes du personnel, jamais les données des patients
                entree(menu, groupe, zone, titrePage, "Médecins", Icones.MEDECIN, () -> MedecinsPane.create(true));
                entree(menu, groupe, zone, titrePage, "Pharmacies", Icones.PHARMACIE, () -> PharmaciesPane.create(true));
                entree(menu, groupe, zone, titrePage, "Comptes", Icones.COMPTES, () -> ComptesPane.create(c));
            }
            case SECRETAIRE -> {
                entree(menu, groupe, zone, titrePage, "Rendez-vous", Icones.CALENDRIER, () -> RendezVousPane.create(c));
                entree(menu, groupe, zone, titrePage, "Patients", Icones.PATIENTS, () -> PatientsPane.create(c));
            }
            case MEDECIN -> {
                entree(menu, groupe, zone, titrePage, "Mes rendez-vous", Icones.CALENDRIER, () -> RendezVousPane.create(c));
                entree(menu, groupe, zone, titrePage, "Mes patients", Icones.PATIENTS, () -> PatientsPane.create(c));
                entree(menu, groupe, zone, titrePage, "Ordonnances", Icones.ORDONNANCE, () -> OrdonnancesPane.create(c));
                entree(menu, groupe, zone, titrePage, "Coordination", Icones.MESSAGE, () -> CoordinationPane.create(c));
                entree(menu, groupe, zone, titrePage, "Pharmacies", Icones.PHARMACIE, () -> PharmaciesPane.create(false));
            }
            case PATIENT -> {
                entree(menu, groupe, zone, titrePage, "Mes rendez-vous", Icones.CALENDRIER, () -> RendezVousPane.create(c));
                entree(menu, groupe, zone, titrePage, "Mes médecins", Icones.MEDECIN, () -> MedecinsPane.duPatient(c.telephone()));
                entree(menu, groupe, zone, titrePage, "Mes ordonnances", Icones.ORDONNANCE, () -> OrdonnancesPane.create(c));
                entree(menu, groupe, zone, titrePage, "Pharmacies", Icones.PHARMACIE, () -> PharmaciesPane.create(false));
            }
            case PHARMACIEN -> entree(menu, groupe, zone, titrePage, "Ordonnances reçues", Icones.ORDONNANCE,
                    () -> OrdonnancesPane.create(c));
        }

        // --- Bas du menu : utilisateur connecté + déconnexion ---
        Region espace = new Region();
        VBox.setVgrow(espace, Priority.ALWAYS);
        Label initiale = new Label(c.login().substring(0, 1).toUpperCase());
        initiale.getStyleClass().add("user-initial");
        Label nom = new Label(c.login());
        nom.getStyleClass().add("user-name");
        Label role = new Label(c.role().toString());
        role.getStyleClass().add("user-role");
        HBox utilisateur = new HBox(initiale, new VBox(1, nom, role));
        utilisateur.getStyleClass().add("user-box");
        Button deconnexion = new Button("Se déconnecter");
        deconnexion.getStyleClass().add("logout");
        deconnexion.setMaxWidth(Double.MAX_VALUE);
        deconnexion.setOnAction(e -> afficherLogin());
        Button motDePasse = new Button("Changer le mot de passe");
        motDePasse.getStyleClass().add("logout");
        motDePasse.setMaxWidth(Double.MAX_VALUE);
        motDePasse.setOnAction(e -> MotDePasseDialog.afficher(c, false));
        menu.getChildren().addAll(espace, utilisateur, motDePasse, deconnexion);

        BorderPane racine = new BorderPane(zone);
        racine.setLeft(menu);
        scene.setRoot(racine);
        ((ToggleButton) groupe.getToggles().get(0)).fire();
    }

    private static void entree(VBox menu, ToggleGroup groupe, BorderPane zone, Label titrePage,
                               String titre, String icone, Supplier<Node> contenu) {
        ToggleButton b = new ToggleButton(titre, Icones.creer(icone, 1.0));
        b.setToggleGroup(groupe);
        b.getStyleClass().add("nav");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> {
            b.setSelected(true);
            titrePage.setText(titre);
            zone.setCenter(contenu.get()); // rechargé à chaque ouverture : données à jour
        });
        menu.getChildren().add(b);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
