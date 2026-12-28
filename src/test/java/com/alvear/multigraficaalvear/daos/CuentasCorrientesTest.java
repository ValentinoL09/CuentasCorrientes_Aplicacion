package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.pagos.GestorBorradores;
import com.alvear.multigraficaalvear.pagos.ServicioPagos;
import com.alvear.multigraficaalvear.utils.Importes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

class CuentasCorrientesTest {
    private final LocalDate inicio = LocalDate.of(2025, 1, 2);
    private final LocalDate siguiente = inicio.plusDays(1);
    private Connection db;
    private VentaDAO ventas;
    private PagoDAO pagos;
    private CajaDAO caja;

    @BeforeEach
    void preparar() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        ventas = new VentaDAO(db);
        pagos = new PagoDAO(db);
        caja = new CajaDAO(db);
        ejecutar("INSERT INTO clientes (nombre_empresa, encargado, telefono_alternativo) VALUES ('Prueba', 'A', '123')");
        ejecutar("INSERT INTO servicios (nombre) VALUES ('Prueba')");
    }

    @AfterEach
    void cerrar() throws SQLException {
        db.close();
    }

    private void ejecutar(String sql) throws SQLException {
        try (var stmt = db.createStatement()) {
            stmt.execute(sql);
        }
    }

    private String consultar(String sql) throws SQLException {
        try (var stmt = db.createStatement(); var rs = stmt.executeQuery(sql)) {
            assertTrue(rs.next());
            return rs.getString(1);
        }
    }

    private Venta vender(double total, double anticipo) throws SQLException {
        ventas.registrar(new Venta(1, "Trabajo", total, anticipo, inicio, ""),
                List.of(new DetalleVenta(0, 1, 1, total)));
        return ultima();
    }

    private Venta ultima() throws SQLException {
        return ventas.obtenerTodas().get(0);
    }

    private Pago pago(int indice) throws SQLException {
        return pagos.obtenerPorVenta(ultima().getId()).get(indice);
    }

    @Test
    void corregirPagoTotalReabreLaVentaSinModificarLaFecha() throws SQLException {
        Venta v = vender(100000, 0);
        pagos.registrar(v, new Pago(v.getId(), 100000, siguiente));
        assertEquals(0, ultima().getSaldoPendiente());
        Pago original = pago(0);
        pagos.corregirMonto(ultima(), original, 60000);
        assertEquals(40000, ultima().getSaldoPendiente());
        assertEquals(60000, ultima().getMontoRecibido());
        assertEquals(original.getId(), pago(0).getId());
        assertEquals(siguiente, pago(0).getFecha());
        assertEquals(1, pagos.obtenerPorVenta(v.getId()).size());
        assertEquals(new CajaDAO.Resumen(100000, 100000, 0), caja.calcular(inicio, inicio));
        assertEquals(new CajaDAO.Resumen(0, 0, 60000), caja.calcular(siguiente, siguiente));
        assertEquals(new CajaDAO.Resumen(100000, 40000, 60000), caja.calcular(inicio, siguiente));
        String registro = consultar("SELECT datos_anteriores FROM auditoria WHERE registro_id = " + original.getId());
        assertTrue(registro.contains("100000.00"));
        assertTrue(registro.contains("60000.00"));
    }

    @Test
    void corregirEntregaInicialPagadaEnSuTotalidad() throws SQLException {
        Venta v = vender(100000, 100000);
        pagos.corregirMonto(v, pago(0), 25000);
        assertEquals(75000, ultima().getSaldoPendiente());
        assertEquals(new CajaDAO.Resumen(100000, 75000, 25000), caja.calcular(inicio, inicio));
    }

    @Test
    void editarUnaCuotaRespetaLasDemasYPermiteSaldar() throws SQLException {
        Venta v = vender(100000, 30000);
        pagos.registrar(v, new Pago(v.getId(), 20000, siguiente));
        pagos.registrar(ultima(), new Pago(v.getId(), 20000, siguiente));
        pagos.corregirMonto(ultima(), pago(1), 50000);
        assertEquals(0, ultima().getSaldoPendiente());
        assertEquals(30000, pago(0).getMontoPagado());
        assertEquals(50000, pago(1).getMontoPagado());
        assertEquals(20000, pago(2).getMontoPagado());
        assertEquals(new CajaDAO.Resumen(100000, 70000, 30000), caja.calcular(inicio, inicio));
        assertEquals(70000, caja.calcular(siguiente, siguiente).cobrado());
    }

    @Test
    void rechazaImportesInvalidosYSuperioresAlDisponible() throws SQLException {
        Venta v = vender(1000, 400);
        pagos.registrar(v, new Pago(v.getId(), 200, siguiente));
        for (double valor : new double[]{-1, 0, 200, 0.001, 600.01, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> pagos.corregirMonto(ultima(), pago(1), valor));
        }
        assertEquals(400, ultima().getSaldoPendiente());
        assertEquals(200, pago(1).getMontoPagado());
        assertEquals("0", consultar("SELECT COUNT(*) FROM auditoria"));
    }

    @Test
    void rechazaUnPagoAjenoYUnaPantallaDesactualizada() throws SQLException {
        Venta primera = vender(500, 50);
        Pago abono = pago(0);
        Venta segunda = vender(500, 50);
        assertThrows(IllegalArgumentException.class, () -> pagos.corregirMonto(segunda, abono, 100));
        pagos.registrar(primera, new Pago(primera.getId(), 10, siguiente));
        assertThrows(IllegalStateException.class, () -> pagos.corregirMonto(primera, abono, 60));
        assertThrows(IllegalStateException.class, () -> pagos.registrar(primera, new Pago(primera.getId(), 30, siguiente)));
        assertEquals(60, ventas.obtenerTodas().get(1).getMontoRecibido());
        assertEquals(50, ultima().getMontoRecibido());
    }

    @Test
    void detectaPagoModificadoAunqueElAcumuladoNoCambie() throws SQLException {
        Venta venta = vender(1000, 150);
        pagos.registrar(venta, new Pago(venta.getId(), 150, inicio));
        Pago anterior = pago(0);
        venta = ultima();
        pagos.corregirMonto(venta, anterior, 100);
        pagos.corregirMonto(ultima(), pago(1), 200);
        Venta desactualizada = venta;
        assertThrows(IllegalStateException.class, () -> pagos.corregirMonto(desactualizada, anterior, 250));
        assertEquals(300, ultima().getMontoRecibido());
        assertEquals(100, pago(0).getMontoPagado());
        assertEquals("2", consultar("SELECT COUNT(*) FROM auditoria"));
    }

    @Test
    void descartaElBorradorAlSaldarYReabrirNoLoRecupera() throws SQLException {
        Venta v = vender(100000, 60000);
        var borradores = new GestorBorradores();
        var servicio = new ServicioPagos(pagos, borradores);
        borradores.guardar(v.getId(), "40.000", siguiente);
        servicio.confirmar(v, pago(0), OptionalDouble.of(100000));
        assertEquals(0, borradores.cantidad());
        assertEquals(0, ultima().getSaldoPendiente());
        servicio.confirmar(ultima(), pago(0), OptionalDouble.of(60000));
        assertEquals(40000, ultima().getSaldoPendiente());
        assertEquals(0, borradores.cantidad());
        assertEquals(1, pagos.obtenerPorVenta(v.getId()).size());
        assertEquals("2", consultar("SELECT COUNT(*) FROM auditoria"));
        assertEquals(new CajaDAO.Resumen(100000, 40000, 60000), caja.calcular(inicio, siguiente));
    }

    @Test
    void conservaElBorradorSiLaAuditoriaRevierteUnaCorreccionTotal() throws SQLException {
        Venta v = vender(100, 60);
        var borradores = new GestorBorradores();
        var servicio = new ServicioPagos(pagos, borradores);
        borradores.guardar(v.getId(), "40", siguiente);
        ejecutar("CREATE TRIGGER fallo BEFORE INSERT ON auditoria BEGIN SELECT RAISE(ABORT, 'fallo'); END");
        assertThrows(SQLException.class, () -> servicio.confirmar(v, pago(0), OptionalDouble.of(100)));
        assertEquals(new GestorBorradores.Borrador("40", siguiente), borradores.obtener(v.getId()));
        assertEquals(40, ultima().getSaldoPendiente());
        assertEquals(60, pago(0).getMontoPagado());
    }

    @Test
    void revierteTodaLaCorreccionSiFallaLaAuditoria() throws SQLException {
        Venta v = vender(100, 90);
        ejecutar("CREATE TRIGGER fallo BEFORE INSERT ON auditoria BEGIN SELECT RAISE(ABORT, 'fallo'); END");
        assertThrows(SQLException.class, () -> pagos.corregirMonto(v, pago(0), 10));
        assertTrue(db.getAutoCommit());
        assertEquals(90, ultima().getMontoRecibido());
        assertEquals(90, pago(0).getMontoPagado());
        assertEquals("0", consultar("SELECT COUNT(*) FROM auditoria"));
    }

    @Test
    void revierteCobroYVentaIncompletos() throws SQLException {
        Venta v = vender(100, 0);
        ejecutar("CREATE TRIGGER fallo BEFORE INSERT ON pagos_cuenta_corriente BEGIN SELECT RAISE(ABORT, 'fallo'); END");
        assertThrows(SQLException.class, () -> pagos.registrar(v, new Pago(v.getId(), 20, inicio)));
        assertEquals(0, ultima().getMontoRecibido());
        assertThrows(SQLException.class, () -> vender(1000, 200));
        assertEquals(1, ventas.obtenerTodas().size());
        assertEquals("1", consultar("SELECT COUNT(*) FROM detalle_ventas"));
        assertEquals("0", consultar("SELECT COUNT(*) FROM pagos_cuenta_corriente"));
    }

    @Test
    void rechazaFechasIncorrectasYSobrepago() throws SQLException {
        Venta v = vender(100, 80);
        for (LocalDate fecha : new LocalDate[]{inicio.minusDays(1), LocalDate.now().plusDays(1), null}) {
            assertThrows(IllegalArgumentException.class, () -> pagos.registrar(v, new Pago(v.getId(), 10, fecha)));
        }
        assertThrows(IllegalArgumentException.class, () -> pagos.registrar(v, new Pago(v.getId(), 21, inicio)));
        assertThrows(IllegalArgumentException.class, () -> caja.calcular(siguiente, inicio));
        assertEquals(1, pagos.obtenerPorVenta(v.getId()).size());
    }

    @Test
    void protegeClientesYServiciosConVentas() throws SQLException {
        vender(100, 0);
        assertThrows(SQLException.class, () -> ejecutar("DELETE FROM clientes WHERE id = 1"));
        assertThrows(SQLException.class, () -> ejecutar("DELETE FROM servicios WHERE id = 1"));
        assertEquals(100, ultima().getSaldoPendiente());
    }

    @Test
    void noInventaUnaEntregaNegativaSiHayPagosInconsistentes() throws SQLException {
        Venta v = vender(100, 30);
        ejecutar("INSERT INTO pagos_cuenta_corriente(venta_id, monto_pagado, fecha) VALUES(1, 20, '2025-01-03')");
        assertThrows(IllegalStateException.class, () -> pagos.corregirMonto(v, pago(0), 15));
        assertThrows(SQLException.class, () -> caja.calcular(inicio, siguiente));
        assertEquals(30, ultima().getMontoRecibido());
        assertEquals(30, pago(0).getMontoPagado());
    }

    @Test
    void conservaAnticiposAntiguosSinFilaDePago() throws SQLException {
        ejecutar("INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES(1, 100, 30, '2025-01-02')");
        pagos.registrar(ultima(), new Pago(ultima().getId(), 50, siguiente));
        pagos.corregirMonto(ultima(), pago(0), 40);
        assertEquals(new CajaDAO.Resumen(100, 70, 30), caja.calcular(inicio, inicio));
        assertEquals(new CajaDAO.Resumen(100, 30, 70), caja.calcular(inicio, siguiente));
    }

    @Test
    void migraClientesSinPerderNombreNiIdentificador() throws SQLException {
        ejecutar("DROP TABLE clientes");
        ejecutar("CREATE TABLE clientes(id INTEGER PRIMARY KEY, nombre_cliente TEXT NOT NULL, telefono TEXT, cuit TEXT UNIQUE, correo TEXT)");
        ejecutar("INSERT INTO clientes VALUES(45, 'Ejemplo', NULL, NULL, NULL)");
        DatabaseInitializer.initializeDatabase(db);
        DatabaseInitializer.initializeDatabase(db);
        assertEquals("Ejemplo", consultar("SELECT nombre_empresa FROM clientes WHERE id=45"));
        ejecutar("INSERT INTO clientes(nombre_empresa, encargado, telefono_alternativo) VALUES('Nuevo','Ejemplo','456')");
        assertEquals("2", consultar("SELECT COUNT(*) FROM clientes"));
    }

    @Test
    void permiteCentavosYValidaElFormatoArgentino() throws SQLException {
        assertEquals(1234.56, Importes.leer("1.234,56"));
        assertEquals("1.234,56", Importes.formato(1234.56));
        assertThrows(NumberFormatException.class, () -> Importes.leer("1.50"));
        assertThrows(NumberFormatException.class, () -> Importes.leer("45,555"));
        Venta v = vender(0.30, 0.10);
        pagos.registrar(v, new Pago(v.getId(), 0.20, inicio));
        assertEquals(0, ultima().getSaldoPendiente());
        pagos.corregirMonto(ultima(), pago(1), 0.19);
        assertEquals(0.01, ultima().getSaldoPendiente());
        assertEquals(new CajaDAO.Resumen(0.30, 0.01, 0.29), caja.calcular(inicio, inicio));
    }
}
