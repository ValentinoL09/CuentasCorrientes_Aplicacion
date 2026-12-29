package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class EstiloCuentas {
    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private EstiloCuentas() {}

    private record OpcionOrden(String titulo, String ayuda, String trazado) {
        static OpcionOrden de(CuentaCliente.Orden criterio) {
            return switch (criterio) {
                case DEUDA -> new OpcionOrden("Deuda", "De mayor a menor",
                        "M1 3H10 M1 7H8 M1 11H5 M13 2V14 M10 11L13 14L16 11");
                case NOMBRE -> new OpcionOrden("Nombre", "De la A a la Z",
                        "M1 8L4 1L7 8 M2 6H6 M10 9H16L10 16H16 M3 11V16 M0 13L3 16L6 13");
                case ANTIGUEDAD -> new OpcionOrden("Antigüedad", "Más antigua primero",
                        "M8 1A7 7 0 1 1 8 15A7 7 0 1 1 8 1 M8 4V8L11 10");
            };
        }

        SVGPath icono() {
            var icono = new SVGPath();
            icono.setContent(trazado);
            icono.getStyleClass().add("simbolo-orden");
            return icono;
        }

        HBox fila() {
            var fondo = new StackPane(icono());
            fondo.getStyleClass().add("icono-orden");
            var fila = descripcion(fondo, titulo, ayuda);
            var tilde = trazo("ok");
            tilde.getStyleClass().add("marca-orden");
            fila.getChildren().add(tilde);
            return fila;
        }
    }

    private static ListCell<CuentaCliente.Orden> celdaOrden(boolean compacta) {
        return new ListCell<>() {
            @Override protected void updateItem(CuentaCliente.Orden criterio, boolean vacia) {
                super.updateItem(criterio, vacia);
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                if (vacia || criterio == null) return;
                var opcion = OpcionOrden.de(criterio);
                if (compacta) setText(criterio == CuentaCliente.Orden.NOMBRE ? "Nombre A–Z" : criterio.toString());
                setGraphic(compacta ? opcion.icono() : opcion.fila());
                setAccessibleText(opcion.titulo() + ", " + opcion.ayuda());
            }
        };
    }

    static void orden(ComboBox<CuentaCliente.Orden> combo) {
        combo.setButtonCell(celdaOrden(true));
        combo.setCellFactory(lista -> celdaOrden(false));
        // El desplegable de JavaFX se dibuja en otra ventana, fuera de la vista de cuentas.
        var skin = new ComboBoxListViewSkin<>(combo);
        combo.setSkin(skin);
        var lista = (ListView<?>) skin.getPopupContent();
        lista.setId("listaOrden");
        lista.getStylesheets().addAll(css(),
                EstiloCuentas.class.getResource("/com/alvear/multigraficaalvear/css/cuentas.css").toExternalForm());
        lista.setFixedCellSize(55);
        lista.setMinHeight(lista.getFixedCellSize() * combo.getItems().size() + 14);
        lista.setMinWidth(242);
        combo.setVisibleRowCount(CuentaCliente.Orden.values().length);
    }

    static Label avatar(CuentaCliente c) {
        var partes = c.nombre().split(" · #",2)[0].strip().split("\\s+");
        String letras = partes[0].substring(0, 1);
        if (partes.length > 1) letras += partes[partes.length-1].substring(0, 1);
        var inicial = texto(letras.toUpperCase(Locale.ROOT), "iniciales");
        inicial.getStyleClass().add("tono" + Math.floorMod(c.id()+3, 6));
        return inicial;
    }

    static void clientes(ListView<CuentaCliente> lista) {
        lista.setCellFactory(view -> new ListCell<>() {
            { setPrefWidth(0); }
            @Override protected void updateItem(CuentaCliente c, boolean vacia) {
                super.updateItem(c, vacia);
                setGraphic(null);
                setTooltip(null);
                if (vacia || c == null) return;
                var fila = descripcion(avatar(c), c.nombre(), c.resumen());
                fila.setMinWidth(0);
                fila.getChildren().add(texto(dinero(c.deuda()), "precio-lista"));
                setGraphic(fila);
                String dato = c.masAntigua() == null ? "" : "\nPendiente más antigua · " + FECHA.format(c.masAntigua());
                setTooltip(new Tooltip(c.nombre() + " · " + dinero(c.deuda()) + dato));
            }
        });
    }

    static void ventas(TableView<Venta> tabla) {
        columna(tabla, "Venta y detalle", 146, "izquierda", v -> {
            var descripcion = texto(CuentaCliente.detalle(v), "secundario");
            var detalle = new VBox(2, texto("#" + v.getId(), "negrita"), descripcion);
            detalle.setAlignment(Pos.CENTER_LEFT);
            if (!descripcion.getText().isBlank()) {
                var ayuda = new Tooltip(descripcion.getText());
                ayuda.setWrapText(true);
                ayuda.setMaxWidth(420);
                Tooltip.install(detalle, ayuda);
            }
            return detalle;
        });
        columna(tabla, "Fecha", 99, "centro", v -> texto(FECHA.format(v.getFecha()), "secundario"));
        columna(tabla, "Estado", 108, "centro", v -> {
            var etiqueta = new Label();
            estado(etiqueta, Importes.centavos(v.getMontoTotal()), Importes.centavos(v.getMontoRecibido()));
            return etiqueta;
        });
        columna(tabla, "Total", 100, "derecha", v -> importe(Importes.centavos(v.getMontoTotal()), false));
        columna(tabla, "Pagado", 100, "derecha", v -> importe(Importes.centavos(v.getMontoRecibido()), false));
        columna(tabla, "Pendiente", 110, "derecha", v -> importe(CuentaCliente.pendiente(v), true));
        ajustar(tabla, .219, .152, .16, .146, .146, .169);
    }

    private static Label importe(long valor, boolean destacar) {
        var label = texto(dinero(valor), destacar ? "negrita" : "importe-cuenta");
        label.setTooltip(new Tooltip(label.getText()));
        return label;
    }

    static void pagos(ListView<Pago> lista, Consumer<Pago> editar) {
        lista.setCellFactory(view -> new ListCell<>() {
            { setPrefWidth(0); }
            @Override protected void updateItem(Pago pago, boolean vacia) {
                super.updateItem(pago, vacia);
                setGraphic(null);
                if (vacia || pago == null) return;
                var accion = new Button("Modificar", trazo("editar"));
                accion.getStyleClass().addAll("enlace", "modificar");
                accion.setAccessibleText("Modificar pago #" + pago.getId());
                accion.setTooltip(new Tooltip(accion.getAccessibleText()));
                accion.setOnAction(e -> editar.accept(pago));
                var fecha = new VBox(2, texto("#" + pago.getId(), "negrita"),
                        texto(FECHA.format(pago.getFecha()), "secundario"));
                fecha.setMinWidth(Region.USE_PREF_SIZE);
                fecha.setAlignment(Pos.CENTER_LEFT);
                Region espacio = new Region();
                HBox.setHgrow(espacio, Priority.ALWAYS);
                var fila = new HBox(9, fecha, espacio, importe(Importes.centavos(pago.getMontoPagado()), true), accion);
                fila.setAlignment(Pos.CENTER_LEFT);
                fila.setMaxWidth(Double.MAX_VALUE);
                setGraphic(fila);
            }
        });
    }
}
