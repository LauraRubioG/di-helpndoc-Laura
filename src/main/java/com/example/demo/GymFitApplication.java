package com.example.demo;

import com.example.demo.controller.MainController;
import com.example.demo.model.SocioRepository;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Objects;

public class GymFitApplication extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        SocioRepository repositorio = new SocioRepository(archivoDeDatos());
        try {
            repositorio.cargar(LocalDate.now());
        } catch (IOException e) {
            // Mejor no abrir que arriesgarse a sobrescribir los datos que no se han podido leer.
            new Alert(Alert.AlertType.ERROR,
                    "No se han podido leer los socios y la aplicación se cerrará para no perder datos.\n\n"
                            + e.getMessage(),
                    ButtonType.CLOSE).showAndWait();
            stage.close();
            return;
        }

        FXMLLoader loader = new FXMLLoader(GymFitApplication.class.getResource("view/main-view.fxml"));
        Parent raiz = loader.load();
        Scene scene = new Scene(raiz, 1180, 760);
        scene.getStylesheets().add(Objects.requireNonNull(
                GymFitApplication.class.getResource("view/estilos.css")).toExternalForm());

        MainController controlador = loader.getController();
        controlador.configurar(repositorio, scene);

        stage.setTitle("GymFit · Socios");
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(640);
        stage.setOnCloseRequest(evento -> {
            if (!controlador.puedeCerrar()) {
                evento.consume();
            }
        });
        stage.show();
    }

    private static Path archivoDeDatos() {
        String indicado = System.getProperty("gymfit.datos");
        return indicado != null
                ? Path.of(indicado)
                : Path.of(System.getProperty("user.home"), ".gymfit", "gymfit.db");
    }
}
