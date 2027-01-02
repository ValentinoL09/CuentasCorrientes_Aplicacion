package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Uso;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class EstiloServicios {
    private EstiloServicios() {}

    static SVGPath signo(boolean porcentaje) {
        var svg = new SVGPath();
        svg.setContent(porcentaje ?
                "M1 16L16 1M6 4A2.6 2.6 0 1 1 .8 4A2.6 2.6 0 1 1 6 4M16 13A2.6 2.6 0 1 1 10.8 13A2.6 2.6 0 1 1 16 13" :
                "M1 5L9 1L17 5L9 9ZM1 9L9 13L17 9M1 13L9 17L17 13");
        svg.getStyleClass().add("trazo");
        return svg;
    }

    static <T> void selector(ComboBox<T> combo, boolean categoria) {
        SelectorCatalogo.boton(combo, () -> categoria ? signo(false) : EstiloClientes.icono("orden"),
                item -> (categoria ? "" : "Ordenar · ") + item);
        SelectorCatalogo.lista(combo, Object::toString, 260, 7, 245);
    }

    static String importe(FichaServicio f) { return f.cotizar() ? "A cotizar" : dinero(f.centavos()); }

    static Node iconoServicio(FichaServicio f) {
        return IconoServicio.resolver(f.icono(), f.nombre(), f.categoria()).dibujo();
    }

    static HBox fila(Entrada entrada) {
        var s = entrada.ficha();
        var fila = descripcion(iconoServicio(s), s.nombre(), s.grupo());
        fila.setMinWidth(0);
        var precio = texto(importe(s), s.cotizar() ? "cotizacion" : "precio-lista");
        precio.setMinWidth(Region.USE_PREF_SIZE);
        fila.getChildren().add(precio);
        return fila;
    }

    static HBox venta(Uso uso) {
        var fecha = texto(uso.fecha() == null ? "Sin fecha" : EstiloCuentas.FECHA.format(uso.fecha()), "secundario");
        fecha.setMinWidth(90);
        var numero = texto("#" + uso.venta(), "resaltado");
        numero.setMinWidth(Region.USE_PREF_SIZE);
        var cliente = texto(uso.cliente(), "cliente-venta");
        cliente.setMinWidth(0);
        cliente.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(cliente, Priority.ALWAYS);
        String valor = dinero(uso.minimo());
        if (uso.minimo() != uso.maximo()) valor += " a " + dinero(uso.maximo());
        var precio = texto(valor, "negrita");
        precio.setTooltip(new Tooltip(valor));
        var fila = new HBox(15, fecha, numero, cliente, precio);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().add("venta-reciente");
        return fila;
    }
}
