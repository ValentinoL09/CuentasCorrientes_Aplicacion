package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.CajaDAO.*;
import com.alvear.multigraficaalvear.models.Cliente;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.util.converter.LocalDateStringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.function.Consumer;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloCuentas.FECHA;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class EstiloCaja {
    private EstiloCaja() {}
    private static final DateTimeFormatter CORTA = DateTimeFormatter.ofPattern("dd/MM");
    record Rango(LocalDate desde, LocalDate hasta) {}

    static void valor(Label etiqueta, long monto) {
        String importe = dinero(monto);
        etiqueta.setText(importe);
        etiqueta.setTooltip(new Tooltip(importe));
        etiqueta.getStyleClass().remove("monto-largo");
        if (importe.length() > 13) etiqueta.getStyleClass().add("monto-largo");
    }

    private static Node cliente(VentaAlCierre v) {
        var cliente = new Cliente();
        cliente.setId(v.clienteId());
        cliente.setNombreEmpresa(v.cliente());
        var ficha = descripcion(iniciales(cliente), v.cliente(), v.detalle().replaceAll("\\s+", " "));
        ficha.setMinWidth(0);
        var pista = new Tooltip(v.cliente() + " · #" + v.clienteId() + "\n" + v.detalle());
        pista.setWrapText(true);
        pista.setMaxWidth(420);
        Tooltip.install(ficha, pista);
        return ficha;
    }

    private static Label tipo(Movimiento m) {
        var etiqueta = texto(switch (m.tipo()) {
            case VENTA -> "Venta";
            case ANTERIOR -> "Cobro · venta del " + CORTA.format(m.venta().fecha());
            case PAGO -> "Pago de saldo";
        }, "tipo");
        etiqueta.getStyleClass().add(switch (m.tipo()) {
            case VENTA -> "venta-caja";
            case ANTERIOR -> "anterior";
            case PAGO -> "pago-caja";
        });
        var punto = new Region();
        punto.getStyleClass().add("punto");
        etiqueta.setGraphic(punto);
        return etiqueta;
    }

    private static Label importe(long centavos, boolean cobrado) {
        var l = texto(centavos == 0 ? "—" : dinero(centavos),
                centavos == 0 ? "sin-importe" : cobrado ? "cobrado" : "vendido");
        if (centavos != 0) l.setTooltip(new Tooltip(l.getText()));
        return l;
    }

    static void tabla(TableView<Movimiento> tabla, Consumer<VentaAlCierre> abrir) {
        columna(tabla, "Fecha", 118, "izquierda", m -> texto(FECHA.format(m.fecha()), "fecha-caja"));
        columna(tabla, "Venta", 90, "dato", m -> texto("#" + m.venta().id(), "resaltado"));
        columna(tabla, "Cliente y detalle", 256, "dato", m -> cliente(m.venta()));
        columna(tabla, "Movimiento", 195, "dato", EstiloCaja::tipo);
        columna(tabla, "Vendido", 150, "derecha", m -> importe(m.vendido(), false));
        columna(tabla, "Cobrado", 150, "derecha", m -> importe(m.cobrado(), true));
        columna(tabla, "", 40, "centro", m -> {
            var flecha = trazo("abajo");
            flecha.setRotate(-90);
            flecha.setScaleX(.8);
            return flecha;
        });
        ajustar(tabla, .124, .084, .251, .222, .14, .14, .034);
        tabla.setRowFactory(t -> {
            var fila = new TableRow<Movimiento>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 1 && !fila.isEmpty())
                    abrir.accept(fila.getItem().venta());
            });
            return fila;
        });
        tabla.setOnKeyPressed(e -> {
            Movimiento m = tabla.getSelectionModel().getSelectedItem();
            if (m != null && e.getCode() == KeyCode.ENTER) {
                e.consume();
                abrir.accept(m.venta());
            }
        });
    }

    private static Dialog<ButtonType> dialogo(Node padre, String titulo, VBox contenido, boolean cancelar) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.initOwner(padre.getScene().getWindow());
        dialogo.setTitle(titulo);
        var panel = dialogo.getDialogPane();
        panel.getStylesheets().addAll(css(),
                EstiloCaja.class.getResource("/com/alvear/multigraficaalvear/css/caja.css").toExternalForm());
        panel.getStyleClass().addAll("dialogo-venta", "ventana-caja");
        panel.getButtonTypes().add(ButtonType.OK);
        var aceptar = (Button) panel.lookupButton(ButtonType.OK);
        aceptar.getStyleClass().addAll("accion-venta", "confirmar");
        aceptar.setText(cancelar ? "Aplicar" : "Cerrar");
        if (cancelar) {
            panel.getButtonTypes().add(ButtonType.CANCEL);
            var volver = (Button) panel.lookupButton(ButtonType.CANCEL);
            volver.setText("Cancelar");
            volver.getStyleClass().addAll("accion-venta", "limpiar");
        }
        contenido.getStyleClass().add("ventas");
        panel.setContent(contenido);
        return dialogo;
    }

    private static DatePicker selector(LocalDate fecha, String id) {
        var calendario = new DatePicker(fecha);
        calendario.setId(id);
        calendario.setEditable(false);
        calendario.setConverter(new LocalDateStringConverter(FECHA, null));
        calendario.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate dia, boolean vacia) {
                super.updateItem(dia, vacia);
                setDisable(vacia || dia == null || dia.isAfter(LocalDate.now()));
            }
        });
        calendario.getStyleClass().add("selector-fecha");
        calendario.setPrefWidth(185);
        return calendario;
    }

    static Optional<Rango> periodo(Node padre, LocalDate inicio, LocalDate fin) {
        var desde = selector(inicio, "dpFechaInicio");
        var hasta = selector(fin, "dpFechaFin");
        var indicacion = texto("", "secundario");
        var campos = new HBox(16, new VBox(7, texto("Desde", "negrita"), desde),
                new VBox(7, texto("Hasta", "negrita"), hasta));
        var dialogo = dialogo(padre, "Período de caja",
                new VBox(15, texto("Elegí un período", "subtitulo"), campos, indicacion), true);
        var aplicar = dialogo.getDialogPane().lookupButton(ButtonType.OK);
        Runnable validar = () -> {
            var a = desde.getValue();
            var b = hasta.getValue();
            boolean ok = a != null && b != null && !a.isAfter(b) && !b.isAfter(LocalDate.now());
            aplicar.setDisable(!ok);
            indicacion.setText(ok ? "El cálculo incluye ambas fechas." : "Revisá el orden de las fechas y que no sean futuras.");
        };
        desde.valueProperty().addListener(o -> validar.run());
        hasta.valueProperty().addListener(o -> validar.run());
        validar.run();
        return dialogo.showAndWait().filter(b -> b == ButtonType.OK)
                .map(b -> new Rango(desde.getValue(), hasta.getValue()));
    }

    private static HBox linea(String concepto, long monto) {
        var espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        var fila = new HBox(12, new Label(concepto), espacio, texto(dinero(monto), "negrita"));
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    static void detalle(Node padre, VentaAlCierre venta, LocalDate inicio, LocalDate fin) {
        String titulo = "Venta #" + venta.id();
        var cliente = texto(venta.cliente() + (venta.clienteId() > 0 ? " · #" + venta.clienteId() : ""), "subtitulo");
        cliente.setWrapText(true);
        var detalle = texto(venta.detalle(), "secundario");
        detalle.setWrapText(true);
        var historial = new VBox(10, cliente, detalle, linea("Venta del " + FECHA.format(venta.fecha()), venta.total()),
                new Separator(), texto("Pagos hasta el " + FECHA.format(fin), "negrita"));
        if (venta.abonos().isEmpty()) historial.getChildren().add(texto("Sin pagos al cierre.", "secundario"));
        for (Abono abono : venta.abonos()) {
            String origen = abono.anticipoHistorico() ? "Anticipo sin registro individual" : "Pago #" + abono.id();
            var fila = linea(FECHA.format(abono.fecha()) + " · " + origen, abono.monto());
            if (!abono.fecha().isBefore(inicio)) fila.getStyleClass().add("en-periodo");
            historial.getChildren().add(fila);
        }
        var scroll = new ScrollPane(historial);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(Math.min(298, 145 + 32 * venta.abonos().size()));
        scroll.setPrefViewportWidth(465);
        var saldo = linea("Saldo al " + FECHA.format(fin), venta.saldo());
        saldo.getStyleClass().add("saldo-cierre");
        saldo.setId("saldoCierre");
        var contenido = new VBox(13, texto(titulo, "subtitulo"), scroll, saldo,
                texto("En verde se muestran los pagos del período seleccionado.", "secundario"));
        contenido.setPrefWidth(495);
        dialogo(padre, titulo, contenido, false).showAndWait();
    }
}
