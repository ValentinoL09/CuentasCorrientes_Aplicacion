package com.alvear.multigraficaalvear.interfaz;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.interfaz.DialogosFX.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EntornoFX.class)
class FlujoCobrosTest {
    @TempDir Path carpeta;

    @Test void laCorreccionDeUnAbonoActualizaLasTresPantallasYElMenu() throws Exception {
        try (var caso = iniciar()) {
            var menu = caso.menu;
            caso.armarVenta("25.000,50");
            menu.importe("lblTotal", "$ 100.000,50");
            menu.importe("lblSaldo", "$ 75.000");
            caso.confirmarVenta();
            assertEquals("$ 75.000", menu.texto("lblPendiente"));

            menu.pulsar("btnCuentas");
            menu.escribir("txtMontoPagar", "30000");
            menu.importe("saldoNuevo", "$ 45.000");
            responder(() -> menu.accion("btnRegistrarPago"), aceptar("Confirmar pago"));
            menu.importe("saldoVenta", "$ 45.000");
            assertEquals(2, caso.pagos(1).size());
            var original = caso.pagos(1).get(1);
            responder(() -> caso.modificar(original), panel -> {
                assertTrue(List.of("30.000", "30000").contains(nuevoMonto(panel).getText()));
                nuevoMonto(panel).setText("20.000");
                assertTrue(((Label) panel.lookup("#resultadoPago")).getText().contains("$ 55.000"));
                aceptar("Modificar pago").accept(panel);
            });
            menu.importe("saldoVenta", "$ 55.000");
            menu.importe("totalGeneral", "$ 55.000");
            var pagos = caso.pagos(1);
            assertEquals(2, pagos.size());
            assertEquals(25000.50, pagos.get(0).getMontoPagado());
            assertEquals(20000, pagos.get(1).getMontoPagado());
            assertEquals(original.getId(), pagos.get(1).getId());
            assertEquals(original.getFecha(), pagos.get(1).getFecha());
            menu.volver();
            assertEquals("$ 55.000", menu.texto("lblPendiente"));

            menu.pulsar("btnHistorial");
            caso.seleccionarVenta("tblHistorial", 1);
            menu.importe("histRecibido", "$ 45.000,50");
            menu.importe("histSaldo", "$ 55.000");
            menu.volver();
            caso.abrirCaja();
            caso.totales("$ 100.000,50", "$ 45.000,50", "$ 55.000");
        }
    }

    @Test void cancelarLaVentaMantieneElCarritoYNoEscribeNiUnAnticipo() throws Exception {
        try (var caso = iniciar()) {
            var menu = caso.menu;
            caso.armarVenta("35000");
            responder(() -> menu.accion("btnFinalizar"), DialogosFX::cancelar);
            menu.importe("lblSaldo", "$ 65.000,50");
            assertEquals(1, ((TableView<?>) menu.buscar("tblCarrito")).getItems().size());
            assertTrue(new VentaDAO(caso.base).obtenerTodas().isEmpty());
            assertTrue(caso.pagos(1).isEmpty());
            caso.confirmarVenta();
            assertEquals(1, new VentaDAO(caso.base).obtenerTodas().size());
            assertEquals(1, caso.pagos(1).size());
        }
    }

    @Test void montoDeVentaInvalidoBloqueaElGuardadoYUsarTotalLoCorrige() throws Exception {
        try (var caso = iniciar()) {
            var menu = caso.menu;
            caso.armarVenta("100000,51");
            for (String monto : List.of("100000,51", "1,001", "-1", "texto")) {
                menu.escribir("txtMontoRecibido", monto);
                assertTrue(menu.buscar("btnFinalizar").isDisabled(), monto);
                assertTrue(menu.buscar("lblAviso").isVisible(), monto);
            }
            menu.accion("btnUsarTotal");
            menu.importe("lblSaldo", "$ 0");
            caso.confirmarVenta();
            assertEquals("$ 0", menu.texto("lblPendiente"));
            assertEquals(100000.50, caso.pagos(1).get(0).getMontoPagado());
            caso.abrirCaja();
            caso.totales("$ 100.000,50", "$ 100.000,50", "$ 0");
        }
    }

    @Test void ventaSinEntregaQuedaPendienteYNoGeneraPagoDeCero() throws Exception {
        try (var caso = iniciar()) {
            caso.armarVenta("");
            caso.confirmarVenta();
            assertTrue(caso.pagos(1).isEmpty());
            assertEquals("$ 100.000,50", caso.menu.texto("lblPendiente"));
            caso.abrirCaja();
            caso.totales("$ 100.000,50", "$ 0", "$ 100.000,50");
            caso.menu.accion("cobros");
            assertTrue(((TableView<?>) caso.menu.buscar("movimientos")).getItems().isEmpty());
        }
    }

    @Test void historialCombinaElEstadoConElDetalleSinTildes() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 0, "Impresión", caso.hoy);
            caso.venta(150, 50, "Impresión", caso.hoy);
            caso.venta(80, 80, "Diseño", caso.hoy);
            var menu = caso.menu;
            menu.pulsar("btnHistorial");
            menu.escribir("txtBuscar", "impresion");
            var tabla = (TableView<?>) menu.buscar("tblHistorial");
            assertEquals(2, tabla.getItems().size());
            menu.accion("filtroParcial");
            assertEquals(1, tabla.getItems().size());
            assertEquals(2, ((Venta) tabla.getItems().get(0)).getId());
            menu.importe("histSaldo", "$ 100");
            menu.accion("filtroSaldadas");
            assertTrue(tabla.getItems().isEmpty());
            assertTrue(((TableView<?>) menu.buscar("tblDetalleHistorial")).getItems().isEmpty());
            menu.accion("limpiarHistorial");
            assertEquals(3, tabla.getItems().size());
        }
    }

    @Test void sobrepagoYFechaInvalidaNoPermitenRegistrarElAbono() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 70, "Muestra", caso.hoy);
            var menu = caso.menu;
            menu.pulsar("btnCuentas");
            for (String monto : List.of("30,01", "0", "-1", "3,456")) {
                menu.escribir("txtMontoPagar", monto);
                assertTrue(menu.buscar("btnRegistrarPago").isDisabled(), monto);
                assertTrue(menu.buscar("errorPago").isVisible(), monto);
            }
            menu.accion("btnUsarSaldo");
            menu.importe("saldoNuevo", "$ 0");
            var fecha = (DatePicker) menu.buscar("dpFechaPago");
            for (var dia : List.of(caso.hoy.minusDays(1), caso.hoy.plusDays(1))) {
                fecha.setValue(dia);
                assertTrue(menu.buscar("btnRegistrarPago").isDisabled());
            }
            fecha.setValue(caso.hoy);
            assertFalse(menu.buscar("btnRegistrarPago").isDisabled());
            assertEquals(1, caso.pagos(1).size());
            menu.importe("totalGeneral", "$ 30");
        }
    }

    @Test void cancelarElAbonoNoLoCobraYConservaSuBorrador() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 0, "Muestra", caso.hoy);
            var menu = caso.menu;
            menu.pulsar("btnCuentas");
            menu.escribir("txtMontoPagar", "40");
            responder(() -> menu.accion("btnRegistrarPago"), DialogosFX::cancelar);
            assertTrue(caso.pagos(1).isEmpty());
            menu.importe("saldoVenta", "$ 100");
            menu.importe("saldoNuevo", "$ 60");
            assertTrue(menu.buscar("btnBorradores").isVisible());
            responder(() -> menu.accion("btnRegistrarPago"), aceptar("Confirmar pago"));
            assertEquals(1, caso.pagos(1).size());
            assertFalse(menu.buscar("btnBorradores").isVisible());
            menu.importe("totalGeneral", "$ 60");
        }
    }

    @Test void corregirNoPermiteSuperarElTotalNiGuardarElMismoMonto() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 40, "Seña", caso.hoy);
            var anterior = caso.pagos(1).get(0);
            caso.menu.pulsar("btnCuentas");
            responder(() -> caso.modificar(anterior), panel -> {
                var guardar = boton(panel, ButtonBar.ButtonData.OK_DONE);
                assertTrue(guardar.isDisabled());
                for (String monto : List.of("100,01", "0", "-10", "3,001")) {
                    nuevoMonto(panel).setText(monto);
                    assertTrue(guardar.isDisabled(), monto);
                }
                nuevoMonto(panel).setText("50");
                assertFalse(guardar.isDisabled());
                cancelar(panel);
            });
            assertEquals(40, caso.pagos(1).get(0).getMontoPagado());
            caso.menu.importe("totalGeneral", "$ 60");
        }
    }

    @Test void saldarAlCorregirSoloDescartaElBorradorDeEsaVenta() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 40, "Lona", caso.hoy);
            caso.venta(200, 0, "Vinilo", caso.hoy);
            var menu = caso.menu;
            menu.pulsar("btnCuentas");
            caso.seleccionarVenta("tblVentas", 2);
            menu.escribir("txtMontoPagar", "75");
            caso.seleccionarVenta("tblVentas", 1);
            menu.escribir("txtMontoPagar", "20");
            assertEquals("2 borradores", ((Button) menu.buscar("btnBorradores")).getText());
            var pago = caso.pagos(1).get(0);
            responder(() -> caso.modificar(pago), panel -> {
                nuevoMonto(panel).setText("100");
                aceptar("Modificar pago").accept(panel);
            });
            assertEquals("1 borrador", ((Button) menu.buscar("btnBorradores")).getText());
            menu.importe("totalGeneral", "$ 200");
            caso.seleccionarVenta("tblVentas", 2);
            assertEquals("75", ((TextField) menu.buscar("txtMontoPagar")).getText());
            menu.importe("saldoNuevo", "$ 125");
            assertTrue(caso.pagos(2).isEmpty());
        }
    }

    @Test void corregirUnPagoTotalReabreLaCuentaYConservaElDiaDelCobro() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 100, "Muestra", caso.hoy.minusDays(1));
            var menu = caso.menu;
            var pago = caso.pagos(1).get(0);
            menu.pulsar("btnCuentas");
            menu.accion("btnTodos");
            ((ListView<?>) menu.buscar("listaClientes")).getSelectionModel().selectFirst();
            responder(() -> caso.modificar(pago), panel -> {
                nuevoMonto(panel).setText("60");
                aceptar("Modificar pago").accept(panel);
            });
            menu.importe("saldoVenta", "$ 40");
            assertFalse(menu.buscar("panelPago").isDisabled());
            assertEquals(pago.getFecha(), caso.pagos(1).get(0).getFecha());
            menu.volver();
            assertEquals("$ 40", menu.texto("lblPendiente"));
            caso.abrirCaja();
            caso.totales("$ 0", "$ 0", "$ 0");
            menu.accion("ayer");
            caso.totales("$ 100", "$ 60", "$ 40");
            menu.accion("hoy");
        }
    }

    @Test void elCobroDeUnaVentaAnteriorEntraHoySinCambiarElCierreDeAyer() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100000, 60000, "Vidriera", caso.hoy.minusDays(1));
            var menu = caso.menu;
            menu.pulsar("btnCuentas");
            menu.escribir("txtMontoPagar", "20000");
            responder(() -> menu.accion("btnRegistrarPago"), aceptar("Confirmar pago"));
            menu.volver();
            assertEquals("$ 20.000", menu.texto("lblPendiente"));
            caso.abrirCaja();
            caso.totales("$ 0", "$ 20.000", "$ 0");
            menu.accion("anteriores");
            menu.importe("subtotal", "$ 20.000");
            menu.accion("ayer");
            caso.totales("$ 100.000", "$ 60.000", "$ 40.000");
            menu.accion("hoy");
            caso.totales("$ 0", "$ 20.000", "$ 0");
        }
    }

    @Test void filtrarCajaCambiaLasFilasYElSubtotalSinAlterarElCierre() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 60, "Cartel", caso.hoy);
            caso.venta(150, 35, "Vinilo", caso.hoy);
            var menu = caso.menu;
            caso.abrirCaja();
            var tabla = (TableView<?>) menu.buscar("movimientos");
            menu.escribir("buscar", "1");
            assertEquals(1, tabla.getItems().size());
            menu.importe("subtotal", "$ 60");
            menu.escribir("buscar", "vinilo");
            menu.importe("subtotal", "$ 35");
            menu.escribir("buscar", "#15");
            assertTrue(tabla.getItems().isEmpty());
            menu.importe("subtotal", "$ 0");
            caso.totales("$ 250", "$ 95", "$ 155");
            menu.accion("limpiar");
            assertEquals(2, tabla.getItems().size());
            menu.importe("subtotal", "$ 95");
        }
    }

    @Test void siFallaElAnticipoSeRevierteLaVentaYElOperadorPuedeRevisarElCarrito() throws Exception {
        try (var caso = iniciar()) {
            caso.armarVenta("30000");
            try (var st = caso.base.obtener().createStatement()) {
                st.execute("""
                        CREATE TEMP TRIGGER impedir_anticipo BEFORE INSERT ON pagos_cuenta_corriente
                        BEGIN SELECT RAISE(ABORT, 'Fallo simulado de anticipo'); END
                        """);
                responder(() -> caso.menu.accion("btnFinalizar"), aceptar("Revisar venta"), panel -> {
                    assertTrue(panel.getContent().lookupAll(".label").stream()
                            .anyMatch(n -> n instanceof Label l && l.getText().contains("historial")));
                    aceptar("Revisá los datos").accept(panel);
                });
                try (var rs = st.executeQuery("""
                        SELECT (SELECT count(*) FROM ventas) + (SELECT count(*) FROM detalle_ventas)
                             + (SELECT count(*) FROM pagos_cuenta_corriente)
                        """)) {
                    assertTrue(rs.next());
                    assertEquals(0, rs.getInt(1));
                }
                st.execute("DROP TRIGGER impedir_anticipo");
            }
            caso.menu.importe("lblSaldo", "$ 70.000,50");
            caso.confirmarVenta();
            assertEquals(1, new VentaDAO(caso.base).obtenerTodas().size());
            assertEquals(1, caso.pagos(1).size());
        }
    }

    @Test void siFallaLaAuditoriaSeConservanElPagoElSaldoYLaCajaOriginales() throws Exception {
        try (var caso = iniciar()) {
            caso.venta(100, 40, "Seña", caso.hoy);
            var menu = caso.menu;
            menu.pulsar("btnCuentas");
            try (var st = caso.base.obtener().createStatement()) {
                st.execute("""
                        CREATE TEMP TRIGGER impedir_auditoria BEFORE INSERT ON auditoria
                        BEGIN SELECT RAISE(ABORT, 'Fallo simulado de auditoría'); END
                        """);
            }
            var pago = caso.pagos(1).get(0);
            responder(() -> caso.modificar(pago), panel -> {
                nuevoMonto(panel).setText("80");
                aceptar("Modificar pago").accept(panel);
            });
            assertTrue(menu.buscar("aviso").isVisible());
            assertTrue(((Label) menu.buscar("lblAviso")).getText().contains("historial"));
            menu.importe("saldoVenta", "$ 60");
            assertEquals(1, caso.pagos(1).size());
            assertEquals(40, caso.pagos(1).get(0).getMontoPagado());
            menu.volver();
            assertEquals("$ 60", menu.texto("lblPendiente"));
            caso.abrirCaja();
            caso.totales("$ 100", "$ 40", "$ 60");
        }
    }

    private Caso iniciar() throws Exception {
        var base = DatabaseConnection.abrir(carpeta.resolve("cobros.db"), true);
        try {
            try (var st = base.obtener().createStatement()) {
                st.executeUpdate("INSERT INTO clientes(id,nombre_empresa) VALUES (12,'Taller Sur')");
                st.executeUpdate("""
                        INSERT INTO servicios(id,nombre,categoria,precio_sugerido)
                        VALUES (8,'Impresión','Vinilos',100000.50)
                        """);
            }
            return new Caso(base);
        } catch (Exception | Error e) {
            base.close();
            throw e;
        }
    }

    private static final class Caso implements AutoCloseable {
        final LocalDate hoy = LocalDate.now();
        final DatabaseConnection base;
        final Menu menu;
        final Stage ventana;

        Caso(DatabaseConnection base) throws Exception {
            this.base = base;
            menu = new Menu(base);
            ventana = menu.mostrar();
        }

        @Override public void close() throws SQLException {
            try {
                ventana.hide();
            } finally {
                base.close();
            }
        }

        void venta(double total, double recibido, String detalle, LocalDate fecha) throws SQLException {
            var venta = new Venta(12, "Impresión", total, recibido, fecha, detalle);
            new VentaDAO(base).registrar(venta, List.of(new DetalleVenta(0, 8, 1, total)));
        }

        void armarVenta(String recibido) {
            menu.pulsar("btnVentas");
            ((ComboBox<?>) menu.buscar("cmbCliente")).getSelectionModel().selectFirst();
            ((ComboBox<?>) menu.buscar("cmbServicios")).getSelectionModel().selectFirst();
            menu.accion("btnAgregar");
            menu.escribir("txtDetalle", "Ploteo de vidriera");
            menu.escribir("txtMontoRecibido", recibido);
        }

        void confirmarVenta() {
            responder(() -> menu.accion("btnFinalizar"), aceptar("Revisar venta"), aceptar("Venta registrada"));
            assertTrue(((TableView<?>) menu.buscar("tblCarrito")).getItems().isEmpty());
            menu.volver();
        }

        void seleccionarVenta(String tabla, int id) {
            var filas = (TableView<?>) menu.buscar(tabla);
            for (int i = 0; i < filas.getItems().size(); i++) {
                if (((Venta) filas.getItems().get(i)).getId() == id) {
                    filas.getSelectionModel().select(i);
                    return;
                }
            }
            fail("No se encontró la venta #" + id);
        }

        List<Pago> pagos(int id) throws SQLException {
            return new PagoDAO(base).obtenerPorVenta(id);
        }

        void modificar(Pago pago) {
            var lista = menu.buscar("listaPagos");
            var accion = lista.lookupAll(".modificar").stream()
                    .filter(n -> ("Modificar pago #" + pago.getId()).equals(n.getAccessibleText()))
                    .findFirst().orElseThrow(() -> new AssertionError("No se encontró el pago #" + pago.getId()));
            ((Button) accion).fire();
        }

        void abrirCaja() {
            menu.pulsar("btnCaja");
            menu.accion("hoy");
        }

        void totales(String vendido, String cobrado, String pendiente) {
            menu.importe("lblVentasTotales", vendido);
            menu.importe("lblTotalCobrado", cobrado);
            menu.importe("lblTotalACobrar", pendiente);
        }
    }
}
