package com.alvear.multigraficaalvear.controllers;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.Popup;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.*;

import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

/** La lista filtrada no altera el catálogo ni selecciona al primer homónimo. */
final class SelectorVenta<T> extends SkinBase<ComboBox<T>> {
    private final TextField entrada = new TextField();
    private final StackPane icono = new StackPane();
    private final Popup ventana = new Popup();
    private final ListView<T> lista = new ListView<>();
    private final VBox panel;
    private final Function<T,String> nombre, indice;
    private final Function<T,Node> simbolo;
    private final Runnable alElegir;
    private boolean interno;
    private T anterior;

    SelectorVenta(ComboBox<T> combo, String titulo, String dato, Function<T,String> nombre,
                  Function<T,String> indice, Function<T,Node> simbolo,
                  Function<T,Node> fila, Runnable alElegir) {
        super(combo);
        this.nombre = nombre;
        this.indice = indice;
        this.simbolo = simbolo;
        this.alElegir = alElegir;
        combo.setFocusTraversable(false);
        entrada.setId(combo.getId() + "Texto");
        entrada.setAccessibleText(titulo);
        entrada.setMinWidth(35);
        entrada.setPrefColumnCount(6);
        entrada.promptTextProperty().bind(combo.promptTextProperty());
        HBox.setHgrow(entrada, Priority.ALWAYS);
        var flecha = botonIcono("Mostrar " + titulo, "abajo");
        flecha.setFocusTraversable(false);
        flecha.setOnAction(e -> {
            if (combo.isShowing()) combo.hide();
            else { entrada.requestFocus(); entrada.selectAll(); combo.show(); }
        });
        var caja = new HBox(8, icono, entrada, flecha);
        caja.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(caja);
        icono.setOnMouseClicked(e -> { entrada.requestFocus(); entrada.selectAll(); combo.show(); });

        var espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        var cabecera = new HBox(new Label(titulo), espacio, new Label(dato));
        cabecera.getStyleClass().add("titulos-lista");
        lista.setId(combo.getId() + "Lista");
        lista.setFocusTraversable(false);
        lista.setFixedCellSize(55);
        lista.setPlaceholder(new Label("Sin coincidencias"));
        lista.setCellFactory(v -> new ListCell<>() {
            { setOnMouseClicked(e -> { if (!isEmpty()) elegir(getItem()); }); }
            @Override protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : fila.apply(item));
            }
        });
        panel = new VBox(cabecera, lista);
        panel.getStylesheets().add(css());
        panel.getStyleClass().add("lista-venta");
        ventana.getContent().add(panel);
        ventana.setAutoHide(true);
        ventana.setAutoFix(true);
        ventana.setConsumeAutoHidingEvents(false);
        ventana.setOnHidden(e -> combo.hide());
        combo.showingProperty().addListener((o,antes,mostrar) -> {
            if (!mostrar) { ventana.hide(); return; }
            var posicion = combo.localToScreen(combo.getBoundsInLocal());
            if (posicion == null) { combo.hide(); return; }
            filtrar();
            panel.setPrefWidth(Math.max(364, combo.getWidth()));
            ventana.show(combo, posicion.getMinX(), posicion.getMaxY()+4);
        });
        combo.valueProperty().addListener((o,antes,valor) -> {
            if (!interno) mostrar(valor);
        });
        combo.sceneProperty().addListener((o,antes,escena) -> { if (escena == null) combo.hide(); });
        entrada.textProperty().addListener((o,previo,texto) -> {
            if (interno) return;
            if (combo.getValue() != null) {
                anterior = combo.getValue();
                interno = true;
                combo.setValue(null);
                interno = false;
            }
            icono.getChildren().setAll(trazo("buscar"));
            if (entrada.isFocused()) {
                if (combo.isShowing()) filtrar();
                else combo.show();
            }
        });
        entrada.focusedProperty().addListener((o,antes,activo) -> {
            combo.pseudoClassStateChanged(PseudoClass.getPseudoClass("activo"), activo);
            if (activo) Platform.runLater(entrada::selectAll);
            else {
                combo.hide();
                resolverExacto();
                anterior = null;
            }
        });
        entrada.setOnMouseClicked(e -> { if (!combo.isShowing()) combo.show(); });
        entrada.addEventFilter(KeyEvent.KEY_PRESSED, this::tecla);
        combo.setSkin(this);
        mostrar(combo.getValue());
    }

    static String normal(String s) {
        return Normalizer.normalize(s == null ? "" : s.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private void filtrar() {
        var combo = getSkinnable();
        String q = combo.getValue() == null ? normal(entrada.getText()) : "";
        lista.getItems().setAll(combo.getItems().stream()
                .filter(v -> q.isEmpty() || normal(indice.apply(v)).contains(q)).toList());
        int filas = Math.min(6, Math.max(1,lista.getItems().size()));
        lista.setPrefHeight(filas * 55 + 3);
        lista.setMinHeight(Region.USE_PREF_SIZE);
        lista.setMaxHeight(Region.USE_PREF_SIZE);
        int i = Math.max(0, lista.getItems().indexOf(combo.getValue()));
        lista.getSelectionModel().select(i);
        lista.scrollTo(i);
        if (ventana.isShowing()) ventana.sizeToScene();
    }

    private void tecla(KeyEvent e) {
        ComboBox<T> combo = getSkinnable();
        KeyCode k = e.getCode();
        if (k == KeyCode.DOWN || k == KeyCode.UP) {
            if (!combo.isShowing()) combo.show();
            else if (k == KeyCode.DOWN) lista.getSelectionModel().selectNext();
            else lista.getSelectionModel().selectPrevious();
            lista.scrollTo(lista.getSelectionModel().getSelectedIndex());
        } else if (k == KeyCode.ESCAPE) {
            combo.hide();
            if (anterior != null && combo.getItems().contains(anterior)) combo.setValue(anterior);
            else mostrar(combo.getValue());
        } else if (k == KeyCode.ENTER) {
            if (!combo.isShowing()) combo.show();
            else if (lista.getSelectionModel().getSelectedItem()!=null) elegir(lista.getSelectionModel().getSelectedItem());
        } else if (k == KeyCode.TAB) {
            if (combo.isShowing() && lista.getItems().size()==1) combo.setValue(lista.getItems().get(0));
            combo.hide();
            return;
        } else return;
        e.consume();
    }

    private void elegir(T valor) {
        getSkinnable().setValue(valor);
        mostrar(valor);
        alElegir.run();
    }

    private void mostrar(T valor) {
        getSkinnable().hide();
        anterior = null;
        interno = true;
        entrada.setText(valor == null ? "" : nombre.apply(valor));
        icono.getChildren().setAll(valor == null ? trazo("buscar") : simbolo.apply(valor));
        entrada.getStyleClass().remove("negrita");
        if (valor != null) entrada.getStyleClass().add("negrita");
        entrada.positionCaret(0);
        interno = false;
    }

    void resolverExacto() {
        var combo = getSkinnable();
        if (combo.getValue()!=null || !hayTexto()) return;
        String q = normal(entrada.getText());
        var coincidencias = combo.getItems().stream().filter(v -> normal(nombre.apply(v)).equals(q)).limit(2).toList();
        if (coincidencias.size()==1) combo.setValue(coincidencias.get(0));
    }

    boolean hayTexto() { return !entrada.getText().isBlank(); }
    void enfocar() { entrada.requestFocus(); entrada.selectAll(); }
    void limpiar() { getSkinnable().setValue(null); mostrar(null); }

    void recargar(java.util.List<T> opciones, ToIntFunction<T> id) {
        var combo = getSkinnable();
        T elegido = combo.getValue();
        String texto = entrada.getText();
        combo.hide();
        combo.getItems().setAll(opciones);
        if (elegido != null) {
            T nuevo = opciones.stream().filter(o -> id.applyAsInt(o)==id.applyAsInt(elegido)).findFirst().orElse(null);
            combo.setValue(nuevo);
            mostrar(nuevo);
        } else if (!texto.isBlank()) {
            entrada.setText(texto);
        }
    }
}
