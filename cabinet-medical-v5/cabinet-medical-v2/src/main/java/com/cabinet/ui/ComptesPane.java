package com.cabinet.ui;

import com.cabinet.db.CompteDao;
import com.cabinet.db.MedecinDao;
import com.cabinet.db.PharmacieDao;
import com.cabinet.db.Securite;
import com.cabinet.model.Compte;
import com.cabinet.model.Medecin;
import com.cabinet.model.Pharmacie;
import com.cabinet.model.Role;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Comptes des médecins, secrétaires et pharmaciens (réservé au ministère / administrateur).
 * Le mot de passe est généré : il est affiché une seule fois, à remettre au médecin ou à la secrétaire,
 * qui devra le changer à sa première connexion.
 */
public final class ComptesPane {
    private ComptesPane() {}

    public static Node create(Compte courant) {
        TableView<Compte> table = Ui.table("Aucun compte.");
        table.getColumns().addAll(List.of(
                Ui.col("Identifiant", Compte::login),
                Ui.col("Rôle", (Compte c) -> c.role().toString()),
                Ui.col("Rattachement (médecin / pharmacie)",
                        (Compte c) -> c.matricule() != null ? c.matricule() : c.codePharmacie()),
                Ui.col("Mot de passe", (Compte c) -> c.mdpTemporaire() ? "Temporaire (à changer)" : "Personnel")));
        Runnable rafraichir = () -> table.getItems().setAll(CompteDao.personnel());
        rafraichir.run();

        TextField login = Ui.champ("Identifiant");
        ComboBox<Role> role = new ComboBox<>(FXCollections.observableArrayList(Role.MEDECIN, Role.SECRETAIRE, Role.PHARMACIEN));
        role.setValue(Role.MEDECIN);
        ComboBox<Medecin> medecin = new ComboBox<>(FXCollections.observableArrayList(MedecinDao.tous()));
        medecin.setPromptText("Médecin (compte ou rattachement)");
        medecin.disableProperty().bind(role.valueProperty().isEqualTo(Role.PHARMACIEN));
        ComboBox<Pharmacie> pharmacie = new ComboBox<>(FXCollections.observableArrayList(PharmacieDao.toutes()));
        pharmacie.setPromptText("Pharmacie du pharmacien");
        pharmacie.disableProperty().bind(role.valueProperty().isNotEqualTo(Role.PHARMACIEN));

        Button creer = Ui.primaire("Créer le compte");
        creer.setOnAction(e -> {
            String matricule = medecin.getValue() == null ? null : medecin.getValue().matricule();
            String code = pharmacie.getValue() == null ? null : pharmacie.getValue().code();
            String mdp = Securite.genererTemporaire();
            String identifiant = login.getText().trim();
            if (Ui.tenter(() -> CompteDao.ajouterPersonnel(identifiant, mdp, role.getValue(), matricule, code))) {
                Ui.information("Compte créé.\n\nIdentifiant : " + identifiant + "\nMot de passe temporaire : " + mdp
                        + "\n\nÀ remettre à l'intéressé(e) : il (elle) devra choisir son propre mot de passe à la première "
                        + "connexion. Ce mot de passe ne sera plus affiché.");
                login.clear();
                rafraichir.run();
            }
        });
        Button reinit = new Button("Réinitialiser le mot de passe");
        reinit.setOnAction(e -> {
            Compte c = table.getSelectionModel().getSelectedItem();
            if (c == null) {
                Ui.erreur("Sélectionnez d'abord un compte.");
            } else if (c.role() == Role.ADMIN) {
                Ui.erreur("Le mot de passe de l'administrateur se change via « Changer le mot de passe ».");
            } else {
                String mdp = Securite.genererTemporaire();
                if (Ui.confirmer("Réinitialiser le mot de passe de « " + c.login() + " » ?")
                        && Ui.tenter(() -> CompteDao.reinitialiserPersonnel(c.login(), mdp))) {
                    Ui.information("Nouveau mot de passe temporaire pour « " + c.login() + " » : " + mdp
                            + "\n\nIl devra être changé à la prochaine connexion.");
                    rafraichir.run();
                }
            }
        });
        Button supprimer = Ui.danger("Supprimer le compte");
        supprimer.setOnAction(e -> {
            Compte c = table.getSelectionModel().getSelectedItem();
            if (c == null) {
                Ui.erreur("Sélectionnez d'abord un compte.");
            } else if (c.login().equals(courant.login())) {
                Ui.erreur("Vous ne pouvez pas supprimer votre propre compte.");
            } else if (Ui.confirmer("Supprimer le compte « " + c.login() + " » ?")
                    && Ui.tenter(() -> CompteDao.supprimer(c.login()))) {
                rafraichir.run();
            }
        });

        VBox page = Ui.page();
        page.getChildren().addAll(table, Ui.titre("Nouveau compte médecin, secrétaire ou pharmacien"),
                Ui.formulaire(login, role, medecin, pharmacie, creer, reinit, supprimer));
        VBox.setVgrow(table, Priority.ALWAYS);
        return page;
    }
}
