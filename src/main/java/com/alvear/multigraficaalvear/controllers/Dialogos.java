package com.alvear.multigraficaalvear.controllers;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import javafx.stage.Window;
import java.util.Objects;

import static com.alvear.multigraficaalvear.controllers.EstiloVentas.css;

final class Dialogos {
    private Dialogos() {}

    static Dialog<ButtonType> crear(Window ventana, String titulo, double ancho) {
        var d = new Dialog<ButtonType>();
        d.initOwner(ventana);
        d.setTitle(titulo);
        var panel = d.getDialogPane();
        panel.getStylesheets().addAll(css(), EstiloClientes.cssClientes());
        panel.getStyleClass().addAll("dialogo-venta", "dialogo-cliente");
        panel.setPrefWidth(ancho);
        return d;
    }

    static Button boton(Dialog<ButtonType> d, String texto, ButtonBar.ButtonData rol, String estilo) {
        var tipo = new ButtonType(texto, rol);
        var panel = d.getDialogPane();
        panel.getButtonTypes().add(tipo);
        var b = (Button) panel.lookupButton(tipo);
        b.getStyleClass().addAll("accion-venta", estilo);
        return b;
    }

    static Label parrafo(String contenido, String estilo) {
        var l = EstiloVentas.texto(contenido, estilo);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    static boolean confirmar(Window padre, String titulo, String mensaje, String accion, boolean riesgo) {
        var dialogo = crear(padre, titulo, 456);
        dialogo.getDialogPane().setContent(new VBox(11, parrafo(titulo, "subtitulo"), parrafo(mensaje, "ayuda")));
        var cancelar = boton(dialogo, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var aceptar = boton(dialogo, accion, ButtonBar.ButtonData.OK_DONE, riesgo ? "peligro" : "confirmar");
        aceptar.setDefaultButton(false);
        cancelar.setDefaultButton(true);
        return dialogo.showAndWait().map(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).orElse(false);
    }

    static TextField campo(GridPane rejilla, int x, int y, String id, String nombre, String valor, String ejemplo) {
        var campo = new TextField(Objects.toString(valor, ""));
        campo.setId(id);
        campo.setPromptText(ejemplo);
        campo.setAccessibleText(nombre);
        campo.getStyleClass().add("entrada");
        var etiqueta = EstiloVentas.texto(nombre, "etiqueta");
        etiqueta.setLabelFor(campo);
        rejilla.add(new VBox(7, etiqueta, campo), x, y);
        return campo;
    }

    static void error(Label aviso, Dialog<?> d, String mensaje) {
        aviso.setText(mensaje);
        aviso.setVisible(true);
        aviso.setManaged(true);
        d.getDialogPane().getScene().getWindow().sizeToScene();
    }

    static ScrollPane conDesplazamiento(VBox cuerpo, Window ventana) {
        cuerpo.setPadding(new Insets(3));
        // Un DialogPane usa la altura preferida del contenido, incluso con un máximo menor.
        double limite = pantalla(ventana).getVisualBounds().getHeight() - 170;
        var area = new ScrollPane(cuerpo) {
            @Override protected double computePrefHeight(double ancho) {
                return Math.min(limite, super.computePrefHeight(ancho));
            }
        };
        area.setMinHeight(0);
        area.getStyleClass().add("formulario-cliente");
        area.setFitToWidth(true);
        area.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return area;
    }

    private static Screen pantalla(Window w) {
        return Screen.getScreensForRectangle(w.getX(), w.getY(), w.getWidth(), w.getHeight())
                .stream().findFirst().orElse(Screen.getPrimary());
    }

    static void ajustarAltura(Dialog<?> dialogo) {
        if (!dialogo.isShowing()) return;
        var w = dialogo.getDialogPane().getScene().getWindow();
        w.sizeToScene();
        var limites = pantalla(w).getVisualBounds();
        if (w.getY() + w.getHeight() > limites.getMaxY())
            w.setY(Math.max(limites.getMinY(), limites.getMaxY() - w.getHeight() - 8));
    }

    static Window padre(Node n) { return n.getScene().getWindow(); }

}
