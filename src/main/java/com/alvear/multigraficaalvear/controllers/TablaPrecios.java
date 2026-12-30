package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Edicion;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.Objects;

import static com.alvear.multigraficaalvear.controllers.EstiloServicios.importe;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;

/** Mismas columnas para la revisión, el historial y la operación inversa. */
final class TablaPrecios extends VBox {
    TablaPrecios(String antes, String despues) {
        setMinWidth(0);
        getStyleClass().add("tabla-precios");
        var encabezado = columnas(texto("Servicio", "negrita"), valor(antes, "ayuda"), valor(despues, "resaltado"));
        encabezado.getStyleClass().add("titulos-precios");
        getChildren().add(encabezado);
    }

    static TablaPrecios detalle(Cambio cambio, boolean deshacer) {
        var tabla = deshacer ? new TablaPrecios("Precio actual", "Se restaurará")
                : new TablaPrecios("Precio anterior", "Precio aplicado");
        for (var x : cambio.ediciones()) tabla.agregar(deshacer ? x.inversa() : x, false, null);
        return tabla;
    }

    static String codigo(int id) { return String.format("#%03d", id); }

    private static Label etiqueta(String contenido, String estilo) {
        var l = texto(contenido, estilo);
        l.setMinWidth(0);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setTooltip(new Tooltip(contenido));
        return l;
    }

    private static Label valor(String contenido, String estilo) {
        var l = etiqueta(contenido, estilo);
        l.setAlignment(Pos.CENTER_RIGHT);
        l.setMinWidth(170);
        l.setMaxWidth(170);
        return l;
    }

    private static HBox columnas(Region servicio, Node precio, Node nuevo) {
        servicio.setMinWidth(0);
        servicio.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(servicio, Priority.ALWAYS);
        var fila = new HBox(10, servicio, precio, nuevo);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setMinWidth(0);
        fila.getStyleClass().add("fila-precio");
        return fila;
    }

    private static VBox identidad(Edicion e, boolean oculto) {
        var ficha = e.antes() == null ? e.despues() : e.antes();
        var nombre = etiqueta(ficha.nombre(), "negrita");
        var codigo = texto(codigo(e.id()), "numero-precio");
        codigo.setMinWidth(USE_PREF_SIZE);
        var linea = new HBox(7, nombre, codigo);
        linea.setAlignment(Pos.CENTER_LEFT);
        var categoria = new HBox(8, etiqueta(ficha.grupo(), "ayuda"));
        categoria.setAlignment(Pos.CENTER_LEFT);
        if (oculto) {
            var marca = texto("Fuera del filtro", "fuera-filtro");
            marca.setMinWidth(USE_PREF_SIZE);
            categoria.getChildren().add(marca);
        }
        var datos = new VBox(3, linea, categoria);
        datos.setMinWidth(0);
        if (e.antes() != null && e.despues() != null) {
            if (!e.antes().nombre().equals(e.despues().nombre()) || !e.antes().grupo().equals(e.despues().grupo()))
                datos.getChildren().add(etiqueta("→ " + e.despues().nombre() + " · " + e.despues().grupo(), "ayuda"));
            if (!Objects.equals(e.antes().icono(), e.despues().icono()))
                datos.getChildren().add(etiqueta("Ícono · " + IconoServicio.descripcion(e.antes().icono())
                        + " → " + IconoServicio.descripcion(e.despues().icono()), "ayuda"));
        }
        return datos;
    }

    /** Las casillas son opcionales. Una fila excluida conserva su importe original. */
    void agregar(Edicion e, boolean oculto, CheckBox casilla) {
        var datos = identidad(e, oculto);
        var izquierda = new HBox(11);
        izquierda.setAlignment(Pos.CENTER_LEFT);
        if (casilla != null) izquierda.getChildren().add(casilla);
        izquierda.getChildren().add(datos);
        var anterior = valor(e.antes() == null ? "Sin servicio" : importe(e.antes()), "ayuda");
        var nuevo = valor(e.despues() == null ? "Sin servicio" : importe(e.despues()), "resaltado");
        var derecha = new VBox(2, nuevo);
        derecha.setMinWidth(USE_PREF_SIZE);
        derecha.setAlignment(Pos.CENTER_RIGHT);
        var fila = columnas(izquierda, anterior, derecha);
        if (casilla != null) {
            var omitido = texto("Sin cambio", "ayuda");
            omitido.visibleProperty().bind(casilla.selectedProperty().not());
            omitido.managedProperty().bind(omitido.visibleProperty());
            derecha.getChildren().add(omitido);
            String precio = nuevo.getText();
            casilla.selectedProperty().addListener((o, antes, incluida) -> {
                nuevo.setText(incluida ? precio : anterior.getText());
                nuevo.getTooltip().setText(nuevo.getText());
                nuevo.getStyleClass().remove(incluida ? "ayuda" : "resaltado");
                nuevo.getStyleClass().add(incluida ? "resaltado" : "ayuda");
            });
        }
        getChildren().add(fila);
    }

    static ScrollPane desplazar(VBox filas, double altura) {
        var scroll = new ScrollPane(filas);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(0);
        scroll.setPrefViewportHeight(Math.min(altura, 245));
        scroll.getStyleClass().add("filas-servicios");
        return scroll;
    }
}
