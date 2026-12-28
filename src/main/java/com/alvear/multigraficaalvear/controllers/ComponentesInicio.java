package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.ResumenInicio.Deuda;
import com.alvear.multigraficaalvear.models.ResumenInicio.Reciente;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class ComponentesInicio {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yy");

    private ComponentesInicio() {}

    static String dinero(long centavos) {
        var formato = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-AR"));
        formato.setMaximumFractionDigits(2);
        formato.setMinimumFractionDigits(centavos % 100 == 0 ? 0 : 2);
        return "$ " + formato.format(BigDecimal.valueOf(centavos, 2));
    }

    static ImageView icono(String nombre, int lado) {
        String ruta = "/com/alvear/multigraficaalvear/images/menu/" + nombre + ".png";
        ImageView vista = new ImageView(new Image(ComponentesInicio.class.getResource(ruta).toExternalForm()));
        vista.setFitWidth(lado);
        vista.setFitHeight(lado);
        vista.setPreserveRatio(true);
        vista.setSmooth(true);
        return vista;
    }

    static void tarjeta(Button boton, String icono, String descripcion) {
        var glifo = new StackPane(icono(icono, 29));
        glifo.getStyleClass().add("glifo");
        HBox arriba = new HBox(glifo);
        arriba.setAlignment(Pos.TOP_LEFT);
        if (!"ventas".equals(icono)) {
            Region separador = new Region();
            HBox.setHgrow(separador, Priority.ALWAYS);
            SVGPath flecha = new SVGPath();
            flecha.setContent("M2 9 H17 M11 3 L17 9 L11 15");
            flecha.getStyleClass().add("flecha");
            arriba.getChildren().addAll(separador, flecha);
        } else {
            var bordes = new Rectangle();
            bordes.setArcWidth(32);
            bordes.setArcHeight(32);
            bordes.widthProperty().bind(boton.widthProperty());
            bordes.heightProperty().bind(boton.heightProperty());
            boton.setClip(bordes);
        }
        var titulo = etiqueta(boton.getText(), "nombre-tarjeta");
        var detalle = etiqueta(descripcion, "detalle-tarjeta");
        var contenido = new VBox(6, arriba, new VBox(2, titulo, detalle));
        contenido.setMouseTransparent(true);
        contenido.prefWidthProperty().bind(boton.widthProperty().subtract(44));
        boton.setMinWidth(0);
        boton.setGraphic(contenido);
        boton.setAccessibleText(boton.getText() + ". " + descripcion);
    }

    static Label etiqueta(String texto, String estilo) {
        Label label = new Label(texto);
        label.getStyleClass().add(estilo);
        return label;
    }

    private static Label cliente(String nombre) {
        var label = etiqueta(nombre, "cliente");
        label.setMinWidth(0);
        label.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label, Priority.ALWAYS);
        return label;
    }

    private static Button fila(HBox contenido, int alto, String ayuda, Runnable seleccionar) {
        Button boton = new Button();
        boton.getStyleClass().add("fila-menu");
        boton.setMinWidth(0);
        boton.setMaxWidth(Double.MAX_VALUE);
        boton.setPrefHeight(alto);
        boton.setMinHeight(Region.USE_PREF_SIZE);
        contenido.setAlignment(Pos.CENTER_LEFT);
        contenido.setMouseTransparent(true);
        contenido.prefWidthProperty().bind(boton.widthProperty().subtract(38));
        boton.setGraphic(contenido);
        boton.setAccessibleText(ayuda);
        boton.setTooltip(new Tooltip(ayuda));
        boton.setOnAction(event -> seleccionar.run());
        return boton;
    }

    static Button deuda(Deuda deuda, Runnable seleccionar) {
        String saldo = dinero(deuda.saldo());
        var fila = new HBox(10, cliente(deuda.nombre()), etiqueta(saldo, "importe"));
        String ayuda = deuda.nombre() + " · " + deuda.ventas() + (deuda.ventas() == 1 ? " venta" : " ventas")
                + " · " + saldo + "\nVer cuenta corriente";
        return fila(fila, 37, ayuda, seleccionar);
    }

    static Button venta(Reciente venta, Runnable seleccionar) {
        var numero = etiqueta("#" + venta.id(), "dato");
        numero.setMinWidth(47);
        var fecha = etiqueta(FECHA.format(venta.fecha()), "dato");
        fecha.setMinWidth(58);
        var estado = etiqueta(venta.estado(), "estado");
        estado.getStyleClass().add(venta.recibido() >= venta.total() ? "saldada"
                : venta.recibido() > 0 ? "parcial" : "sin-pagos");
        StackPane espacio = new StackPane(estado);
        espacio.setAlignment(Pos.CENTER_LEFT);
        espacio.setMinWidth(93);
        var importe = etiqueta(dinero(venta.total()), "importe");
        importe.setAlignment(Pos.CENTER_RIGHT);
        importe.setMinWidth(Region.USE_PREF_SIZE);
        importe.setPrefWidth(Math.max(98, importe.prefWidth(-1)));
        var fila = new HBox(10, numero, fecha, cliente(venta.cliente()), espacio, importe);
        return fila(fila, 42, "Ver venta " + numero.getText() + " · " + fecha.getText() + " · "
                + venta.cliente() + " · " + venta.estado() + " · " + importe.getText(), seleccionar);
    }
}
