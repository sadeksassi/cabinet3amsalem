package com.cabinet.ui;

import com.cabinet.App;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.io.File;
import java.net.URL;
import java.text.Normalizer;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Function;

/** Utilitaires d'interface réutilisés par tous les écrans (l'apparence est dans styles.css). */
public final class Ui {
    public static final DateTimeFormatter DATE_LONGUE = DateTimeFormatter.ofPattern("EEE dd/MM/yyyy", Locale.FRENCH);
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Image du médecin : à placer dans src/main/resources/com/cabinet/png.jpg */
    private static final String IMAGE = "/com/cabinet/png.jpg";

    private Ui() {}

    public static <T> TableColumn<T, String> col(String titre, Function<T, String> valeur) {
        TableColumn<T, String> c = new TableColumn<>(titre);
        c.setCellValueFactory(cd -> new SimpleStringProperty(valeur.apply(cd.getValue())));
        return c;
    }

    /** "Planifié" → "badge-planifie" (sans accents, en minuscules). */
    public static String classeBadge(String texte) {
        return "badge-" + Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
    }

    public static Label pastille(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().setAll("badge", classeBadge(texte));
        return l;
    }

    /** Colonne affichée sous forme de pastille colorée. */
    public static <T> TableColumn<T, String> badge(String titre, Function<T, String> valeur) {
        TableColumn<T, String> c = col(titre, valeur);
        c.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String texte, boolean vide) {
                super.updateItem(texte, vide);
                setText(null);
                setGraphic(vide || texte == null ? null : pastille(texte));
            }
        });
        return c;
    }

    public static <T> TableView<T> table(String vide) {
        TableView<T> t = new TableView<>();
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPlaceholder(new Label(vide));
        return t;
    }

    public static TextField champ(String indication) {
        TextField t = new TextField();
        t.setPromptText(indication);
        return t;
    }

    public static VBox page() {
        VBox v = new VBox();
        v.getStyleClass().add("page");
        return v;
    }

    /** Carte blanche avec un titre. */
    public static VBox carte(String titre) {
        Label t = new Label(titre);
        t.getStyleClass().add("card-title");
        VBox v = new VBox(t);
        v.getStyleClass().add("card");
        return v;
    }

    public static Label titre(String texte) {
        Label l = new Label(texte);
        l.getStyleClass().add("section-title");
        return l;
    }

    public static FlowPane formulaire(Node... elements) {
        FlowPane f = new FlowPane(10, 10, elements);
        f.getStyleClass().add("formulaire");
        return f;
    }

    public static Button primaire(String texte) {
        Button b = new Button(texte);
        b.getStyleClass().add("primary");
        return b;
    }

    public static Button danger(String texte) {
        Button b = new Button(texte);
        b.getStyleClass().add("danger");
        return b;
    }

    /** Image ronde du médecin (ou initiales "CM" si l'image n'est pas trouvée). */
    public static Node avatar(double taille) {
        StackPane cercle = new StackPane();
        cercle.getStyleClass().add("avatar");
        fixerTaille(cercle, taille);
        String source = sourceImage();
        if (source != null) {
            ImageView image = new ImageView(new Image(source));
            image.setPreserveRatio(true);
            image.setSmooth(true);
            image.setFitWidth(taille * 0.88);
            image.setFitHeight(taille * 0.88);
            cercle.getChildren().add(image);
        } else {
            Label initiales = new Label("CM");
            initiales.getStyleClass().add("avatar-text");
            cercle.getChildren().add(initiales);
        }
        cercle.setClip(new Circle(taille / 2, taille / 2, taille / 2));

        StackPane anneau = new StackPane(cercle);
        anneau.getStyleClass().add("avatar-ring");
        anneau.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return anneau;
    }

    /** png.jpg dans les ressources, sinon un fichier png.jpg (ou png.png) à la racine du projet. */
    private static String sourceImage() {
        URL url = App.class.getResource(IMAGE);
        if (url != null) return url.toExternalForm();
        for (String nom : new String[] {"png.jpg", "png.png", "medecin.jpg", "medecin.png"}) {
            File f = new File(nom);
            if (f.isFile()) return f.toURI().toString();
        }
        return null;
    }

    private static void fixerTaille(Region r, double taille) {
        r.setMinSize(taille, taille);
        r.setPrefSize(taille, taille);
        r.setMaxSize(taille, taille);
    }

    /** Heures de 08:00 à 18:30, toutes les 30 minutes. */
    public static ComboBox<LocalTime> heures() {
        ComboBox<LocalTime> cb = new ComboBox<>();
        for (LocalTime t = LocalTime.of(8, 0); !t.isAfter(LocalTime.of(18, 30)); t = t.plusMinutes(30)) {
            cb.getItems().add(t);
        }
        cb.setPromptText("Heure");
        return cb;
    }

    private static Alert alerte(Alert a) {
        a.setHeaderText(null);
        a.getDialogPane().getStylesheets().add(App.CSS);
        return a;
    }

    public static void erreur(String message) {
        alerte(new Alert(Alert.AlertType.ERROR, message)).showAndWait();
    }

    /** Message d'information dont le texte peut être sélectionné et copié (ex. identifiants à remettre). */
    public static void information(String message) {
        Alert a = alerte(new Alert(Alert.AlertType.INFORMATION));
        TextArea texte = new TextArea(message);
        texte.setEditable(false);
        texte.setWrapText(true);
        texte.setPrefRowCount(8);
        a.getDialogPane().setContent(texte);
        a.showAndWait();
    }

    public static boolean confirmer(String message) {
        Alert a = alerte(new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO));
        return a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    /** Exécute l'action ; en cas d'erreur, l'affiche. Retourne true si tout s'est bien passé. */
    public static boolean tenter(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            erreur(e.getMessage());
            return false;
        }
    }
}
