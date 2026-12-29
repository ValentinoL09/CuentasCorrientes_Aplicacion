package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.caja.Cierre.Resumen;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.ventas.CarritoVenta;
import com.alvear.multigraficaalvear.ventas.ServicioVentas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RegistroVentaTest {
    private static final LocalDate DIA = LocalDate.of(2025, 4, 10);
    private Connection db;
    private VentaDAO ventas;
    private final List<DetalleVenta> items = List.of(
            new DetalleVenta(0, 1, 3, 0.10), new DetalleVenta(0, 2, 2, 10.15));

    @BeforeEach void preparar() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        ventas = new VentaDAO(db);
        try (var st = db.createStatement()) {
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Cliente de prueba')");
            st.executeUpdate("INSERT INTO servicios(nombre) VALUES('Corte'),('Impresión')");
        }
    }

    @AfterEach void cerrar() throws SQLException {
        db.close();
    }

    private Venta venta(double total, double pago, LocalDate fecha) {
        return new Venta(1, "Trabajo", total, pago, fecha, "Nota");
    }

    @Test void mantieneElContratoPublicoDelCalculo() {
        assertEquals(0, VentaDAO.calcularTotal(List.of()));
        assertEquals(0.30, VentaDAO.calcularTotal(items.subList(0, 1)));
        assertEquals(20.60, VentaDAO.calcularTotal(items));
    }

    @Test void noRegistraCarritoVacioNiTotalDistintoAunqueSeaPorUnCentavo() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(0, 0, DIA), List.of()));
        assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(20.59, 0, DIA), items));
        assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(20.601, 0, DIA), items));
        comprobarSinEscrituras();
    }

    @Test void proteccionDirectaContraPagosYFechasInvalidos() throws SQLException {
        for (double pago : new double[]{-0.01, 20.61, 0.001, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(20.60, pago, DIA), items));
        }
        assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(20.60, 0, null), items));
        assertThrows(IllegalArgumentException.class,
                () -> ventas.registrar(venta(20.60, 0, LocalDate.now().plusDays(1)), items));
        comprobarSinEscrituras();
    }

    @Test void rechazaArticulosInvalidosYDesbordamientoAntesDeGuardar() throws SQLException {
        for (int cantidad : new int[]{-1, 0}) rechazarArticulo(cantidad, 1);
        for (double precio : new double[]{0, -0.1, 0.001, Double.NaN, Double.POSITIVE_INFINITY, 1e13}) {
            rechazarArticulo(1, precio);
        }
        rechazarArticulo(Integer.MAX_VALUE, 9_000_000_000_000d);
        rechazarArticulo(2, 5_000_000_000_000d);
        comprobarSinEscrituras();
    }

    private void rechazarArticulo(int cantidad, double precio) {
        var detalle = List.of(new DetalleVenta(0, 1, cantidad, precio));
        assertThrows(IllegalArgumentException.class, () -> VentaDAO.calcularTotal(detalle));
        assertThrows(IllegalArgumentException.class, () -> ventas.registrar(venta(1, 0, DIA), detalle));
    }

    @Test void guardaDetallesYPagoParcialConLaMismaFecha() throws SQLException {
        ventas.registrar(venta(20.60, 15.07, DIA), items);
        var v = ventas.obtenerTodas().get(0);
        assertEquals(20.60, v.getMontoTotal());
        assertEquals(15.07, v.getMontoRecibido());
        assertEquals(5.53, v.getSaldoPendiente());
        assertEquals("Nota", v.getDetalle());
        var detalles = new DetalleVentaDAO(db).listarPorVenta(v.getId());
        assertEquals(2, detalles.size());
        for (var esperado : items) {
            var d = detalles.stream().filter(f -> f.getServicioId() == esperado.getServicioId()).findFirst().orElseThrow();
            assertEquals(v.getId(), d.getVentaId());
            assertEquals(esperado.getCantidad(), d.getCantidad());
            assertEquals(esperado.getPrecioUnitario(), d.getPrecioUnitario());
        }
        var pagos = new PagoDAO(db).obtenerPorVenta(v.getId());
        assertEquals(1, pagos.size());
        assertEquals(DIA, pagos.get(0).getFecha());
        assertEquals(15.07, pagos.get(0).getMontoPagado());
        assertEquals(new Resumen(20.60, 5.53, 15.07), new CajaDAO(db).calcular(DIA, DIA));
    }

    @Test void sinEntregaNoCreaMovimientoYEntregaCompletaCreaUno() throws SQLException {
        var pagos = new PagoDAO(db);
        ventas.registrar(venta(20.60, 0, DIA), items);
        var pendiente = ventas.obtenerTodas().get(0);
        assertTrue(pagos.obtenerPorVenta(pendiente.getId()).isEmpty());
        assertEquals(20.60, pendiente.getSaldoPendiente());
        ventas.registrar(venta(20.60, 20.60, DIA), items);
        var saldada = ventas.obtenerTodas().get(0);
        assertEquals(0, saldada.getSaldoPendiente());
        assertEquals(1, pagos.obtenerPorVenta(saldada.getId()).size());
        assertEquals(20.60, pagos.obtenerPorVenta(saldada.getId()).get(0).getMontoPagado());
    }

    @Test void registraLaPreparacionConElDaoReal() throws SQLException {
        var app = new ServicioVentas(ventas::registrar);
        var corte = new Servicio(1, "Corte", "", 90);
        var filas = new ArrayList<DetalleVenta>();
        new CarritoVenta(filas).agregar(corte, "3", "0,10");
        var preparada = app.preparar(1, DIA, "Entrega inicial", "0,20", filas, Map.of(1, corte));
        app.registrar(preparada);
        var guardada = ventas.obtenerTodas().get(0);
        assertEquals(preparada.cobro(), guardada.cobro());
        assertEquals("Entrega inicial", guardada.getDetalle());
        assertEquals(0.10, guardada.getSaldoPendiente());
        var articulos = new DetalleVentaDAO(db).listarPorVenta(guardada.getId());
        assertEquals("Corte", articulos.get(0).getNombreServicio());
        assertEquals(30, articulos.get(0).subtotalCentavos());
        var movimientos = new PagoDAO(db).obtenerPorVenta(guardada.getId());
        assertEquals(1, movimientos.size());
        assertEquals(0.20, movimientos.get(0).getMontoPagado());
        assertEquals(DIA, movimientos.get(0).getFecha());
    }

    @Test void revierteCabeceraYPrimerArticuloSiFallaElSegundo() throws SQLException {
        try (var st = db.createStatement()) {
            st.executeUpdate("""
                    CREATE TRIGGER fallo BEFORE INSERT ON detalle_ventas WHEN NEW.servicio_id=2
                    BEGIN SELECT RAISE(ABORT, 'segundo detalle'); END
                    """);
        }
        var error = assertThrows(SQLException.class, () -> ventas.registrar(venta(20.60, 1, DIA), items));
        assertTrue(error.getMessage().contains("segundo detalle"));
        comprobarSinEscrituras();
    }

    private void comprobarSinEscrituras() throws SQLException {
        assertTrue(db.getAutoCommit());
        try (var st = db.createStatement()) {
            for (String tabla : List.of("ventas", "detalle_ventas", "pagos_cuenta_corriente")) {
                try (var filas = st.executeQuery("SELECT count(*) FROM " + tabla)) {
                    assertTrue(filas.next());
                    assertEquals(0, filas.getInt(1), tabla);
                }
            }
        }
    }
}
