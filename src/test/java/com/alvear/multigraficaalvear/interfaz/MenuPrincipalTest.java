package com.alvear.multigraficaalvear.interfaz;

import com.alvear.multigraficaalvear.FabricaControladores;
import com.alvear.multigraficaalvear.MainApp;
import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.controllers.MainDashboardController;
import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EntornoFX.class)
class MenuPrincipalTest {
    @TempDir Path carpeta;

    private DatabaseConnection base() throws SQLException {
        return DatabaseConnection.abrir(carpeta.resolve("prueba.db"), true);
    }

    private static void cargarEjemplo(DatabaseConnection base) throws SQLException {
        try (var st = base.obtener().createStatement()) {
            st.executeUpdate("""
                    INSERT INTO clientes(id,nombre_empresa) VALUES
                    (12,'Taller Sur'),(27,'Taller Sur'),(30,'Gráfica Norte')
                    """);
            st.executeUpdate("""
                    INSERT INTO ventas(id,cliente_id,detalle,fecha,monto_total,monto_recibido) VALUES
                    (1,12,'Vidriera','2025-04-01',100000.50,60000),
                    (2,27,'Cartel','2025-04-02',50000,0),
                    (3,30,'Tarjetas','2025-04-03',25000,25000)
                    """);
            st.executeUpdate("""
                    INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES
                    (1,60000,'2025-04-01'),(3,25000,'2025-04-03')
                    """);
        }
    }

    @Test void baseVaciaDistingueCeroDeUnErrorDeLectura() throws Exception {
        try (var base = base()) {
            var menu = new Menu(base);
            assertTrue(menu.visible("resumen"));
            assertFalse(menu.visible("avisoResumen"));
            assertEquals("$ 0", menu.texto("lblPendiente"));
            assertTrue(menu.texto("lblCantidad").contains("0 clientes"));
            assertTrue(menu.filas("listaDeudas").isEmpty());
            assertTrue(menu.mensajeVacio("listaDeudas").contains("saldos pendientes"));
            assertTrue(menu.mensajeVacio("listaVentas").contains("ventas registradas"));
            assertTrue(menu.filas("listaVentas").isEmpty());
        }
    }
    @Test void distingueClientesHomonimosYConservaLosCentavos() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var menu = new Menu(base);
            assertEquals("$ 90.000,50", menu.texto("lblPendiente"));
            assertTrue(menu.texto("lblCantidad").contains("2 clientes"));
            assertTrue(menu.texto("lblCantidad").contains("2 ventas pendientes"));
            var deudas = menu.filas("listaDeudas");
            assertEquals(2, deudas.size());
            assertTrue(deudas.get(0).getAccessibleText().contains("Taller Sur · #27"));
            assertEquals("$ 50.000", ((Label) deudas.get(0).getGraphic().lookup(".importe")).getText());
            assertTrue(deudas.get(1).getAccessibleText().contains("Taller Sur · #12"));
            assertEquals("$ 40.000,50", ((Label) deudas.get(1).getGraphic().lookup(".importe")).getText());
        }
    }

    @Test void ultimasVentasIncluyeSaldadasYRespetaElOrden() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var filas = new Menu(base).filas("listaVentas");
            assertEquals(3, filas.size());
            assertTrue(filas.get(0).getAccessibleText().contains("Saldada"));
            assertTrue(filas.get(1).getAccessibleText().contains("Sin pagos"));
            assertTrue(filas.get(2).getAccessibleText().contains("Pago parcial"));
            assertTrue(filas.get(2).getAccessibleText().contains("$ 100.000,50"));
        }
    }

    @Test void actualizarReflejaUnPagoSinDuplicarFilas() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var menu = new Menu(base);
            var venta = new VentaDAO(base).obtenerTodas().stream().filter(v -> v.getId() == 2).findFirst().orElseThrow();
            new PagoDAO(base).registrar(venta, new Pago(2, 50000, venta.getFecha()));
            menu.pulsar("btnActualizarInicio");
            menu.pulsar("btnActualizarInicio");
            assertEquals("$ 40.000,50", menu.texto("lblPendiente"));
            assertTrue(menu.texto("lblCantidad").contains("1 cliente"));
            assertTrue(menu.texto("lblCantidad").contains("1 venta pendiente"));
            assertEquals(1, menu.filas("listaDeudas").size());
            assertEquals(3, menu.filas("listaVentas").size());
            assertTrue(menu.filas("listaVentas").get(1).getAccessibleText().contains("Saldada"));
        }
    }

    @Test void unaConsultaFallidaOcultaElResumenYSePuedeRecuperar() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var sinAcceso = new AtomicBoolean();
            var menu = new Menu(() -> {
                if (sinAcceso.get()) throw new SQLException("Fallo de lectura simulado por MenuPrincipalTest");
                return base.obtener();
            });
            assertEquals("$ 90.000,50", menu.texto("lblPendiente"));
            sinAcceso.set(true);
            menu.pulsar("btnActualizarInicio");
            assertFalse(menu.visible("resumen"));
            assertTrue(menu.visible("avisoResumen"));
            assertFalse(menu.texto("avisoResumen").isBlank());
            assertTrue(menu.filas("listaVentas").isEmpty());
            assertTrue(menu.filas("listaDeudas").isEmpty());
            sinAcceso.set(false);
            base.obtener().close();
            menu.pulsar("btnActualizarInicio");
            assertTrue(menu.visible("resumen"));
            assertFalse(menu.visible("avisoResumen"));
            assertEquals("$ 90.000,50", menu.texto("lblPendiente"));
            assertEquals(2, menu.filas("listaDeudas").size());
        }
    }

    @Test void laSegundaDeudaAbreLaCuentaCorrectaAunqueElNombreSeRepita() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var menu = new Menu(base);
            menu.filas("listaDeudas").get(1).fire();
            var lista = (ListView<?>) menu.buscar("listaClientes");
            var cuenta = assertInstanceOf(CuentaCliente.class, lista.getSelectionModel().getSelectedItem());
            assertEquals(12, cuenta.id());
            assertEquals("$ 40.000,50", ((Label) menu.buscar("deudaCliente")).getText());
            menu.volver();
        }
    }

    @Test void pulsarUnaVentaAnteriorSeleccionaEsaVentaEnElHistorial() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var menu = new Menu(base);
            menu.filas("listaVentas").get(2).fire();
            var tabla = (TableView<?>) menu.buscar("tblHistorial");
            var venta = assertInstanceOf(Venta.class, tabla.getSelectionModel().getSelectedItem());
            assertEquals(1, venta.getId());
            assertEquals("Vidriera", ((TextArea) menu.buscar("histNota")).getText());
            assertEquals("$ 40.000,50", ((Label) menu.buscar("histSaldo")).getText());
            menu.volver();
        }
    }

    @Test void volverAVentasConservaElBorradorSinRegistrarLaVenta() throws Exception {
        try (var base = base()) {
            var menu = new Menu(base);
            menu.pulsar("btnVentas");
            ((TextField) menu.buscar("txtDetalle")).setText("Cartel en preparación");
            menu.volver();
            menu.pulsar("btnServicios");
            menu.buscar("listaServicios");
            menu.volver();
            base.obtener().close();
            menu.pulsar("btnVentas");
            assertEquals("Cartel en preparación", ((TextField) menu.buscar("txtDetalle")).getText());
            menu.volver();
            assertTrue(new VentaDAO(base).obtenerTodas().isEmpty());
        }
    }

    @Test void botonesPrincipalesAbrenSuSeccionYPermitenVolver() throws Exception {
        try (var base = base()) {
            cargarEjemplo(base);
            var menu = new Menu(base);
            menu.pulsar("btnClientes");
            assertEquals(3, ((ListView<?>) menu.buscar("listaClientes")).getItems().size());
            menu.volver();
            menu.pulsar("btnCuentas");
            assertEquals("$ 90.000,50", ((Label) menu.buscar("totalGeneral")).getText());
            menu.volver();
            menu.pulsar("btnCaja");
            menu.buscar("movimientos");
            menu.volver();
            menu.pulsar("btnHistorial");
            assertEquals(3, ((TableView<?>) menu.buscar("tblHistorial")).getItems().size());
            menu.volver();
            assertTrue(menu.controlador.confirmarSalida());
        }
    }

    @Test void alVolverSeConsultaElSaldoActualSinModificarLaPantallaAbierta() throws Exception {
        try (var base = base()) {
            var menu = new Menu(base);
            menu.pulsar("btnClientes");
            cargarEjemplo(base);
            menu.controlador.actualizarSiVisible();
            assertEquals("$ 0", menu.texto("lblPendiente"));
            menu.volver();
            assertEquals("$ 90.000,50", menu.texto("lblPendiente"));
        }
    }

    /** Usa la vista y la fábrica reales, sin lanzar MainApp, el actualizador ni los respaldos. */
    private static final class Menu {
        private final FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("views/MainDashboardView.fxml"));
        private final BorderPane marco;
        private final MainDashboardController controlador;

        Menu(FuenteConexion fuente) throws Exception {
            loader.setControllerFactory(new FabricaControladores(fuente));
            marco = loader.load();
            controlador = loader.getController();
            new Scene(marco, 1280, 720);
        }

        private Node nodo(String id) {
            return assertInstanceOf(Node.class, loader.getNamespace().get(id), id);
        }

        String texto(String id) { return ((Label) nodo(id)).getText(); }
        boolean visible(String id) { return nodo(id).isVisible(); }

        void pulsar(String id) {
            var boton = (Button) nodo(id);
            assertTrue(boton.isVisible() && !boton.isDisabled(), id);
            boton.fire();
        }

        String mensajeVacio(String id) {
            var hijos = ((VBox) nodo(id)).getChildren();
            assertEquals(1, hijos.size());
            return assertInstanceOf(Label.class, hijos.get(0)).getText();
        }

        List<Button> filas(String id) {
            return ((VBox) nodo(id)).getChildren().stream()
                    .filter(Button.class::isInstance).map(Button.class::cast).toList();
        }

        void volver() {
            assertFalse(visible("btnActualizaciones"));
            pulsar("btnInicio");
            assertSame(nodo("inicio"), marco.getCenter());
            assertFalse(visible("btnInicio"));
            assertTrue(visible("btnActualizaciones"));
            assertTrue(visible("resumen"));
        }

        Node buscar(String id) {
            marco.applyCss();
            marco.layout();
            var control = marco.getCenter().lookup("#" + id);
            assertNotNull(control, "Falta el control " + id);
            return control;
        }
    }
}
