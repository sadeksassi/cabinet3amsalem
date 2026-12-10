package com.cabinet.ui;

import com.cabinet.App;
import com.cabinet.db.CompteDao;
import com.cabinet.model.Compte;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;

/** Changement de mot de passe. Obligatoire à la première connexion (mot de passe remis par un tiers). */
public final class MotDePasseDialog {
    private MotDePasseDialog() {}

    /** Retourne true si le mot de passe a été changé. */
    public static boolean afficher(Compte c, boolean obligatoire) {
        Dialog<Boolean> d = new Dialog<>();
        d.setTitle("Changer le mot de passe");
        d.setHeaderText(obligatoire
                ? "Votre mot de passe est temporaire : choisissez le vôtre pour continuer."
                : null);
        d.getDialogPane().getStylesheets().add(App.CSS);
        ButtonType ok = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().add(ok);
        if (!obligatoire) d.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);

        PasswordField ancien = new PasswordField();
        PasswordField nouveau = new PasswordField();
        PasswordField confirmation = new PasswordField();
        Label erreur = new Label();
        erreur.getStyleClass().add("error");
        erreur.setWrapText(true);
        VBox contenu = new VBox(8,
                new Label("Mot de passe actuel"), ancien,
                new Label("Nouveau mot de passe (6 caractères minimum)"), nouveau,
                new Label("Confirmer le nouveau mot de passe"), confirmation,
                erreur);
        contenu.setPadding(new Insets(10));
        d.getDialogPane().setContent(contenu);

        Button boutonOk = (Button) d.getDialogPane().lookupButton(ok);
        boutonOk.addEventFilter(ActionEvent.ACTION, ev -> {
            if (!nouveau.getText().equals(confirmation.getText())) {
                erreur.setText("La confirmation ne correspond pas au nouveau mot de passe.");
                ev.consume();
                return;
            }
            try {
                CompteDao.changerMotDePasse(c.login(), ancien.getText(), nouveau.getText());
            } catch (RuntimeException ex) {
                erreur.setText(ex.getMessage());
                ev.consume();
            }
        });
        d.setResultConverter(bouton -> bouton == ok);
        return d.showAndWait().orElse(false);
    }
}
