package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;

import java.util.function.Consumer;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.clientes.ConsultaClientes.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class EstiloClientes {
    private EstiloClientes() {}

    static String cssClientes() {
        return EstiloClientes.class.getResource("/com/alvear/multigraficaalvear/css/clientes.css").toExternalForm();
    }

    static SVGPath icono(String tipo) {
        SVGPath svg = new SVGPath();
        svg.setContent(switch (tipo) {
            case "orden" -> "M1 3H10 M1 7H8 M1 11H5 M13 2V14 M10 11L13 14L16 11";
            case "flecha" -> "M1 8H15M10 3L15 8L10 13";
            case "encargado" -> "M11.5 4A3.5 3.5 0 1 1 4.5 4A3.5 3.5 0 1 1 11.5 4M1 16Q1 10 8 10Q15 10 15 16";
            case "cuit" -> "M2 2H16Q18 2 18 4V13Q18 15 16 15H2Q0 15 0 13V4Q0 2 2 2M11 6H15M11 10H15M7.3 6A1.5 1.5 0 1 1 4.3 6A1.5 1.5 0 1 1 7.3 6M3 12Q5.7 8 8.5 12";
            case "telefono" -> "M4 1H2Q0 1 1 5Q4 14 13 16Q16 16 16 14V12L12 10L10 12Q6 10 5 7L7 5L5 1Z";
            case "alternativo" -> "M5 0H12Q14 0 14 2V15Q14 17 12 17H5Q3 17 3 15V2Q3 0 5 0M8 14H9";
            case "correo" -> "M2 2H16Q18 2 18 4V13Q18 15 16 15H2Q0 15 0 13V4Q0 2 2 2M1 4L9 9L17 4";
            case "copiar" -> "M6 6H16V16H6ZM3 11H1V1H11V3";
            default -> throw new IllegalArgumentException(tipo);
        });
        svg.getStyleClass().add("trazo");
        return svg;
    }

    static void lista(ListView<Entrada> lista) {
        lista.setCellFactory(v -> new ListCell<>() {
            { setPrefWidth(0); }
            @Override protected void updateItem(Entrada entrada, boolean vacia) {
                super.updateItem(entrada, vacia);
                setGraphic(null);
                setTooltip(null);
                setAccessibleText(null);
                if (vacia || entrada == null) return;
                var c = entrada.cuenta();
                var encargado = entrada.ficha().encargado();
                var fila = descripcion(EstiloCuentas.avatar(c), c.nombre(),
                        encargado == null || encargado.isBlank() ? "Sin encargado" : encargado);
                boolean debe = entrada.estado() == Estado.DEUDA;
                var saldo = texto(debe ? dinero(c.deuda()) : entrada.estado().titulo, debe ? "precio-lista" : "insignia");
                if (!debe) saldo.getStyleClass().add(entrada.estado() == Estado.AL_DIA ? "saldada" : "sin-ventas");
                saldo.setMinWidth(Region.USE_PREF_SIZE);
                fila.getChildren().add(saldo);
                fila.setMinWidth(0);
                setGraphic(fila);
                String descripcion = c.nombre() + " · #" + c.id() + " · " + saldo.getText();
                setAccessibleText(descripcion);
                setTooltip(new Tooltip(descripcion));
            }
        });
    }

    static void ordenar(ComboBox<Orden> combo) {
        combo.getItems().setAll(Orden.values());
        combo.getSelectionModel().selectFirst();
        combo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Orden item, boolean vacia) {
                super.updateItem(item, vacia);
                setGraphic(icono("orden"));
                if (item != null) combo.setTooltip(new Tooltip("Ordenar · " + item.titulo));
            }
        });
        combo.setCellFactory(v -> new ListCell<>() {
            @Override protected void updateItem(Orden item, boolean vacia) {
                super.updateItem(item, vacia);
                setGraphic(null);
                setAccessibleText(null);
                if (vacia || item == null) return;
                var marca = trazo("ok");
                marca.getStyleClass().add("marca-orden");
                var nombre = texto(item.titulo, "negrita");
                nombre.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(nombre, Priority.ALWAYS);
                var fila = new HBox(10, nombre, marca);
                fila.setAlignment(Pos.CENTER_LEFT);
                setGraphic(fila);
                setAccessibleText(item.titulo);
            }
        });
        var skin = new ComboBoxListViewSkin<>(combo);
        combo.setSkin(skin);
        var popup = (ListView<?>) skin.getPopupContent();
        popup.setId("listaOrden");
        popup.getStylesheets().addAll(css(), EstiloClientes.class.getResource(
                "/com/alvear/multigraficaalvear/css/cuentas.css").toExternalForm());
        popup.setFixedCellSize(42);
        popup.setMinWidth(234);
        popup.setMinHeight(combo.getItems().size() * 42 + 14);
        combo.setVisibleRowCount(combo.getItems().size());
    }

    static HBox dato(String clave, String nombre, String valor, Consumer<String> copiar) {
        var icono = new StackPane(icono(clave));
        icono.getStyleClass().add("simbolo");
        boolean tiene = valor != null && !valor.isBlank();
        var etiqueta = texto(tiene ? valor : "—", "negrita");
        etiqueta.setId("dato-" + clave);
        if (tiene) etiqueta.setTooltip(new Tooltip(valor));
        var datos = new VBox(3, texto(nombre, "secundario"), etiqueta);
        datos.setMinWidth(0);
        HBox.setHgrow(datos, Priority.ALWAYS);
        var fila = new HBox(11, icono, datos);
        if ("correo".equals(clave)) fila.setMaxWidth(Region.USE_PREF_SIZE);
        fila.setMinWidth(0);
        fila.setAlignment(Pos.CENTER_LEFT);
        if (tiene && copiar != null) {
            var boton = new Button("", icono("copiar"));
            boton.setId("copiar-" + clave);
            boton.setAccessibleText("Copiar " + nombre);
            boton.setTooltip(new Tooltip(boton.getAccessibleText()));
            boton.getStyleClass().add("boton-icono");
            boton.setOnAction(e -> copiar.accept(valor));
            fila.getChildren().add(boton);
        }
        return fila;
    }

    static HBox venta(Venta v) {
        var fecha = texto(EstiloCuentas.FECHA.format(v.getFecha()), "secundario");
        var numero = texto("#" + v.getId(), "resaltado");
        var detalle = texto(CuentaCliente.detalle(v), "detalle");
        detalle.setMinWidth(0);
        detalle.setTooltip(new Tooltip(detalle.getText()));
        HBox.setHgrow(detalle, Priority.ALWAYS);
        detalle.setMaxWidth(Double.MAX_VALUE);
        var total = texto(dinero(Importes.centavos(v.getMontoTotal())), "negrita");
        boolean saldada = CuentaCliente.pendiente(v) == 0;
        boolean parcial = Importes.centavos(v.getMontoRecibido()) > 0;
        var estado = texto(saldada ? "Saldada" : parcial ? "Pago parcial" : "Sin pagos", "insignia");
        estado.getStyleClass().add(saldada ? "saldada" : parcial ? "parcial" : "sin-pagos");
        for (var l : new Label[]{fecha, numero, total, estado}) l.setMinWidth(Region.USE_PREF_SIZE);
        var fila = new HBox(12, fecha, numero, detalle, total, estado);
        fila.getStyleClass().add("venta-reciente");
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }
}
