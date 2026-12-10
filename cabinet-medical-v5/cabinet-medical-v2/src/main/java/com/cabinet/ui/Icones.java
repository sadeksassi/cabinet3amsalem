package com.cabinet.ui;

import javafx.scene.Node;
import javafx.scene.shape.SVGPath;

/** Icônes vectorielles (tracés SVG en 18 x 18), colorées par le CSS (classe "icon"). */
public final class Icones {
    public static final String TABLEAU = "M2 2h6v6H2z M10 2h6v6h-6z M2 10h6v6H2z M10 10h6v6h-6z";
    public static final String CALENDRIER = "M2.5 4h13v11.5h-13z M2.5 8h13 M6 1.5v4 M12 1.5v4";
    public static final String MEDECIN = "M8 8.5a3.2 3.2 0 1 0 0-6.4a3.2 3.2 0 1 0 0 6.4z "
            + "M1.5 16.5c0-3.6 2.9-5.6 6.5-5.6s6.5 2 6.5 5.6 M15 1v4 M13 3h4";
    public static final String PATIENTS = "M7 8a3 3 0 1 0 0-6a3 3 0 1 0 0 6z M1.5 16c0-3.3 2.4-5 5.5-5s5.5 1.7 5.5 5 "
            + "M12 2.3a3 3 0 0 1 0 5.4 M13.8 11.2c1.7 0.6 2.7 2 2.7 4.8";
    public static final String COMPTES = "M9 1.5l6.5 2.6v4.4c0 3.9-2.8 6.9-6.5 8.2c-3.7-1.3-6.5-4.3-6.5-8.2V4.1z "
            + "M6.3 9.2l2 2l3.6-3.8";
    public static final String HORLOGE = "M9 16a7 7 0 1 0 0-14a7 7 0 1 0 0 14z M9 5v4.2l2.8 1.8";
    public static final String VALIDE = "M9 16a7 7 0 1 0 0-14a7 7 0 1 0 0 14z M5.8 9.2l2.2 2.2l4.2-4.5";

    public static final String ORDONNANCE = "M4 1.5h7.5l3 3v12h-10.5z M11.5 1.5v3h3 M6.5 9h5 M6.5 12h5";
    public static final String MESSAGE = "M2 4h14v10h-14z M2 4l7 6l7-6";
    public static final String PHARMACIE = "M9 16a7 7 0 1 0 0-14a7 7 0 1 0 0 14z M9 5.5v7 M5.5 9h7";

    private Icones() {}

    public static Node creer(String trace, double echelle) {
        SVGPath p = new SVGPath();
        p.setContent(trace);
        p.getStyleClass().add("icon");
        p.setScaleX(echelle);
        p.setScaleY(echelle);
        return p;
    }
}
