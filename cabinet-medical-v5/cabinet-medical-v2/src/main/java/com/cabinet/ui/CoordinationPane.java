package com.cabinet.ui;

import com.cabinet.db.CoordinationDao;
import com.cabinet.db.MedecinDao;
import com.cabinet.db.PatientDao;
import com.cabinet.model.Compte;
import com.cabinet.model.Medecin;
import com.cabinet.model.MessageMedecin;
import com.cabinet.model.Patient;
import com.cabinet.model.StatutMessage;
import com.cabinet.model.TypeMessage;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Coordination entre médecins : messages et orientation d'un patient vers un confrère.
 * Un message s'ouvre en le sélectionnant (il passe alors à « Lu ») ; une orientation s'accepte ou se refuse :
 * si le confrère l'accepte, le patient rejoint sa liste de patients.
 */
public final class CoordinationPane {
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] VUES = {"Messages reçus", "Messages envoyés"};

    private CoordinationPane() {}

    public static Node create(Compte c) {
        String matricule = c.matricule();

        TableView<MessageMedecin> table = Ui.table("Aucun message.");
        table.getColumns().addAll(List.of(
                Ui.col("Date", (MessageMedecin m) -> m.dateHeure().format(DATE_HEURE)),
                Ui.col("De", (MessageMedecin m) -> m.de().nomComplet()),
                Ui.col("À", (MessageMedecin m) -> m.vers().nomComplet()),
                Ui.col("Type", (MessageMedecin m) -> m.type().toString()),
                Ui.col("Objet", MessageMedecin::objet),
                Ui.col("Patient", (MessageMedecin m) -> m.patient() == null ? "" : m.patient().nomComplet()),
                Ui.badge("Statut", (MessageMedecin m) -> m.statut().toString())));
        table.setPrefHeight(230);

        ComboBox<String> vue = new ComboBox<>(FXCollections.observableArrayList(VUES));
        vue.getSelectionModel().selectFirst();
        Runnable rafraichir = () -> table.getItems().setAll(vue.getSelectionModel().getSelectedIndex() == 0
                ? CoordinationDao.recus(matricule)
                : CoordinationDao.envoyes(matricule));

        TextArea detail = new TextArea();
        detail.setEditable(false);
        detail.setWrapText(true);
        detail.setPrefRowCount(7);
        detail.setPromptText("Sélectionnez un message pour le lire.");

        Button accepter = Ui.primaire("Accepter l'orientation");
        Button refuser = Ui.danger("Refuser");
        accepter.setDisable(true);
        refuser.setDisable(true);

        table.getSelectionModel().selectedItemProperty().addListener((obs, avant, m) -> {
            detail.setText(m == null ? "" : resume(m));
            boolean recu = vue.getSelectionModel().getSelectedIndex() == 0;
            boolean repondable = m != null && recu && m.type() == TypeMessage.ORIENTATION
                    && (m.statut() == StatutMessage.NOUVEAU || m.statut() == StatutMessage.LU);
            accepter.setDisable(!repondable);
            refuser.setDisable(!repondable);
            if (m != null && recu && m.statut() == StatutMessage.NOUVEAU) {
                int id = m.id();
                CoordinationDao.marquerLu(id, matricule); // ouvrir un message = le lire
                Platform.runLater(() -> {
                    rafraichir.run();
                    table.getItems().stream().filter(x -> x.id() == id).findFirst()
                            .ifPresent(x -> table.getSelectionModel().select(x));
                });
            }
        });
        vue.setOnAction(e -> rafraichir.run());
        rafraichir.run();

        accepter.setOnAction(e -> repondre(table, matricule, true, rafraichir));
        refuser.setOnAction(e -> repondre(table, matricule, false, rafraichir));

        // --- Nouveau message ---
        ComboBox<Medecin> destinataire = new ComboBox<>(FXCollections.observableArrayList(
                MedecinDao.tous().stream().filter(m -> !m.matricule().equals(matricule)).toList()));
        destinataire.setPromptText("Confrère");
        ComboBox<TypeMessage> type = new ComboBox<>(FXCollections.observableArrayList(TypeMessage.values()));
        type.setValue(TypeMessage.MESSAGE);
        ComboBox<Patient> patient = new ComboBox<>(FXCollections.observableArrayList(PatientDao.tous(matricule)));
        patient.setPromptText("Patient à orienter");
        patient.disableProperty().bind(type.valueProperty().isNotEqualTo(TypeMessage.ORIENTATION));
        TextField objet = Ui.champ("Objet");
        objet.setPrefWidth(320);
        TextArea contenu = new TextArea();
        contenu.setPromptText("Votre message (pour une orientation : motif, antécédents utiles, urgence…)");
        contenu.setWrapText(true);
        contenu.setPrefRowCount(4);

        Button envoyer = Ui.primaire("Envoyer");
        envoyer.setOnAction(e -> {
            Medecin d = destinataire.getValue();
            Patient p = patient.getValue();
            if (Ui.tenter(() -> CoordinationDao.envoyer(matricule, d == null ? null : d.matricule(), type.getValue(),
                    p == null ? null : p.telephone(), objet.getText(), contenu.getText()))) {
                objet.clear();
                contenu.clear();
                patient.setValue(null);
                vue.getSelectionModel().select(1); // on voit le message dans « envoyés »
                rafraichir.run();
            }
        });

        VBox page = Ui.page();
        page.getChildren().addAll(new HBox(8, new Label("Afficher :"), vue), table, detail,
                new HBox(8, accepter, refuser),
                Ui.titre("Nouveau message ou orientation d'un patient"),
                Ui.formulaire(destinataire, type, patient, objet), contenu, new HBox(8, envoyer));
        ScrollPane defilement = new ScrollPane(page);
        defilement.setFitToWidth(true);
        defilement.getStyleClass().add("page-scroll");
        return defilement;
    }

    private static void repondre(TableView<MessageMedecin> table, String matricule, boolean accepter, Runnable rafraichir) {
        MessageMedecin m = table.getSelectionModel().getSelectedItem();
        if (m == null) return;
        String question = accepter
                ? "Accepter ce patient ? Il rejoindra votre liste de patients."
                : "Refuser cette orientation ?";
        if (Ui.confirmer(question) && Ui.tenter(() -> CoordinationDao.repondreOrientation(m.id(), matricule, accepter))) {
            rafraichir.run();
            table.getItems().stream().filter(x -> x.id() == m.id()).findFirst()
                    .ifPresent(x -> table.getSelectionModel().select(x));
        }
    }

    private static String resume(MessageMedecin m) {
        StringBuilder sb = new StringBuilder();
        sb.append(m.type()).append("  -  ").append(m.dateHeure().format(DATE_HEURE)).append("  -  ").append(m.statut()).append("\n");
        sb.append("De : ").append(m.de().nomComplet()).append(" (").append(m.de().specialite())
                .append(")  -  tél. ").append(m.de().telephone()).append("\n");
        sb.append("À : ").append(m.vers().nomComplet()).append(" (").append(m.vers().specialite()).append(")\n");
        if (m.patient() != null) {
            sb.append("Patient : ").append(m.patient().nomComplet()).append("  -  tél. ").append(m.patient().telephone())
                    .append("  -  né(e) le ").append(m.patient().dateNaissance().format(Ui.DATE)).append("\n");
        }
        sb.append("Objet : ").append(m.objet()).append("\n\n").append(m.contenu());
        return sb.toString();
    }
}
