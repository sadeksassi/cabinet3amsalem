package com.cabinet.ui;

import com.cabinet.db.CoordinationDao;
import com.cabinet.db.MedecinDao;
import com.cabinet.db.OrdonnanceDao;
import com.cabinet.db.PharmacieDao;
import com.cabinet.db.RendezVousDao;
import com.cabinet.model.Compte;
import com.cabinet.model.Ordonnance;
import com.cabinet.model.Pharmacie;
import com.cabinet.model.RendezVous;
import com.cabinet.model.Role;
import com.cabinet.model.Statut;
import com.cabinet.model.StatutOrdonnance;
import javafx.collections.FXCollections;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Nouvelle section : tableau de bord.
 * Chiffres clés, agenda du jour, activité des 7 prochains jours et répartition des statuts.
 * Le contenu s'adapte au rôle : un médecin ou un patient ne voit que ses propres rendez-vous.
 */
public final class TableauDeBordPane {
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEE dd", Locale.FRENCH);

    private TableauDeBordPane() {}

    public static Node create(Compte c) {
        if (c.role() == Role.PHARMACIEN) return pharmacien(c);
        String filtreMedecin = c.role() == Role.MEDECIN || c.role() == Role.SECRETAIRE ? c.matricule() : null;
        String filtrePatient = c.role() == Role.PATIENT ? c.telephone() : null;
        List<RendezVous> rdv = RendezVousDao.lister(filtreMedecin, filtrePatient, null);

        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();
        List<RendezVous> duJour = rdv.stream()
                .filter(r -> r.dateHeure().toLocalDate().equals(aujourdhui) && r.statut() != Statut.ANNULE)
                .toList();
        long aVenir = rdv.stream().filter(r -> r.statut() == Statut.PLANIFIE && r.dateHeure().isAfter(maintenant)).count();
        List<RendezVous> faits = rdv.stream().filter(r -> r.statut() == Statut.EFFECTUE).toList();
        long effectues = faits.size();
        long dureeTotale = faits.stream().mapToLong(RendezVous::dureeMinutes).sum();
        long dureeMoyenne = Math.round(faits.stream().mapToInt(RendezVous::dureeMinutes).average().orElse(0));
        boolean admin = c.role() == Role.ADMIN;

        // --- En-tête ---
        Label bonjour = new Label(salutation() + ", " + c.login());
        bonjour.getStyleClass().add("hello");
        // Rappels utiles, affichés seulement s'il y a quelque chose à signaler
        String extra = switch (c.role()) {
            case MEDECIN -> {
                long n = CoordinationDao.nonLus(c.matricule());
                yield n > 0 ? "  ·  " + n + " message(s) de confrères non lu(s)" : "";
            }
            case PATIENT -> {
                long n = OrdonnanceDao.compter(OrdonnanceDao.duPatient(c.telephone()), StatutOrdonnance.PRETE);
                yield n > 0 ? "  ·  " + n + " ordonnance(s) prête(s) à retirer en pharmacie" : "";
            }
            default -> "";
        };
        String base = switch (c.role()) {
            case PATIENT -> "Voici un aperçu de vos rendez-vous.";
            case MEDECIN -> "Voici un aperçu de votre activité.";
            default -> "Voici un aperçu de l'activité du cabinet.";
        };
        Label intro = new Label(base + extra);
        intro.getStyleClass().add("hello-sub");

        // --- Chiffres clés ---
        HBox kpis = new HBox(16,
                kpi("Rendez-vous aujourd'hui", duJour.size(), Icones.HORLOGE, "kpi-teal"),
                kpi("Rendez-vous à venir", aVenir, Icones.CALENDRIER, "kpi-blue"),
                kpi("Consultations effectuées", effectues, Icones.VALIDE, "kpi-green"),
                admin ? kpi("Médecins inscrits", MedecinDao.tous().size(), Icones.MEDECIN, "kpi-violet")
                      : kpi("Durée moyenne d'une visite (min)", dureeMoyenne, Icones.HORLOGE, "kpi-violet"));

        // --- Agenda du jour ---
        VBox agenda = Ui.carte("Agenda du jour");
        if (admin) {
            // Le ministère ne voit que des statistiques : jamais le nom d'un patient.
            Label confidentiel = new Label("Les données de santé des patients ne sont pas accessibles à l'administration.");
            confidentiel.getStyleClass().add("empty");
            confidentiel.setWrapText(true);
            agenda.getChildren().add(confidentiel);
        } else if (duJour.isEmpty()) {
            Label vide = new Label("Aucun rendez-vous aujourd'hui.");
            vide.getStyleClass().add("empty");
            agenda.getChildren().add(vide);
        } else {
            duJour.forEach(r -> agenda.getChildren().add(ligneAgenda(r, c.role())));
        }

        // --- Graphiques ---
        VBox semaine;
        if (c.role() == Role.PATIENT) {
            semaine = Ui.carte("Durée de mes dernières visites (total : " + dureeTotale + " min)");
            semaine.getChildren().add(graphiqueDurees(faits));
        } else {
            semaine = Ui.carte("Les 7 prochains jours");
            semaine.getChildren().add(graphiqueSemaine(rdv, aujourdhui));
        }
        VBox repartition = Ui.carte("Répartition des statuts");
        repartition.getChildren().add(graphiqueStatuts(rdv));

        VBox droite = new VBox(16, semaine, repartition);
        HBox bas = new HBox(16, agenda, droite);
        HBox.setHgrow(agenda, Priority.ALWAYS);
        HBox.setHgrow(droite, Priority.ALWAYS);
        agenda.setPrefWidth(420);
        droite.setPrefWidth(460);

        VBox contenu = new VBox(20, new VBox(4, bonjour, intro), kpis, bas);
        contenu.getStyleClass().add("dashboard");
        ScrollPane defilement = new ScrollPane(contenu);
        defilement.setFitToWidth(true);
        defilement.getStyleClass().add("page-scroll");
        return defilement;
    }

    /** Tableau de bord du pharmacien : uniquement les ordonnances envoyées à sa pharmacie. */
    private static Node pharmacien(Compte c) {
        List<Ordonnance> ordonnances = OrdonnanceDao.pourPharmacie(c.codePharmacie());
        Pharmacie pharmacie = PharmacieDao.parCode(c.codePharmacie());

        Label bonjour = new Label(salutation() + ", " + c.login());
        bonjour.getStyleClass().add("hello");
        Label intro = new Label(pharmacie == null ? "Voici un aperçu des ordonnances reçues."
                : pharmacie.nom() + "  ·  " + pharmacie.adresse() + "  ·  " + pharmacie.telephone());
        intro.getStyleClass().add("hello-sub");

        HBox kpis = new HBox(16,
                kpi("Ordonnances à préparer", OrdonnanceDao.compter(ordonnances, StatutOrdonnance.ENVOYEE), Icones.ORDONNANCE, "kpi-blue"),
                kpi("Prêtes à retirer", OrdonnanceDao.compter(ordonnances, StatutOrdonnance.PRETE), Icones.HORLOGE, "kpi-teal"),
                kpi("Délivrées", OrdonnanceDao.compter(ordonnances, StatutOrdonnance.DELIVREE), Icones.VALIDE, "kpi-green"));

        VBox aPreparer = Ui.carte("À préparer (les plus anciennes en dernier)");
        List<Ordonnance> attente = ordonnances.stream().filter(o -> o.statut() == StatutOrdonnance.ENVOYEE).limit(8).toList();
        if (attente.isEmpty()) {
            Label vide = new Label("Aucune ordonnance en attente.");
            vide.getStyleClass().add("empty");
            aPreparer.getChildren().add(vide);
        } else {
            attente.forEach(o -> aPreparer.getChildren().add(ligneOrdonnance(o)));
        }

        VBox contenu = new VBox(20, new VBox(4, bonjour, intro), kpis, aPreparer);
        contenu.getStyleClass().add("dashboard");
        ScrollPane defilement = new ScrollPane(contenu);
        defilement.setFitToWidth(true);
        defilement.getStyleClass().add("page-scroll");
        return defilement;
    }

    private static Node ligneOrdonnance(Ordonnance o) {
        Label date = new Label(o.dateHeure().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")));
        date.getStyleClass().add("agenda-main");
        date.setMinWidth(90);
        Label principal = new Label(o.patient().nomComplet());
        principal.getStyleClass().add("agenda-main");
        Label secondaire = new Label(o.medecin().nomComplet() + "  ·  " + o.medecin().specialite());
        secondaire.getStyleClass().add("agenda-sub");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox ligne = new HBox(date, new VBox(2, principal, secondaire), espace, Ui.pastille(o.statut().toString()));
        ligne.getStyleClass().add("agenda-row");
        return ligne;
    }

    private static String salutation() {
        int h = LocalTime.now().getHour();
        return h < 12 ? "Bonjour" : h < 18 ? "Bon après-midi" : "Bonsoir";
    }

    private static Node kpi(String libelle, long valeur, String icone, String variante) {
        StackPane bulle = new StackPane(Icones.creer(icone, 1.3));
        bulle.getStyleClass().add("kpi-icon");
        Label nombre = new Label(String.valueOf(valeur));
        nombre.getStyleClass().add("kpi-value");
        Label texte = new Label(libelle);
        texte.getStyleClass().add("kpi-label");
        texte.setWrapText(true);
        HBox carte = new HBox(bulle, new VBox(nombre, texte));
        carte.getStyleClass().addAll("card", "kpi", variante);
        carte.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(carte, Priority.ALWAYS);
        return carte;
    }

    private static Node ligneAgenda(RendezVous r, Role role) {
        Label heure = new Label(r.dateHeure().toLocalTime().toString());
        heure.getStyleClass().add("agenda-time");
        boolean patient = role == Role.PATIENT;
        Label principal = new Label(patient ? r.medecin().nomComplet() : r.patient().nomComplet());
        principal.getStyleClass().add("agenda-main");
        Label secondaire = new Label((patient ? r.medecin().specialite()
                : r.medecin().nomComplet() + "  ·  " + r.medecin().specialite()) + "  ·  " + r.dureeMinutes() + " min");
        secondaire.getStyleClass().add("agenda-sub");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox ligne = new HBox(heure, new VBox(2, principal, secondaire), espace, Ui.pastille(r.statut().toString()));
        ligne.getStyleClass().add("agenda-row");
        return ligne;
    }

    private static Node graphiqueSemaine(List<RendezVous> rdv, LocalDate debut) {
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        long max = 0;
        for (int i = 0; i < 7; i++) {
            LocalDate jour = debut.plusDays(i);
            long n = rdv.stream()
                    .filter(r -> r.dateHeure().toLocalDate().equals(jour) && r.statut() != Statut.ANNULE)
                    .count();
            max = Math.max(max, n);
            serie.getData().add(new XYChart.Data<>(jour.format(JOUR), n));
        }
        NumberAxis axeY = new NumberAxis(0, Math.max(4, max + 1), 1);
        axeY.setMinorTickVisible(false);
        BarChart<String, Number> graphique = new BarChart<>(new CategoryAxis(), axeY);
        graphique.getData().add(serie);
        graphique.setLegendVisible(false);
        graphique.setAnimated(false);
        graphique.setCategoryGap(18);
        graphique.setPrefHeight(220);
        return graphique;
    }

    /** Durée (en minutes) des dernières visites effectuées par le patient. */
    private static Node graphiqueDurees(List<RendezVous> faits) {
        if (faits.isEmpty()) {
            Label vide = new Label("Aucune visite effectuée pour le moment.");
            vide.getStyleClass().add("empty");
            return vide;
        }
        List<RendezVous> dernieres = faits.subList(Math.max(0, faits.size() - 8), faits.size());
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM HH:mm");
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        for (RendezVous r : dernieres) {
            serie.getData().add(new XYChart.Data<>(r.dateHeure().format(format), r.dureeMinutes()));
        }
        NumberAxis axeY = new NumberAxis();
        axeY.setLabel("minutes");
        axeY.setMinorTickVisible(false);
        BarChart<String, Number> graphique = new BarChart<>(new CategoryAxis(), axeY);
        graphique.getData().add(serie);
        graphique.setLegendVisible(false);
        graphique.setAnimated(false);
        graphique.setCategoryGap(18);
        graphique.setPrefHeight(220);
        return graphique;
    }

    private static Node graphiqueStatuts(List<RendezVous> rdv) {
        long planifies = rdv.stream().filter(r -> r.statut() == Statut.PLANIFIE).count();
        long effectues = rdv.stream().filter(r -> r.statut() == Statut.EFFECTUE).count();
        long annules = rdv.stream().filter(r -> r.statut() == Statut.ANNULE).count();
        if (planifies + effectues + annules == 0) {
            Label vide = new Label("Pas encore de rendez-vous enregistré.");
            vide.getStyleClass().add("empty");
            return vide;
        }
        PieChart graphique = new PieChart(FXCollections.observableArrayList(
                new PieChart.Data("Planifiés (" + planifies + ")", planifies),
                new PieChart.Data("Effectués (" + effectues + ")", effectues),
                new PieChart.Data("Annulés (" + annules + ")", annules)));
        graphique.setLabelsVisible(false);
        graphique.setLegendSide(Side.RIGHT);
        graphique.setAnimated(false);
        graphique.setPrefHeight(220);
        return graphique;
    }
}
