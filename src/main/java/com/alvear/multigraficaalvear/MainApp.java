package com.alvear.multigraficaalvear;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            DatabaseInitializer.initializeDatabase();

            Parent root = FXMLLoader.load(getClass().getResource("/com/alvear/multigraficaalvear/views/LoginView.fxml"));

            Scene scene = new Scene(root);
            primaryStage.setTitle("Multigrafica Alvear - Modulo Ventas");
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR,
                    "No se pudo iniciar el sistema. Verifique la base de datos y los permisos de la carpeta.\n"
                    + e.getMessage()).showAndWait();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
