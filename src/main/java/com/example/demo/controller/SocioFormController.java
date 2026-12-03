package com.example.demo.controller;

import com.example.demo.model.Clases;
import com.example.demo.model.Cuota;
import com.example.demo.model.Provincia;
import com.example.demo.model.Sexo;
import com.example.demo.model.Situacion;
import com.example.demo.model.Socio;
import com.example.demo.util.Fechas;
import com.example.demo.util.Iban;
import com.example.demo.util.Textos;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Alta y edición con un único formulario. Cada campo comprueba su valor al salir de él y explica
 * debajo cómo corregirlo: nunca hay un mensaje genérico ni se pierde lo escrito.
 */
public class SocioFormController {
    private static final long PAUSA_TECLEO_MS = 900;

    @FXML private Label tituloLabel;
    @FXML private ScrollPane scroll;
    @FXML private VBox contenido;
    @FXML private TextField nombreField;
    @FXML private Label nombreError;
    @FXML private TextField apellido1Field;
    @FXML private Label apellido1Error;
    @FXML private TextField apellido2Field;
    @FXML private TextField nacimientoField;
    @FXML private Label nacimientoAyuda;
    @FXML private Label nacimientoError;
    @FXML private HBox sexoBox;
    @FXML private ComboBox<Provincia> provinciaCombo;
    @FXML private Label provinciaError;
    @FXML private FlowPane cuotaPane;
    @FXML private Label cuotaError;
    @FXML private FlowPane clasesPane;
    @FXML private TextField ibanField;
    @FXML private Label ibanError;
    @FXML private Button guardarButton;

    private record Campo(Control control, Label error, Supplier<String> validador) {
    }

    private final List<Campo> campos = new ArrayList<>();
    private final ToggleGroup sexoGrupo = new ToggleGroup();
    private final ToggleGroup cuotaGrupo = new ToggleGroup();
    private final List<ToggleButton> chipsClases = new ArrayList<>();

    private Socio original;
    private String valoresIniciales = "";
    private Consumer<Socio> alGuardar = s -> { };
    private Runnable alCancelar = () -> { };

    @FXML
    private void initialize() {
        crearOpcionesSexo();
        crearOpcionesCuota();
        crearChipsClases();
        configurarProvincia();
        ibanField.setTextFormatter(new TextFormatter<String>(cambio -> {
            cambio.setText(cambio.getText().toUpperCase(Locale.ROOT));
            return cambio;
        }));

        Control primeraCuota = (Control) cuotaPane.getChildren().get(0);
        campos.add(new Campo(nombreField, nombreError, () -> obligatorio(nombreField, "Escribe el nombre.")));
        campos.add(new Campo(apellido1Field, apellido1Error, () -> obligatorio(apellido1Field, "Escribe el primer apellido.")));
        campos.add(new Campo(nacimientoField, nacimientoError, this::validarNacimiento));
        campos.add(new Campo(provinciaCombo, provinciaError,
                () -> provinciaCombo.getValue() == null ? "Elige la provincia." : null));
        campos.add(new Campo(primeraCuota, cuotaError, this::validarCuota));
        campos.add(new Campo(ibanField, ibanError, () -> Iban.problema(ibanField.getText()).orElse(null)));

        for (Campo campo : campos) {
            campo.error().managedProperty().bind(campo.error().visibleProperty());
            campo.error().setVisible(false);
        }
        nacimientoAyuda.managedProperty().bind(nacimientoAyuda.visibleProperty());

        validarAlSalir(nombreField, campos.get(0));
        validarAlSalir(apellido1Field, campos.get(1));
        validarAlSalir(provinciaCombo, campos.get(3));
        provinciaCombo.valueProperty().addListener((o, a, n) -> validarSiHabiaError(campos.get(3)));
        nombreField.textProperty().addListener((o, a, n) -> validarSiHabiaError(campos.get(0)));
        apellido1Field.textProperty().addListener((o, a, n) -> validarSiHabiaError(campos.get(1)));

        cuotaGrupo.selectedToggleProperty().addListener((o, a, n) -> validar(campos.get(4)));

        nacimientoField.textProperty().addListener((o, a, n) -> {
            actualizarAyudaNacimiento();
            validarSiHabiaError(campos.get(2));
        });
        nacimientoField.focusedProperty().addListener((o, teniaFoco, tieneFoco) -> {
            if (!tieneFoco) {
                Fechas.interpretar(nacimientoField.getText(), LocalDate.now())
                        .ifPresent(f -> nacimientoField.setText(Fechas.formatear(f)));
                validar(campos.get(2));
                if (cuotaGrupo.getSelectedToggle() != null) {
                    validar(campos.get(4));
                }
            }
        });

        ibanField.textProperty().addListener((o, a, n) -> validarSiHabiaError(campos.get(5)));
        ibanField.focusedProperty().addListener((o, teniaFoco, tieneFoco) -> {
            if (!tieneFoco && !ibanField.getText().isBlank()) {
                ibanField.setText(Iban.agrupar(ibanField.getText()));
                validar(campos.get(5));
            }
        });
    }

    void configurar(Consumer<Socio> alGuardar, Runnable alCancelar) {
        this.alGuardar = alGuardar;
        this.alCancelar = alCancelar;
    }

    void nuevo() {
        cargar(null);
    }

    void editar(Socio socio) {
        cargar(socio);
    }

    boolean hayCambios() {
        return !valoresActuales().equals(valoresIniciales);
    }

    @FXML
    void guardar() {
        Control primeroConError = null;
        for (Campo campo : campos) {
            if (!validar(campo) && primeroConError == null) {
                primeroConError = campo.control();
            }
        }
        if (primeroConError != null) {
            primeroConError.requestFocus();
            desplazarHasta(primeroConError);
            return;
        }
        alGuardar.accept(construirSocio());
    }

    @FXML
    private void cancelar() {
        alCancelar.run();
    }

    private void cargar(Socio socio) {
        original = socio;
        tituloLabel.setText(socio == null ? "Nuevo socio" : "Editar a " + socio.nombre());
        guardarButton.setText(socio == null ? "Dar de alta" : "Guardar cambios");

        nombreField.setText(socio == null ? "" : socio.nombre());
        apellido1Field.setText(socio == null ? "" : socio.apellido1());
        apellido2Field.setText(socio == null ? "" : socio.apellido2());
        nacimientoField.setText(socio == null ? "" : Fechas.formatear(socio.fechaNacimiento()));
        provinciaCombo.setValue(socio == null ? null : socio.provincia());
        ibanField.setText(socio == null ? "" : Iban.agrupar(socio.iban()));
        seleccionar(sexoGrupo, socio == null ? null : socio.sexo());
        seleccionar(cuotaGrupo, socio == null ? null : socio.cuota());
        for (ToggleButton chip : chipsClases) {
            chip.setSelected(socio != null && socio.clases().contains(chip.getText()));
        }

        campos.forEach(campo -> mostrarError(campo, null));
        valoresIniciales = valoresActuales();
        scroll.setVvalue(0);
        nombreField.requestFocus();
    }

    private void crearOpcionesSexo() {
        for (Sexo sexo : Sexo.values()) {
            RadioButton opcion = new RadioButton(sexo.toString());
            opcion.setUserData(sexo);
            opcion.setToggleGroup(sexoGrupo);
            sexoBox.getChildren().add(opcion);
        }
    }

    private void crearOpcionesCuota() {
        for (Cuota cuota : Cuota.values()) {
            RadioButton opcion = new RadioButton(cuota.nombre() + "\n" + cuota.precioTexto());
            opcion.setUserData(cuota);
            opcion.setToggleGroup(cuotaGrupo);
            opcion.getStyleClass().add("tarjeta");
            opcion.setAccessibleText("Cuota " + cuota.nombre() + ", " + cuota.precioTexto());
            cuotaPane.getChildren().add(opcion);
        }
    }

    private void crearChipsClases() {
        for (String clase : Clases.TODAS) {
            ToggleButton chip = new ToggleButton(clase);
            chip.getStyleClass().add("chip");
            chipsClases.add(chip);
            clasesPane.getChildren().add(chip);
        }
    }

    private void configurarProvincia() {
        Collator orden = Collator.getInstance(Locale.of("es", "ES"));
        Provincia[] provincias = Provincia.values();
        Arrays.sort(provincias, (a, b) -> orden.compare(a.nombre(), b.nombre()));
        provinciaCombo.setItems(FXCollections.observableArrayList(provincias));
        provinciaCombo.setVisibleRowCount(10);
        provinciaCombo.addEventHandler(KeyEvent.KEY_TYPED, new BuscadorAlTeclear());
    }

    /** Permite escribir "sev" con la lista enfocada para saltar a Sevilla. */
    private final class BuscadorAlTeclear implements javafx.event.EventHandler<KeyEvent> {
        private final StringBuilder tecleado = new StringBuilder();
        private long ultimaTecla;

        @Override
        public void handle(KeyEvent evento) {
            String caracter = evento.getCharacter();
            if (caracter.isEmpty() || Character.isISOControl(caracter.charAt(0))) {
                return;
            }
            long ahora = System.currentTimeMillis();
            if (ahora - ultimaTecla > PAUSA_TECLEO_MS) {
                tecleado.setLength(0);
            }
            ultimaTecla = ahora;
            tecleado.append(caracter);

            String buscado = Textos.paraBuscar(tecleado.toString());
            Optional<Provincia> encontrada = provinciaCombo.getItems().stream()
                    .filter(p -> Textos.paraBuscar(p.nombre()).startsWith(buscado))
                    .findFirst();
            encontrada.ifPresent(p -> {
                provinciaCombo.getSelectionModel().select(p);
                evento.consume();
            });
        }
    }

    private void validarAlSalir(Control control, Campo campo) {
        control.focusedProperty().addListener((o, teniaFoco, tieneFoco) -> {
            if (!tieneFoco) {
                validar(campo);
            }
        });
    }

    private void validarSiHabiaError(Campo campo) {
        if (campo.error().isVisible()) {
            validar(campo);
        }
    }

    private boolean validar(Campo campo) {
        String mensaje = campo.validador().get();
        mostrarError(campo, mensaje);
        return mensaje == null;
    }

    private static void mostrarError(Campo campo, String mensaje) {
        campo.error().setText(mensaje == null ? "" : mensaje);
        campo.error().setVisible(mensaje != null);
        campo.control().getStyleClass().remove("con-error");
        if (mensaje != null) {
            campo.control().getStyleClass().add("con-error");
        }
        campo.control().setAccessibleHelp(mensaje);
    }

    private static String obligatorio(TextField campo, String mensaje) {
        return campo.getText().isBlank() ? mensaje : null;
    }

    private String validarNacimiento() {
        String texto = nacimientoField.getText();
        if (texto.isBlank()) {
            return "Escribe la fecha de nacimiento.";
        }
        LocalDate hoy = LocalDate.now();
        Optional<LocalDate> fecha = Fechas.interpretar(texto, hoy);
        if (fecha.isEmpty()) {
            return "Escribe día, mes y año, por ejemplo 12/03/1999.";
        }
        if (fecha.get().isAfter(hoy)) {
            return "La fecha de nacimiento no puede ser futura.";
        }
        if (fecha.get().isBefore(hoy.minusYears(120))) {
            return "Revisa el año: serían más de 120 años.";
        }
        return null;
    }

    private String validarCuota() {
        if (cuotaGrupo.getSelectedToggle() == null) {
            return "Elige un tipo de cuota.";
        }
        Cuota cuota = (Cuota) cuotaGrupo.getSelectedToggle().getUserData();
        if (validarNacimiento() != null) {
            return null;
        }
        int edad = edadIntroducida().orElseThrow();
        return cuota.motivoNoDisponible(edad).orElse(null);
    }

    private Optional<Integer> edadIntroducida() {
        LocalDate hoy = LocalDate.now();
        return Fechas.interpretar(nacimientoField.getText(), hoy)
                .filter(f -> !f.isAfter(hoy))
                .map(f -> java.time.Period.between(f, hoy).getYears());
    }

    private void actualizarAyudaNacimiento() {
        Optional<Integer> edad = edadIntroducida();
        nacimientoAyuda.setVisible(edad.isPresent());
        edad.ifPresent(e -> nacimientoAyuda.setText(e == 1 ? "1 año" : e + " años"));
    }

    private Socio construirSocio() {
        LocalDate hoy = LocalDate.now();
        List<String> clases = chipsClases.stream().filter(ToggleButton::isSelected).map(ToggleButton::getText).toList();
        return new Socio(
                original == null ? UUID.randomUUID().toString() : original.id(),
                nombreField.getText().trim(),
                apellido1Field.getText().trim(),
                apellido2Field.getText().trim(),
                Fechas.interpretar(nacimientoField.getText(), hoy).orElseThrow(),
                sexoGrupo.getSelectedToggle() == null ? null : (Sexo) sexoGrupo.getSelectedToggle().getUserData(),
                provinciaCombo.getValue(),
                (Cuota) cuotaGrupo.getSelectedToggle().getUserData(),
                clases,
                Iban.normalizar(ibanField.getText()),
                original == null ? hoy.plusMonths(1) : original.vencimiento(),
                original == null ? Situacion.ALTA : original.situacion());
    }

    private String valoresActuales() {
        return String.join("|",
                nombreField.getText(), apellido1Field.getText(), apellido2Field.getText(),
                nacimientoField.getText(), String.valueOf(provinciaCombo.getValue()),
                Iban.normalizar(ibanField.getText()),
                String.valueOf(sexoGrupo.getSelectedToggle() == null ? null : sexoGrupo.getSelectedToggle().getUserData()),
                String.valueOf(cuotaGrupo.getSelectedToggle() == null ? null : cuotaGrupo.getSelectedToggle().getUserData()),
                chipsClases.stream().filter(ToggleButton::isSelected).map(ToggleButton::getText).toList().toString());
    }

    private static void seleccionar(ToggleGroup grupo, Object valor) {
        grupo.selectToggle(grupo.getToggles().stream()
                .filter(t -> t.getUserData() == valor)
                .findFirst()
                .orElse(null));
    }

    private void desplazarHasta(Node nodo) {
        double altoContenido = contenido.getBoundsInLocal().getHeight();
        double altoVista = scroll.getViewportBounds().getHeight();
        if (altoContenido <= altoVista) {
            return;
        }
        double y = contenido.sceneToLocal(nodo.localToScene(nodo.getBoundsInLocal())).getMinY();
        scroll.setVvalue(Math.max(0, Math.min(1, (y - 48) / (altoContenido - altoVista))));
    }
}
