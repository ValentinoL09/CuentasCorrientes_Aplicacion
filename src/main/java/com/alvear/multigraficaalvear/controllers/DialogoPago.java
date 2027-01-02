package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.util.OptionalDouble;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloCuentas.FECHA;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;

final class DialogoPago {
    private DialogoPago() {}

    static String motivo(IllegalArgumentException e) {
        return e instanceof NumberFormatException
                ? "Ingresá el monto con coma decimal, por ejemplo 1.250,50." : e.getMessage();
    }

    /** En una corrección solo se cambia el importe. La fecha se conserva. */
    static OptionalDouble revisar(Window ventana, CuentaCliente cuenta, Venta venta, Pago pago) {
        boolean editar = pago.getId() > 0;
        double anterior = editar ? pago.getMontoPagado() : 0;
        var dialogo = new Dialog<ButtonType>();
        dialogo.initOwner(ventana);
        dialogo.setTitle(editar ? "Modificar pago" : "Confirmar pago");
        var panel = dialogo.getDialogPane();
        panel.getStylesheets().addAll(EstiloVentas.css(),
                DialogoPago.class.getResource("/com/alvear/multigraficaalvear/css/cuentas.css").toExternalForm());
        panel.getStyleClass().addAll("dialogo-venta", "revision-pago");
        var aceptar = new ButtonType(editar ? "Guardar cambio" : "Confirmar pago", ButtonBar.ButtonData.OK_DONE);
        panel.getButtonTypes().addAll(aceptar, ButtonType.CANCEL);
        var guardar = (Button) panel.lookupButton(aceptar);
        guardar.getStyleClass().addAll("accion-venta", "confirmar");
        var cancelar = (Button) panel.lookupButton(ButtonType.CANCEL);
        cancelar.getStyleClass().addAll("accion-venta", "limpiar");
        cancelar.setText("Cancelar");

        var cliente = texto(cuenta.nombre() + "   ·   Venta #" + venta.getId(), "subtitulo");
        cliente.setWrapText(true);
        var fecha = texto((editar ? "Pago #" + pago.getId() + "   ·   " : "Fecha de pago   ·   ")
                + FECHA.format(pago.getFecha()), "pie");
        var titulo = new VBox(5, cliente, fecha);
        titulo.getStyleClass().add("identidad");
        var monto = new TextField(Importes.formato(pago.getMontoPagado()));
        monto.setId("txtNuevoMonto");
        monto.getStyleClass().add("entrada");
        var resultado = texto("", "resultado-pago");
        resultado.setId("resultadoPago");
        resultado.setWrapText(true);
        resultado.setMinHeight(84);
        resultado.setMaxWidth(Double.MAX_VALUE);
        var contenido = new VBox(13, titulo);
        contenido.setPrefWidth(440);
        if (editar) {
            var anteriorTxt = texto("Importe original     " + dinero(Importes.centavos(anterior)), "negrita");
            var etiqueta = new Label("Nuevo monto del pago ($)");
            etiqueta.setLabelFor(monto);
            contenido.getChildren().addAll(anteriorTxt, new VBox(5, etiqueta, monto));
            FormatoUtil.aplicarFormatoImporte(monto);
        } else {
            contenido.getChildren().add(texto("Pago a registrar     " + dinero(Importes.centavos(pago.getMontoPagado())), "subtitulo"));
        }
        Runnable calcular = () -> {
            guardar.setDisable(true);
            try {
                double valor = FormatoUtil.obtenerValor(monto);
                var datos = cuenta.proyectar(venta, anterior, valor);
                resultado.setText("Pagado en esta venta     " + dinero(datos.recibido())
                        + "\nSaldo de la venta     " + dinero(datos.saldoVenta())
                        + "\nDeuda del cliente     " + dinero(datos.deudaCliente()));
                resultado.getStyleClass().remove("motivo");
                guardar.setDisable(editar && Importes.centavos(anterior) == Importes.centavos(valor));
            } catch (IllegalArgumentException e) {
                resultado.setText(motivo(e));
                if (!resultado.getStyleClass().contains("motivo")) resultado.getStyleClass().add("motivo");
            }
        };
        calcular.run();
        if (editar) {
            monto.textProperty().addListener((o, a, b) -> calcular.run());
            dialogo.setOnShown(e -> Platform.runLater(() -> { monto.requestFocus(); monto.selectAll(); }));
        }
        contenido.getChildren().add(resultado);
        panel.setContent(contenido);
        if (dialogo.showAndWait().orElse(ButtonType.CANCEL) != aceptar) return OptionalDouble.empty();
        return OptionalDouble.of(FormatoUtil.obtenerValor(monto));
    }
}
