package com.alvear.multigraficaalvear;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.controllers.MainDashboardController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class MainApp extends Application {
    @Override
    public void start(Stage ventana) {
        try {
            DatabaseInitializer.initializeDatabase();
            for (String fuente : new String[]{"Inter_400Regular.ttf", "Inter_700Bold.ttf"}) {
                Font.loadFont(MainApp.class.getResource("fonts/" + fuente).toExternalForm(), 13);
            }
            FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("views/MainDashboardView.fxml"));
            var pantalla = Screen.getPrimary().getVisualBounds();
            Scene scene = new Scene(loader.load(), Math.min(1280, pantalla.getWidth() - 24),
                    Math.min(820, pantalla.getHeight() - 56));
            MainDashboardController menu = loader.getController();
            ventana.setTitle("Multigráfica Alvear");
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
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR,
                    "No se pudo iniciar Multigráfica Alvear. Verificá la instalación y el acceso a la base de datos.\n"
                            + e.getMessage()).showAndWait();
        }
    }

    @Override
    public void stop() {
        DatabaseConnection.getInstance().disconnect();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
