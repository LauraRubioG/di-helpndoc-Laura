package com.example.demo.view;

import com.example.demo.model.Estado;
import javafx.scene.control.Label;

import java.util.Locale;

public final class Insignias {
    private Insignias() {
    }

    public static Label crear(Estado estado) {
        Label insignia = new Label(estado.etiqueta());
        insignia.getStyleClass().addAll("insignia", "insignia-" + estado.name().toLowerCase(Locale.ROOT));
        return insignia;
    }
}
