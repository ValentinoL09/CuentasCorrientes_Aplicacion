package com.alvear.multigraficaalvear;

import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.controllers.MainDashboardController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.sql.SQLException;

public class MainApp extends Application {
    private MainDashboardController menu;
    private DatabaseConnection base;

    @Override
    public void start(Stage ventana) {
        try {
            Actualizador actualizador = Actualizador.instalado();
            base = DatabaseConnection.abrir(Path.of("multigrafica.db"), actualizador == null);
            for (String fuente : new String[]{"Inter_400Regular.ttf", "Inter_700Bold.ttf"}) {
                Font.loadFont(MainApp.class.getResource("fonts/" + fuente).toExternalForm(), 13);
            }
            FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("views/MainDashboardView.fxml"));
            loader.setControllerFactory(new FabricaControladores(base));
            var pantalla = Screen.getPrimary().getVisualBounds();
            Scene scene = new Scene(loader.load(), Math.min(1280, pantalla.getWidth() - 24),
                    Math.min(820, pantalla.getHeight() - 56));
            menu = loader.getController();
            menu.configurarActualizaciones(actualizador);
            ventana.setTitle("Multigráfica Alvear" + (actualizador == null ? "" :
                    " · " + actualizador.version() + (Actualizador.enCasa() ? " · PRUEBA EN CASA" : actualizador.demo() ? " · DEMO" : "")));
            ventana.getIcons().add(new Image(MainApp.class.getResource("images/logo.jpg").toExternalForm()));
            ventana.setScene(scene);
            ventana.setMinWidth(Math.min(940, pantalla.getWidth()));
            ventana.setMinHeight(Math.min(610, pantalla.getHeight()));
            ventana.setOnCloseRequest(event -> {
                if (!menu.confirmarSalida()) event.consume();
            });
            ventana.focusedProperty().addListener((obs, antes, activa) -> {
                if (activa) menu.actualizarSiVisible();
            });
            ventana.setMaximized(true);
            ventana.show();
            if (actualizador != null) {
                if (Actualizador.enPrueba() && !menu.resumenDisponible())
                    throw new IllegalStateException("No se pudo consultar la base con la nueva versión.");
                menu.iniciarActualizaciones();
                actualizador.confirmarInicio();
            }
        } catch (Exception e) {
            e.printStackTrace();
            if (Actualizador.enPrueba()) {
                if (e instanceof Actualizador.FalloRespaldo) {
                    var aviso = new Alert(Alert.AlertType.ERROR);
                    aviso.setTitle("Actualización detenida");
                    aviso.setHeaderText("No se pudo verificar el respaldo. Se volverá a la versión anterior.");
                    aviso.setContentText(Actualizador.detalleRespaldo(e));
                    aviso.showAndWait();
                }
                ventana.hide();
                javafx.application.Platform.exit();
                return;
            }
            new Alert(Alert.AlertType.ERROR,
                    "No se pudo iniciar Multigráfica Alvear. Verificá la instalación y el acceso a la base de datos.\n"
                            + (e instanceof SQLException ? "Cerrá el programa y revisá el archivo de datos." : e.getMessage())).showAndWait();
            javafx.application.Platform.exit();
        }
    }

    @Override
    public void stop() {
        try {
            if (menu != null) menu.detener();
        } finally {
            if (base != null) {
                try {
                    base.close();
                } catch (SQLException fallo) {
                    fallo.printStackTrace();
                }
            }
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
