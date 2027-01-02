package com.alvear.multigraficaalvear.controllers;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.util.function.Function;
import java.util.function.Supplier;

import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

/** Comparte la lista emergente sin modificar el filtro ni la selección de cada pantalla. */
final class SelectorCatalogo {
    private static final int ALTO_FILA = 42;

    private SelectorCatalogo() {}

    static <T> void boton(ComboBox<T> combo, Supplier<Node> icono, Function<T,String> ayuda) {
        combo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(T item, boolean vacia) {
                super.updateItem(item, vacia);
                setGraphic(icono.get());
                combo.setTooltip(vacia || item == null ? null : new Tooltip(ayuda.apply(item)));
            }
        });
    }

    static <T> void lista(ComboBox<T> combo, Function<T,String> rotulo, int ancho, int filas, double anchoCelda) {
        combo.setCellFactory(v -> new ListCell<>() {
            { setPrefWidth(anchoCelda); }
            @Override protected void updateItem(T item, boolean vacia) {
                super.updateItem(item, vacia);
                setGraphic(null);
                setAccessibleText(null);
                if (vacia || item == null) return;
                var marca = trazo("ok");
                marca.getStyleClass().add("marca-orden");
                String etiqueta = rotulo.apply(item);
                var nombre = texto(etiqueta, "negrita");
                nombre.setMinWidth(0);
                nombre.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(nombre, Priority.ALWAYS);
                var fila = new HBox(10, nombre, marca);
                fila.setAlignment(Pos.CENTER_LEFT);
                setGraphic(fila);
                setAccessibleText(etiqueta);
            }
        });
        var skin = new ComboBoxListViewSkin<>(combo);
        combo.setSkin(skin);
        var popup = (ListView<?>) skin.getPopupContent();
        popup.setId("listaOrden");
        popup.getStylesheets().addAll(css(), SelectorCatalogo.class.getResource(
                "/com/alvear/multigraficaalvear/css/cuentas.css").toExternalForm());
        popup.setFixedCellSize(ALTO_FILA);
        popup.setMinWidth(ancho);
        combo.setVisibleRowCount(filas);
        // Las categorías cambian al editar servicios, incluso después de crear la vista.
        Runnable ajustar = () -> popup.setMinHeight(ALTO_FILA * Math.min(filas, combo.getItems().size()) + 14);
        ajustar.run();
        combo.addEventHandler(ComboBoxBase.ON_SHOWING, e -> ajustar.run());
    }
}
