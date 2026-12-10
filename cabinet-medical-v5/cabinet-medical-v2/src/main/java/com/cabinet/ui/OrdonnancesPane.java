package com.cabinet.ui;

import com.cabinet.db.OrdonnanceDao;
import com.cabinet.db.PatientDao;
import com.cabinet.db.PharmacieDao;
import com.cabinet.model.Compte;
import com.cabinet.model.Ordonnance;
import com.cabinet.model.Patient;
import com.cabinet.model.Pharmacie;
import com.cabinet.model.StatutOrdonnance;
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
 * Ordonnances, vues selon le rôle :
 * médecin (émet, choisit éventuellement la pharmacie, annule), patient (choisit la pharmacie, suit l'état),
 * pharmacien (prépare, signale « prête », délivre, laisse une note).
 */
public final class OrdonnancesPane {
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private OrdonnancesPane() {}

    public static Node create(Compte c) {
        return switch (c.role()) {
            case MEDECIN -> medecin(c);
            case PATIENT -> patient(c);
            case PHARMACIEN -> pharmacien(c);
            default -> Ui.page();
        };
    }

    // ---------------------------------------------------------------- médecin

    private static Node medecin(Compte c) {
        String matricule = c.matricule();
        TableView<Ordonnance> table = Ui.table("Aucune ordonnance.");
        table.getColumns().addAll(List.of(
                Ui.col("Date", (Ordonnance o) -> o.dateHeure().format(DATE_HEURE)),
                Ui.col("Patient", (Ordonnance o) -> o.patient().nomComplet()),
                Ui.col("Pharmacie", (Ordonnance o) -> o.pharmacie() == null ? "À choisir" : o.pharmacie().nom()),
                Ui.col("Tél. pharmacie", (Ordonnance o) -> o.pharmacie() == null ? "" : o.pharmacie().telephone()),
                Ui.badge("Statut", (Ordonnance o) -> o.statut().toString())));
        table.setPrefHeight(230);
        TextArea detail = zoneDetail();
        table.getSelectionModel().selectedItemProperty()
                .addListener((obs, avant, o) -> detail.setText(o == null ? "" : resume(o)));
        Runnable rafraichir = () -> table.getItems().setAll(OrdonnanceDao.duMedecin(matricule));
        rafraichir.run();

        ComboBox<Patient> patient = new ComboBox<>(FXCollections.observableArrayList(PatientDao.tous(matricule)));
        patient.setPromptText("Patient");
        ComboBox<Pharmacie> pharmacie = new ComboBox<>(FXCollections.observableArrayList(PharmacieDao.toutes()));
        pharmacie.setPromptText("Pharmacie (facultatif)");
        Button aucune = new Button("Laisser le patient choisir");
        aucune.setOnAction(e -> pharmacie.setValue(null));
        TextArea contenu = new TextArea();
        contenu.setPromptText("Un médicament par ligne : nom, dosage, posologie, durée");
        contenu.setWrapText(true);
        contenu.setPrefRowCount(4);

        Button emettre = Ui.primaire("Émettre l'ordonnance");
        emettre.setOnAction(e -> {
            Patient p = patient.getValue();
            if (p == null) {
                Ui.erreur("Choisissez le patient.");
                return;
            }
            String code = pharmacie.getValue() == null ? null : pharmacie.getValue().code();
            if (Ui.tenter(() -> OrdonnanceDao.emettre(matricule, p.telephone(), contenu.getText(), code))) {
                contenu.clear();
                pharmacie.setValue(null);
                rafraichir.run();
            }
        });
        Button annuler = Ui.danger("Annuler l'ordonnance sélectionnée");
        annuler.setOnAction(e -> {
            Ordonnance o = table.getSelectionModel().getSelectedItem();
            if (o == null) {
                Ui.erreur("Sélectionnez d'abord une ordonnance dans le tableau.");
            } else if (Ui.confirmer("Annuler cette ordonnance ?") && Ui.tenter(() -> OrdonnanceDao.annuler(o.id(), matricule))) {
                rafraichir.run();
                reselectionner(table, o.id());
            }
        });

        VBox page = Ui.page();
        page.getChildren().addAll(table, detail, new HBox(8, annuler),
                Ui.titre("Nouvelle ordonnance"),
                Ui.formulaire(patient, pharmacie, aucune), contenu, new HBox(8, emettre));
        return defilant(page);
    }

    // ---------------------------------------------------------------- patient

    private static Node patient(Compte c) {
        TableView<Ordonnance> table = Ui.table("Aucune ordonnance pour le moment.");
        table.getColumns().addAll(List.of(
                Ui.col("Date", (Ordonnance o) -> o.dateHeure().format(DATE_HEURE)),
                Ui.col("Médecin", (Ordonnance o) -> o.medecin().nomComplet()),
                Ui.col("Pharmacie", (Ordonnance o) -> o.pharmacie() == null ? "À choisir" : o.pharmacie().nom()),
                Ui.col("Tél. pharmacie", (Ordonnance o) -> o.pharmacie() == null ? "" : o.pharmacie().telephone()),
                Ui.badge("Statut", (Ordonnance o) -> o.statut().toString())));
        table.setPrefHeight(230);
        TextArea detail = zoneDetail();
        table.getSelectionModel().selectedItemProperty()
                .addListener((obs, avant, o) -> detail.setText(o == null ? "" : resume(o)));
        Runnable rafraichir = () -> table.getItems().setAll(OrdonnanceDao.duPatient(c.telephone()));
        rafraichir.run();

        ComboBox<Pharmacie> pharmacie = new ComboBox<>(FXCollections.observableArrayList(PharmacieDao.toutes()));
        pharmacie.setPromptText("Choisir une pharmacie");
        Button envoyer = Ui.primaire("Envoyer à cette pharmacie");
        envoyer.setOnAction(e -> {
            Ordonnance o = table.getSelectionModel().getSelectedItem();
            if (o == null) {
                Ui.erreur("Sélectionnez d'abord une ordonnance dans le tableau.");
            } else if (Ui.tenter(() -> OrdonnanceDao.choisirPharmacie(o.id(), c.telephone(),
                    pharmacie.getValue() == null ? null : pharmacie.getValue().code()))) {
                rafraichir.run();
                reselectionner(table, o.id());
            }
        });

        VBox page = Ui.page();
        page.getChildren().addAll(table, detail,
                Ui.titre("Où retirer l'ordonnance sélectionnée ? (les pharmacies de garde sont en premier)"),
                Ui.formulaire(pharmacie, envoyer));
        return defilant(page);
    }

    // ---------------------------------------------------------------- pharmacien

    private static final String[] FILTRES = {"À préparer", "Prêtes", "Délivrées", "Toutes"};

    private static Node pharmacien(Compte c) {
        String code = c.codePharmacie();
        TableView<Ordonnance> table = Ui.table("Aucune ordonnance.");
        table.getColumns().addAll(List.of(
                Ui.col("Reçue le", (Ordonnance o) -> o.dateHeure().format(DATE_HEURE)),
                Ui.col("Patient", (Ordonnance o) -> o.patient().nomComplet()),
                Ui.col("Tél. patient", (Ordonnance o) -> o.patient().telephone()),
                Ui.col("Médecin", (Ordonnance o) -> o.medecin().nomComplet()),
                Ui.col("Tél. médecin", (Ordonnance o) -> o.medecin().telephone()),
                Ui.badge("Statut", (Ordonnance o) -> o.statut().toString())));
        table.setPrefHeight(230);
        TextArea detail = zoneDetail();
        table.getSelectionModel().selectedItemProperty()
                .addListener((obs, avant, o) -> detail.setText(o == null ? "" : resume(o)));

        ComboBox<String> filtre = new ComboBox<>(FXCollections.observableArrayList(FILTRES));
        filtre.getSelectionModel().selectFirst();
        Runnable rafraichir = () -> {
            int i = filtre.getSelectionModel().getSelectedIndex();
            StatutOrdonnance voulu = switch (i) {
                case 0 -> StatutOrdonnance.ENVOYEE;
                case 1 -> StatutOrdonnance.PRETE;
                case 2 -> StatutOrdonnance.DELIVREE;
                default -> null;
            };
            table.getItems().setAll(OrdonnanceDao.pourPharmacie(code).stream()
                    .filter(o -> voulu == null || o.statut() == voulu).toList());
        };
        filtre.setOnAction(e -> rafraichir.run());
        rafraichir.run();

        TextField note = Ui.champ("Note pour le médecin et le patient (ex. rupture de stock, remplacement)");
        note.setPrefWidth(480);
        Button prete = Ui.primaire("Marquer prête");
        prete.setOnAction(e -> agir(table, rafraichir, o -> OrdonnanceDao.marquerPrete(o.id(), code, note.getText()), note));
        Button delivree = new Button("Marquer délivrée");
        delivree.setOnAction(e -> agir(table, rafraichir, o -> OrdonnanceDao.marquerDelivree(o.id(), code), note));
        Button envoyerNote = new Button("Envoyer la note");
        envoyerNote.setOnAction(e -> agir(table, rafraichir, o -> OrdonnanceDao.noter(o.id(), code, note.getText()), note));

        VBox page = Ui.page();
        page.getChildren().addAll(new HBox(8, new Label("Afficher :"), filtre), table, detail,
                Ui.titre("Traitement de l'ordonnance sélectionnée"),
                Ui.formulaire(note, prete, delivree, envoyerNote));
        return defilant(page);
    }

    private static void agir(TableView<Ordonnance> table, Runnable rafraichir,
                             java.util.function.Consumer<Ordonnance> action, TextField note) {
        Ordonnance o = table.getSelectionModel().getSelectedItem();
        if (o == null) {
            Ui.erreur("Sélectionnez d'abord une ordonnance dans le tableau.");
        } else if (Ui.tenter(() -> action.accept(o))) {
            note.clear();
            rafraichir.run();
            reselectionner(table, o.id());
        }
    }

    // ---------------------------------------------------------------- commun

    private static TextArea zoneDetail() {
        TextArea t = new TextArea();
        t.setEditable(false);
        t.setWrapText(true);
        t.setPrefRowCount(8);
        t.setPromptText("Sélectionnez une ordonnance pour voir son détail.");
        return t;
    }

    private static String resume(Ordonnance o) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ordonnance du ").append(o.dateHeure().format(DATE_HEURE)).append("  -  ").append(o.statut()).append("\n");
        sb.append("Médecin : ").append(o.medecin().nomComplet()).append(" (").append(o.medecin().specialite())
                .append(")  -  tél. ").append(o.medecin().telephone()).append("\n");
        sb.append("Patient : ").append(o.patient().nomComplet()).append("  -  tél. ").append(o.patient().telephone()).append("\n");
        if (o.pharmacie() == null) {
            sb.append("Pharmacie : pas encore choisie\n");
        } else {
            sb.append("Pharmacie : ").append(o.pharmacie().nom()).append("  -  ").append(o.pharmacie().adresse())
                    .append("  -  tél. ").append(o.pharmacie().telephone()).append("\n");
        }
        sb.append("\nMédicaments :\n").append(o.contenu());
        if (o.notePharmacie() != null) sb.append("\n\nNote de la pharmacie : ").append(o.notePharmacie());
        return sb.toString();
    }

    private static void reselectionner(TableView<Ordonnance> table, int id) {
        table.getItems().stream().filter(o -> o.id() == id).findFirst()
                .ifPresent(o -> table.getSelectionModel().select(o));
    }

    private static Node defilant(VBox page) {
        ScrollPane defilement = new ScrollPane(page);
        defilement.setFitToWidth(true);
        defilement.getStyleClass().add("page-scroll");
        return defilement;
    }
}
