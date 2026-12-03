package com.example.demo.controller;

import com.example.demo.model.Estado;
import com.example.demo.model.Situacion;
import com.example.demo.model.Socio;
import com.example.demo.util.Fechas;
import com.example.demo.util.Iban;
import com.example.demo.view.Insignias;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

import java.time.LocalDate;
import java.util.function.Consumer;

/** Ficha del socio: las acciones están a la vista, no escondidas en un menú contextual. */
public class DetalleController {
    @FXML private Label nombreLabel;
    @FXML private HBox insigniaBox;
    @FXML private Label cuotaLabel;
    @FXML private Label venceLabel;
    @FXML private Label nacimientoLabel;
    @FXML private Label sexoLabel;
    @FXML private Label provinciaLabel;
    @FXML private Label clasesLabel;
    @FXML private Label ibanLabel;
    @FXML private Button renovarButton;
    @FXML private Button congelarButton;
    @FXML private Button bajaButton;

    private Socio socio;
    private Consumer<Socio> alEditar = s -> { };
    private Consumer<Socio> alRenovar = s -> { };
    private Consumer<Socio> alCongelarOReactivar = s -> { };
    private Consumer<Socio> alDarDeBaja = s -> { };

    void configurar(Consumer<Socio> alEditar, Consumer<Socio> alRenovar,
                    Consumer<Socio> alCongelarOReactivar, Consumer<Socio> alDarDeBaja) {
        this.alEditar = alEditar;
        this.alRenovar = alRenovar;
        this.alCongelarOReactivar = alCongelarOReactivar;
        this.alDarDeBaja = alDarDeBaja;
    }

    void mostrar(Socio socio) {
        this.socio = socio;
        LocalDate hoy = LocalDate.now();
        Estado estado = socio.estado(hoy);

        nombreLabel.setText(socio.nombreCompleto());
        insigniaBox.getChildren().setAll(Insignias.crear(estado));
        cuotaLabel.setText(socio.cuota().nombre() + " · " + socio.cuota().precioTexto());
        venceLabel.setText(Fechas.formatear(socio.vencimiento()) + " (" + Fechas.relativo(socio.vencimiento(), hoy) + ")");
        nacimientoLabel.setText(Fechas.formatear(socio.fechaNacimiento()) + " (" + socio.edad(hoy) + " años)");
        sexoLabel.setText(socio.sexo() == null ? "No indicado" : socio.sexo().toString());
        provinciaLabel.setText(socio.provincia().nombre());
        clasesLabel.setText(socio.clases().isEmpty() ? "Ninguna" : String.join(", ", socio.clases()));
        ibanLabel.setText(Iban.enmascarar(socio.iban()));

        boolean enAlta = socio.situacion() == Situacion.ALTA;
        mostrarBoton(renovarButton, enAlta);
        mostrarBoton(bajaButton, socio.situacion() != Situacion.BAJA);
        congelarButton.setText(enAlta ? "Congelar" : "Reactivar");
        // La acción más probable es la destacada: un socio de baja o congelado solo necesita reactivarse.
        congelarButton.getStyleClass().remove("primario");
        if (!enAlta) {
            congelarButton.getStyleClass().add("primario");
        }
    }

    private static void mostrarBoton(Button boton, boolean visible) {
        boton.setVisible(visible);
        boton.setManaged(visible);
    }

    @FXML
    private void editar() {
        alEditar.accept(socio);
    }

    @FXML
    private void renovar() {
        alRenovar.accept(socio);
    }

    @FXML
    private void congelarOReactivar() {
        alCongelarOReactivar.accept(socio);
    }

    @FXML
    private void darDeBaja() {
        alDarDeBaja.accept(socio);
    }
}
