package com.alvear.multigraficaalvear.controllers;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.Objects;

import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;

/** La selección queda en el formulario hasta guardar el servicio. */
final class SelectorIconoServicio extends HBox {
    private final TextField nombre;
    private final TextField categoria;
    private final StackPane muestra = new StackPane();
    private final Label titulo = texto("", "negrita");
    private final Label modo = texto("", "ayuda");
    private final Button automatico = new Button("Usar automático");
    private String manual;

    SelectorIconoServicio(String inicial, TextField nombre, TextField categoria) {
        this.nombre = nombre;
        this.categoria = categoria;
        manual = inicial;
        var detalles = new VBox(3, titulo, modo);
        HBox.setHgrow(detalles, Priority.ALWAYS);
        titulo.setId("nombreIcono");
        modo.setId("modoIcono");
        automatico.setId("btnAutomatico");
        automatico.getStyleClass().add("volver-auto");
        automatico.managedProperty().bind(automatico.visibleProperty());
        automatico.setOnAction(e -> elegir(null));
        var cambiar = new Button("Elegir ícono");
        cambiar.getStyleClass().addAll("accion-venta", "limpiar");
        cambiar.setId("btnElegirIcono");
        cambiar.setOnAction(e -> abrir());
        getStyleClass().add("selector-icono");
        setSpacing(12);
        setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(muestra, detalles, automatico, cambiar);
        nombre.textProperty().addListener(o -> actualizar());
        categoria.textProperty().addListener(o -> actualizar());
        actualizar();
    }

    String manual() { return manual; }

    private void elegir(String valor) {
        manual = valor;
        actualizar();
    }

    private IconoServicio actual() {
        return IconoServicio.resolver(manual, nombre.getText(), categoria.getText());
    }

    private void actualizar() {
        var icono = actual();
        if (!Objects.equals(icono, muestra.getUserData())) {
            muestra.setUserData(icono);
            muestra.getChildren().setAll(icono.dibujo());
            titulo.setText("Ícono · " + icono.nombre);
        }
        boolean fijo = IconoServicio.buscar(manual) != null;
        automatico.setVisible(fijo);
        modo.setText(fijo ? "Elegido a mano" : "Automático");
    }

    private void abrir() {
        var d = crear(padre(this), "Elegir ícono", 674);
        var panel = d.getDialogPane();
        panel.getStylesheets().add(getClass().getResource(
                "/com/alvear/multigraficaalvear/css/servicios.css").toExternalForm());
        var grilla = new GridPane();
        grilla.setHgap(8);
        grilla.setVgap(8);
        for (int i = 0; i < 6; i++) {
            var columna = new ColumnConstraints();
            columna.setPercentWidth(100.0 / 6);
            grilla.getColumnConstraints().add(columna);
        }
        var seleccionado = actual();
        for (var icono : IconoServicio.values()) {
            var opcion = new Button(icono.nombre, icono.dibujo());
            opcion.setId("icono-" + icono.clave);
            opcion.getStyleClass().add("opcion-icono");
            opcion.setContentDisplay(ContentDisplay.TOP);
            opcion.setMaxWidth(Double.MAX_VALUE);
            if (icono == seleccionado) {
                opcion.getStyleClass().add("icono-actual");
                opcion.setAccessibleText(icono.nombre + ", ícono actual");
            }
            opcion.setOnAction(e -> {
                elegir(icono.clave);
                d.close();
            });
            grilla.add(opcion, icono.ordinal() % 6, icono.ordinal() / 6);
        }
        var tituloBanco = parrafo("Elegir ícono", "titulo-edicion");
        var ayuda = parrafo("Elegí uno para mantenerlo aunque cambies el nombre o la categoría.", "ayuda");
        panel.setContent(new VBox(12, tituloBanco, ayuda, grilla));
        var sugerido = IconoServicio.resolver(null, nombre.getText(), categoria.getText());
        var usar = boton(d, "Automático · " + sugerido.nombre, ButtonBar.ButtonData.LEFT, "deshacer");
        usar.setId("btnSugerido");
        usar.setGraphic(sugerido.dibujo());
        boton(d, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        if (d.showAndWait().map(t -> t.getButtonData() == ButtonBar.ButtonData.LEFT).orElse(false))
            elegir(null);
    }
}
