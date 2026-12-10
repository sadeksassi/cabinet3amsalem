package com.cabinet.ui;

import com.cabinet.App;
import com.cabinet.db.CompteDao;
import com.cabinet.model.Compte;
import com.cabinet.model.Role;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.util.List;

public final class LoginView {
    private LoginView() {}

    public static Parent create() {
        // --- Panneau de gauche ---
        boolean ministere = CompteDao.adminAutorise();
        Label marque = new Label(ministere ? "Ministère de la Santé" : "Cabinet médical");
        marque.getStyleClass().add("login-brand");
        Label accroche = new Label("Médecins, patients et rendez-vous, au même endroit.");
        accroche.getStyleClass().add("login-tagline");
        accroche.setWrapText(true);
        VBox atouts = new VBox(12,
                atout("Gestion des médecins et des patients"),
                atout("Agenda et suivi des rendez-vous"),
                atout("Ordonnances et coordination entre médecins"),
                atout("Tableau de bord et statistiques"),
                atout("Accès sécurisé selon le rôle"));
        atouts.setPadding(new Insets(20, 0, 0, 0));
        VBox aside = new VBox(14, Ui.avatar(132), marque, accroche, atouts);
        aside.getStyleClass().add("login-aside");
        aside.setAlignment(Pos.CENTER_LEFT);

        // --- Choix du rôle (boutons) ---
        ToggleGroup groupe = new ToggleGroup();
        TilePane roles = new TilePane(8, 8);
        roles.setPrefColumns(2);
        roles.setPrefTileWidth(166);
        // L'espace ministère ne propose que l'administrateur ; l'application distribuée ne le propose jamais.
        List<Role> rolesAffiches = ministere ? List.of(Role.ADMIN) : List.of(Role.MEDECIN, Role.SECRETAIRE, Role.PATIENT, Role.PHARMACIEN);
        for (Role r : rolesAffiches) {
            ToggleButton b = new ToggleButton(r.toString());
            b.setUserData(r);
            b.setToggleGroup(groupe);
            b.getStyleClass().add("segment");
            b.setMaxWidth(Double.MAX_VALUE);
            roles.getChildren().add(b);
        }
        groupe.getToggles().get(0).setSelected(true);
        groupe.selectedToggleProperty().addListener((o, avant, apres) -> {
            if (apres == null) avant.setSelected(true); // toujours un rôle choisi
        });

        TextField login = Ui.champ("Votre identifiant");
        PasswordField motDePasse = new PasswordField();
        motDePasse.setPromptText("Votre mot de passe");

        Label indice = new Label(ministere
                ? "Espace réservé au ministère de la Santé."
                : "Médecins, secrétaires et pharmaciens : identifiants remis par le ministère. Patients : identifiants remis par votre médecin.");
        indice.getStyleClass().add("empty");
        indice.setWrapText(true);

        Label erreur = new Label();
        erreur.getStyleClass().add("error");
        erreur.setWrapText(true);

        Button connexion = Ui.primaire("Se connecter");
        connexion.setDefaultButton(true);
        connexion.setMaxWidth(Double.MAX_VALUE);
        connexion.setOnAction(e -> {
            try {
                Role role = (Role) groupe.getSelectedToggle().getUserData();
                Compte c = CompteDao.login(login.getText().trim(), motDePasse.getText(), role);
                if (c == null) {
                    erreur.setText("Identifiant, mot de passe ou rôle incorrect.");
                    motDePasse.clear();
                } else {
                    App.ouvrirSession(c);
                }
            } catch (RuntimeException ex) {
                erreur.setText(ex.getMessage());
            }
        });

        Label titre = new Label("Connexion");
        titre.getStyleClass().add("login-title");
        VBox carte = new VBox(titre,
                etiquette("Je suis"), roles,
                etiquette("Identifiant"), login,
                etiquette("Mot de passe"), motDePasse,
                new Label(), connexion, erreur, indice);
        carte.getStyleClass().add("login-card");
        carte.setMaxWidth(410);
        carte.setMaxHeight(VBox.USE_PREF_SIZE);

        StackPane droite = new StackPane(carte);
        HBox.setHgrow(droite, Priority.ALWAYS);
        return new HBox(aside, droite);
    }

    private static HBox atout(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().add("login-feature");
        HBox h = new HBox(10, Icones.creer(Icones.VALIDE, 1.0), l);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Label etiquette(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().add("field-label");
        return l;
    }
}
