package com.alvear.multigraficaalvear.interfaz;

import com.alvear.multigraficaalvear.FabricaControladores;
import com.alvear.multigraficaalvear.MainApp;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.controllers.MainDashboardController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Usa la vista y la fábrica reales, sin lanzar MainApp, el actualizador ni los respaldos. */
final class Menu {
    private final FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("views/MainDashboardView.fxml"));
    private final BorderPane marco;
    final MainDashboardController controlador;

    Menu(FuenteConexion fuente) throws Exception {
        loader.setControllerFactory(new FabricaControladores(fuente));
        marco = loader.load();
        controlador = loader.getController();
        new Scene(marco, 1280, 720);
    }

    private Node nodo(String id) {
        return assertInstanceOf(Node.class, loader.getNamespace().get(id), id);
    }

    String texto(String id) { return ((Label) nodo(id)).getText(); }
    boolean visible(String id) { return nodo(id).isVisible(); }

    void pulsar(String id) {
        var boton = (Button) nodo(id);
        assertTrue(boton.isVisible() && !boton.isDisabled(), id);
        boton.fire();
    }

    String mensajeVacio(String id) {
        var hijos = ((VBox) nodo(id)).getChildren();
        assertEquals(1, hijos.size());
        return assertInstanceOf(Label.class, hijos.get(0)).getText();
    }

    List<Button> filas(String id) {
        return ((VBox) nodo(id)).getChildren().stream()
                .filter(Button.class::isInstance).map(Button.class::cast).toList();
    }

    void volver() {
        assertFalse(visible("btnActualizaciones"));
        pulsar("btnInicio");
        assertSame(nodo("inicio"), marco.getCenter());
        assertFalse(visible("btnInicio"));
        assertTrue(visible("btnActualizaciones"));
        assertTrue(visible("resumen"));
    }

    Node buscar(String id) {
        marco.applyCss();
        marco.layout();
        var control = marco.getCenter().lookup("#" + id);
        assertNotNull(control, "Falta el control " + id);
        return control;
    }

    Stage mostrar() {
        var ventana = new Stage();
        ventana.setScene(marco.getScene());
        ventana.show();
        return ventana;
    }

    void accion(String id) {
        var boton = assertInstanceOf(ButtonBase.class, buscar(id), id);
        assertTrue(boton.isVisible() && !boton.isDisabled(), id);
        boton.fire();
    }

    void escribir(String id, String valor) {
        ((TextField) buscar(id)).setText(valor);
    }

    void importe(String id, String esperado) {
        assertEquals(esperado, ((Label) buscar(id)).getText(), id);
    }
}
