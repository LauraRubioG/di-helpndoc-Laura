package com.example.demo.controller;

import com.example.demo.model.SocioRepository;
import com.example.demo.model.Estado;
import com.example.demo.model.Situacion;
import com.example.demo.model.Socio;
import com.example.demo.util.Fechas;
import com.example.demo.util.Textos;
import com.example.demo.view.Insignias;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

import java.io.IOException;
import java.text.Collator;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Pantalla única: buscar a la izquierda, ficha o formulario a la derecha, sin ventanas ni submenús. */
public class MainController {
    private static final Duration DURACION_AVISO = Duration.seconds(10);

    @FXML private Button nuevoButton;
    @FXML private Node izquierda;
    @FXML private TextField buscarField;
    @FXML private FlowPane filtrosPane;
    @FXML private TableView<Socio> tabla;
    @FXML private TableColumn<Socio, String> columnaSocio;
    @FXML private TableColumn<Socio, String> columnaCuota;
    @FXML private TableColumn<Socio, LocalDate> columnaVence;
    @FXML private TableColumn<Socio, Estado> columnaEstado;
    @FXML private Node vacio;
    @FXML private Parent detalle;
    @FXML private DetalleController detalleController;
    @FXML private Parent formulario;
    @FXML private SocioFormController formularioController;
    @FXML private HBox aviso;
    @FXML private Label avisoLabel;
    @FXML private Button avisoDeshacerButton;

    private final ToggleGroup filtros = new ToggleGroup();
    private final Map<Estado, ToggleButton> chipsEstado = new EnumMap<>(Estado.class);
    private final PauseTransition temporizadorAviso = new PauseTransition(DURACION_AVISO);

    private ToggleButton chipTodos;
    private SocioRepository repositorio;
    private FilteredList<Socio> filtrados;
    private Runnable deshacer;

    void mostrarPanel(Node panel) {
        for (Node candidato : new Node[] {vacio, detalle, formulario}) {
            candidato.setVisible(candidato == panel);
            candidato.setManaged(candidato == panel);
        }
    }

    public void configurar(SocioRepository repositorio, Scene scene) {
        this.repositorio = repositorio;

        Collator orden = Collator.getInstance(Locale.of("es", "ES"));
        SortedList<Socio> porNombre = new SortedList<>(repositorio.socios(),
                (a, b) -> orden.compare(a.nombreCompleto(), b.nombreCompleto()));
        filtrados = new FilteredList<>(porNombre);
        SortedList<Socio> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
        // Va aquí y no en el FXML: el Scene Builder de IntelliJ usa JavaFX 17 y no conoce esta constante.
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        configurarColumnas(orden);
        crearFiltros();
        repositorio.socios().addListener((ListChangeListener<Socio>) cambio -> actualizarContadores());
        actualizarContadores();

        buscarField.textProperty().addListener((o, a, n) -> aplicarFiltro());
        buscarField.setOnAction(e -> seleccionarPrimero());
        buscarField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                buscarField.clear();
            } else if (e.getCode() == KeyCode.DOWN) {
                seleccionarPrimero();
                e.consume();
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, socio) -> {
            if (!formulario.isVisible()) {
                if (socio == null) {
                    mostrarPanel(vacio);
                } else {
                    detalleController.mostrar(socio);
                    mostrarPanel(detalle);
                }
            }
        });

        detalleController.configurar(this::abrirEdicion, this::renovar, this::congelarOReactivar, this::darDeBaja);
        formularioController.configurar(this::guardarDesdeFormulario, this::cancelarFormulario);

        // Mientras se edita, la lista se bloquea: así no se puede perder lo escrito con un clic.
        izquierda.disableProperty().bind(formulario.visibleProperty());
        nuevoButton.disableProperty().bind(formulario.visibleProperty());

        aviso.managedProperty().bind(aviso.visibleProperty());
        aviso.setVisible(false);
        temporizadorAviso.setOnFinished(e -> aviso.setVisible(false));

        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> {
            if (!formulario.isVisible()) {
                abrirAlta();
            }
        });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> {
            if (!formulario.isVisible()) {
                buscarField.requestFocus();
                buscarField.selectAll();
            }
        });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN), () -> {
            if (formulario.isVisible()) {
                formularioController.guardar();
            }
        });

        mostrarPanel(vacio);
        // Lo más frecuente en recepción es buscar a alguien: se puede escribir nada más abrir.
        buscarField.requestFocus();
    }

    public boolean puedeCerrar() {
        return !formulario.isVisible() || !formularioController.hayCambios() || confirmarDescartar();
    }

    @FXML
    private void abrirAlta() {
        ocultarAviso();
        mostrarPanel(formulario);
        formularioController.nuevo();
    }

    private void abrirEdicion(Socio socio) {
        ocultarAviso();
        mostrarPanel(formulario);
        formularioController.editar(socio);
    }

    private void guardarDesdeFormulario(Socio socio) {
        boolean esNuevo = repositorio.socios().stream().noneMatch(s -> s.id().equals(socio.id()));
        // Si no se puede guardar, el formulario sigue abierto para no perder lo escrito.
        if (persistir(socio)) {
            mostrarPanel(vacio);
            asegurarSeleccionado(socio);
            tabla.requestFocus();
            avisar(esNuevo
                    ? "Alta completada: " + socio.nombreCompleto() + ". La cuota vence el " + Fechas.formatear(socio.vencimiento()) + "."
                    : "Cambios de " + socio.nombre() + " guardados.", null);
        }
    }

    private void cancelarFormulario() {
        if (!formularioController.hayCambios() || confirmarDescartar()) {
            mostrarPanel(vacio);
            Socio seleccionado = tabla.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                detalleController.mostrar(seleccionado);
                mostrarPanel(detalle);
            }
            tabla.requestFocus();
        }
    }

    private boolean confirmarDescartar() {
        ButtonType descartar = new ButtonType("Descartar cambios", ButtonBar.ButtonData.LEFT);
        ButtonType seguir = new ButtonType("Seguir editando", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, "Lo que has escrito en este formulario se perderá.", seguir, descartar);
        alerta.setTitle("Cambios sin guardar");
        alerta.setHeaderText("¿Descartar los cambios?");
        alerta.initOwner(tabla.getScene().getWindow());
        alerta.getDialogPane().getStylesheets().addAll(tabla.getScene().getStylesheets());
        // Pulsar Intro sin leer no debe borrar nada: la opción segura es la predeterminada.
        ((Button) alerta.getDialogPane().lookupButton(descartar)).setDefaultButton(false);
        ((Button) alerta.getDialogPane().lookupButton(seguir)).setDefaultButton(true);
        return alerta.showAndWait().filter(descartar::equals).isPresent();
    }

    private void renovar(Socio socio) {
        Socio renovado = socio.renovado(LocalDate.now());
        cambiar(socio, renovado, "Cuota de " + socio.nombre() + " renovada hasta el "
                + Fechas.formatear(renovado.vencimiento()) + ".");
    }

    private void congelarOReactivar(Socio socio) {
        if (socio.situacion() == Situacion.ALTA) {
            cambiar(socio, socio.conSituacion(Situacion.CONGELADO), "Cuota de " + socio.nombre() + " congelada.");
        } else {
            cambiar(socio, socio.conSituacion(Situacion.ALTA), socio.nombre() + " vuelve a estar en alta.");
        }
    }

    private void darDeBaja(Socio socio) {
        // Sin "¿Está seguro?": se ejecuta y se puede deshacer, que interrumpe menos y protege más.
        cambiar(socio, socio.conSituacion(Situacion.BAJA), socio.nombre() + " se ha dado de baja.");
    }

    private void cambiar(Socio anterior, Socio nuevo, String mensaje) {
        if (persistir(nuevo)) {
            asegurarSeleccionado(nuevo);
            avisar(mensaje, () -> {
                if (persistir(anterior)) {
                    asegurarSeleccionado(anterior);
                    avisar("Cambio deshecho.", null);
                }
            });
        }
    }

    private boolean persistir(Socio socio) {
        try {
            repositorio.guardar(socio);
            return true;
        } catch (IOException e) {
            temporizadorAviso.stop();
            deshacer = null;
            avisoDeshacerButton.setVisible(false);
            avisoDeshacerButton.setManaged(false);
            avisoLabel.setText("No se ha podido guardar en " + repositorio.archivo()
                    + ". El cambio no se ha aplicado: inténtalo de nuevo.");
            aviso.setVisible(true);
            return false;
        }
    }

    private void avisar(String mensaje, Runnable accionDeshacer) {
        deshacer = accionDeshacer;
        avisoLabel.setText(mensaje);
        avisoDeshacerButton.setVisible(accionDeshacer != null);
        avisoDeshacerButton.setManaged(accionDeshacer != null);
        aviso.setVisible(true);
        temporizadorAviso.playFromStart();
    }

    private void ocultarAviso() {
        temporizadorAviso.stop();
        aviso.setVisible(false);
    }

    @FXML
    private void deshacerUltimo() {
        if (deshacer != null) {
            deshacer.run();
        }
    }

    private void asegurarSeleccionado(Socio socio) {
        if (!tabla.getItems().contains(socio)) {
            buscarField.clear();
            filtros.selectToggle(chipTodos);
        }
        tabla.getSelectionModel().clearSelection();
        tabla.getSelectionModel().select(socio);
        tabla.scrollTo(socio);
    }

    private void seleccionarPrimero() {
        if (!tabla.getItems().isEmpty()) {
            tabla.requestFocus();
            if (tabla.getSelectionModel().isEmpty()) {
                tabla.getSelectionModel().selectFirst();
            }
        }
    }

    private void configurarColumnas(Collator orden) {
        columnaSocio.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombreCompleto()));
        columnaSocio.setComparator(orden::compare);
        columnaCuota.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().cuota().nombre()));
        columnaVence.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().vencimiento()));
        columnaVence.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate fecha, boolean vacia) {
                super.updateItem(fecha, vacia);
                setText(vacia ? null : Fechas.formatear(fecha));
            }
        });
        columnaEstado.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().estado(LocalDate.now())));
        columnaEstado.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Estado estado, boolean vacia) {
                super.updateItem(estado, vacia);
                setGraphic(vacia || estado == null ? null : Insignias.crear(estado));
            }
        });
    }

    private void crearFiltros() {
        chipTodos = crearChip(null);
        filtros.selectToggle(chipTodos);
        for (Estado estado : Estado.values()) {
            chipsEstado.put(estado, crearChip(estado));
        }
        filtros.selectedToggleProperty().addListener((o, anterior, nuevo) -> {
            if (nuevo == null) {
                // Pulsar el filtro activo no debe dejar la lista sin filtro seleccionado.
                filtros.selectToggle(anterior);
            } else {
                aplicarFiltro();
            }
        });
    }

    private ToggleButton crearChip(Estado estado) {
        ToggleButton chip = new ToggleButton();
        chip.setUserData(estado);
        chip.setToggleGroup(filtros);
        chip.getStyleClass().add("chip");
        filtrosPane.getChildren().add(chip);
        return chip;
    }

    private void actualizarContadores() {
        LocalDate hoy = LocalDate.now();
        chipTodos.setText("Todos · " + repositorio.socios().size());
        chipsEstado.forEach((estado, chip) -> {
            long cuantos = repositorio.socios().stream().filter(s -> s.estado(hoy) == estado).count();
            chip.setText(estado.etiquetaFiltro() + " · " + cuantos);
        });
    }

    private void aplicarFiltro() {
        LocalDate hoy = LocalDate.now();
        String[] palabras = Textos.paraBuscar(buscarField.getText()).split("\\s+");
        Estado estado = filtros.getSelectedToggle() == null ? null : (Estado) filtros.getSelectedToggle().getUserData();
        filtrados.setPredicate(socio -> {
            if (estado != null && socio.estado(hoy) != estado) {
                return false;
            }
            String nombre = Textos.paraBuscar(socio.nombreCompleto());
            for (String palabra : palabras) {
                if (!nombre.contains(palabra)) {
                    return false;
                }
            }
            return true;
        });
    }
}
