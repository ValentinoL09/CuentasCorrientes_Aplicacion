package com.alvear.multigraficaalvear.controllers;

import javafx.util.Callback;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;

import java.io.IOException;

public class LoginController {

    private final Callback<Class<?>, Object> fabrica;

    public LoginController(Callback<Class<?>, Object> fabrica) {
        this.fabrica = fabrica;
    }

    @FXML
    private ImageView imgLogo;
    @FXML
    private Button btnIngresar; // Lo usamos para obtener la ventana actual al hacer clic

    @FXML
    private void iniciarSesion() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/alvear/multigraficaalvear/views/MainDashboardView.fxml"));
            loader.setControllerFactory(fabrica);
            Parent root = loader.load();
            Stage stage = new Stage();
            stage.setTitle("Multigrafica Alvear - Dashboard");
            stage.setScene(new Scene(root));
            stage.show();

            // Cerramos la ventana del login
            Stage currentStage = (Stage) btnIngresar.getScene().getWindow();
            currentStage.close();
            
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}