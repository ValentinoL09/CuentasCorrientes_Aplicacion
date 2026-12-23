package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.ResumenInicio;
import org.junit.jupiter.api.*;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResumenInicioTest {
    private Connection db;
    private VentaDAO ventas;

    @BeforeEach
    void abrir() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        ventas = new VentaDAO(db);
        ejecutar("INSERT INTO clientes(nombre_empresa) VALUES ('Sur'),('Sur'),('Norte'),('Este'),('Oeste'),('Central')");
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

    @Test
    void inicioSinMovimientos() throws SQLException {
        assertEquals(new ResumenInicio(0, 0, 0, List.of(), List.of()), ventas.resumenInicio());
    }

    @Test
    void sumaSoloSaldosPositivosEnCentavosSinMezclarHomonimos() throws SQLException {
        ejecutar("""
                INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES
                    (1, 1000.25, 0.20, '2026-02-01'), (1, 0.30, 0.20, '2026-02-03'),
                    (2, 5, 0, '2026-02-02'), (3, 11, 11, '2026-02-04'),
                    (1, 0.3, 0.30000000000000004, '2026-02-04')
                """);
        var resumen = ventas.resumenInicio();
        assertEquals(100515, resumen.pendiente());
        assertEquals(2, resumen.cantidadClientes());
        assertEquals(3, resumen.cantidadVentas());
        assertEquals(new ResumenInicio.Deuda(1, "Sur · #1", 2, 100015), resumen.deudas().get(0));
        assertEquals(new ResumenInicio.Deuda(2, "Sur · #2", 1, 500), resumen.deudas().get(1));
        assertEquals(List.of("Saldada", "Saldada", "Pago parcial", "Sin pagos", "Pago parcial"),
                resumen.ultimas().stream().map(ResumenInicio.Reciente::estado).toList());
    }

    @Test
    void muestraLosCuatroMayoresYLasCincoUltimasSinRecortarElTotal() throws SQLException {
        ejecutar("""
                INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES
                    (1, 10, 0, '2026-02-10'), (2, 40, 0, '2026-02-03'), (3, 20, 0, '2026-02-04'),
                    (4, 80, 0, '2026-02-04'), (5, 60, 0, '2026-02-02'), (6, 30, 0, '2026-02-01')
                """);
        var resumen = ventas.resumenInicio();
        assertEquals(24000, resumen.pendiente());
        assertEquals(6, resumen.cantidadClientes());
        assertEquals(List.of(4, 5, 2, 6), resumen.deudas().stream().map(ResumenInicio.Deuda::clienteId).toList());
        assertEquals(List.of(1, 4, 3, 2, 5), resumen.ultimas().stream().map(ResumenInicio.Reciente::id).toList());
    }

    @Test
    void selectorIncluyeTodosLosClientesConDeudaSinMezclarNombres() throws SQLException {
        ejecutar("""
            INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES
                (1, 10.25, 9.99, '2026-12-01'), (1, 0.30, 0.20, '2026-12-01'),
                (2, 40, 10, '2026-12-01'), (3, 5, 0, '2026-12-01'),
                (4, 10, 0, '2026-12-02'), (5, 20, 0, '2026-12-01'),
                (6, 20, 20, '2026-12-01')
            """);
        assertEquals(java.util.Map.of(1,36L,2,3000L,3,500L,4,1000L,5,2000L), ventas.saldosPorCliente());
        assertEquals(ventas.resumenInicio().pendiente(),
            ventas.saldosPorCliente().values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void anticipoYDosRenglonesSeGuardanUnaVezConSusCentavos() throws SQLException {
        ejecutar("INSERT INTO servicios(nombre,precio_sugerido) VALUES ('Etiquetas', 100),('Lonas',50)");
        var articulos=List.of(
            new DetalleVenta(0,1,3,12.15),
            new DetalleVenta(0,2,1,50.25));
        ventas.registrar(new Venta(
            1,"Venta de 2 items",86.70,40.15,LocalDate.of(2025,1,2),"PVC y MDF"),articulos);
        var venta = ventas.obtenerTodas().get(0);
        assertEquals("PVC y MDF", venta.getDetalle());
        assertEquals(4655L, ventas.saldosPorCliente().get(1));
        assertEquals(2, new DetalleVentaDAO(db).listarPorVenta(venta.getId()).size());
        assertEquals(1, new PagoDAO(db).obtenerPorVenta(venta.getId()).size());
    }

    @Test
    void pagoYCorreccionSeReflejanEnElMenu() throws SQLException {
        ejecutar("INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES (3,100000,0,'2025-01-01')");
        PagoDAO pagos = new PagoDAO(db);
        pagos.registrar(ventas.obtenerTodas().get(0), new Pago(1, 100000, LocalDate.of(2025,1,2)));
        assertEquals(0, ventas.resumenInicio().pendiente());
        pagos.corregirMonto(ventas.obtenerTodas().get(0), pagos.obtenerPorVenta(1).get(0), 60000);
        assertEquals(4000000, ventas.resumenInicio().pendiente());
        assertEquals("Pago parcial", ventas.resumenInicio().ultimas().get(0).estado());
    }
}
